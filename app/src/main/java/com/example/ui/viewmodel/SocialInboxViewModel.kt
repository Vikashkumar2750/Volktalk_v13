package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.UiState
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.model.Conversation
import com.example.data.model.FriendRequest
import com.example.data.model.Friendship
import com.example.data.model.PartnerBond
import com.example.data.model.PrivateMessage
import com.example.data.model.TypingStatus
import com.example.data.model.UserBlock
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.data.moderation.HindiProfanityFilter
import com.example.data.repository.ProfileWalletRepository
import com.example.data.repository.SocialMatchRepository
import com.example.ui.components.AnimatedGifCompressor
import com.example.ui.components.KeyboardMediaResolver
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class IncomingMessageAlert(
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val messagePreview: String,
    val timestampMs: Long,
    val participantIds: List<String> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class SocialInboxViewModel(
    private val currentUserId: String,
    private val profileRepo: ProfileWalletRepository,
    private val socialRepo: SocialMatchRepository
) : ViewModel() {

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _openedConversation = MutableStateFlow<Conversation?>(null)

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _inAppMessageBanner = MutableStateFlow<IncomingMessageAlert?>(null)
    val inAppMessageBanner: StateFlow<IncomingMessageAlert?> = _inAppMessageBanner.asStateFlow()

    private val _systemMessageAlerts = MutableSharedFlow<IncomingMessageAlert>(extraBufferCapacity = 16)
    val systemMessageAlerts: SharedFlow<IncomingMessageAlert> = _systemMessageAlerts.asSharedFlow()

    @Volatile
    private var isInboxForeground: Boolean = false
    private var bannerAutoDismissJob: Job? = null
    private var typingClearJob: Job? = null
    private var lastTypingWriteMs: Long = 0L
    private var lastTypingConvId: String? = null
    private var lastScreenshotAlertMs: Long = 0L
    private var initialConversationsSeen: Boolean = false
    private val lastConversationFingerprints = mutableMapOf<String, Triple<Long, String, String>>()
    private val presenceTick = MutableStateFlow(System.currentTimeMillis())

    val myProfile: StateFlow<UserProfile?> = profileRepo.observeMyProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val profilesByUid: StateFlow<Map<String, UserProfile>> = profileRepo.observeActiveProfiles()
        .map { list -> list.associateBy { it.userId.ifBlank { it.id } } }
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val conversationsState: StateFlow<UiState<List<Conversation>>> = socialRepo.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load inbox")))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    val unreadConversationCount: StateFlow<Int> = conversationsState
        .map { state ->
            (state as? UiState.Success)?.data?.count { currentUserId in it.unreadByUids } ?: 0
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val friendshipsState: StateFlow<UiState<List<Friendship>>> = socialRepo.observeFriendships(currentUserId)
        .map<List<Friendship>, UiState<List<Friendship>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load friends")))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    val friendRequestsState: StateFlow<UiState<List<FriendRequest>>> = socialRepo.observeFriendRequests(currentUserId)
        .map<List<FriendRequest>, UiState<List<FriendRequest>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load requests")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val blocks: StateFlow<List<UserBlock>> = socialRepo.observeBlocks(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val partnerBonds: StateFlow<List<PartnerBond>> = socialRepo.observeMyPartnerBonds(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeBond: StateFlow<PartnerBond?> = partnerBonds
        .map { list ->
            list.firstOrNull {
                it.status == PartnerBond.STATUS_ACTIVE || it.status == PartnerBond.STATUS_COOLING_OFF
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val incomingPendingBond: StateFlow<PartnerBond?> = partnerBonds
        .map { list ->
            list.firstOrNull { it.status == PartnerBond.STATUS_PENDING && it.partnerId == currentUserId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeMessages: StateFlow<List<PrivateMessage>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId == null) flowOf(emptyList())
            else socialRepo.observePrivateMessages(convId, currentUserId)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeConversationTypingUsers: StateFlow<List<TypingStatus>> = combine(
        _activeConversationId.flatMapLatest { convId ->
            if (convId == null) flowOf(emptyList())
            else socialRepo.observeConversationTyping(convId)
        },
        presenceTick
    ) { list, nowMs ->
        list.filter { it.isActivelyTyping(nowMs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeConversation: StateFlow<Conversation?> = combine(
        _activeConversationId,
        _openedConversation,
        conversationsState
    ) { activeId, opened, listState ->
        if (activeId == null) null
        else {
            val fromList = (listState as? UiState.Success)?.data?.firstOrNull { it.id == activeId }
            fromList ?: opened?.takeIf { it.id == activeId }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val markedReadMessageIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            combine(partnerBonds, myProfile) { bonds, prof -> bonds to prof }
                .collect { (bonds, prof) ->
                    if (prof == null) return@collect
                    val activeOrCooling = bonds.firstOrNull {
                        it.status == PartnerBond.STATUS_ACTIVE || it.status == PartnerBond.STATUS_COOLING_OFF
                    }
                    val latestEnded = bonds.firstOrNull { it.status == PartnerBond.STATUS_ENDED }
                    socialRepo.syncMyProfileWithBond(activeOrCooling, latestEnded, prof)
                }
        }
        // Real-time accurate read receipts: only mark incoming peer messages as read while
        // the recipient actually has this conversation thread open on screen.
        viewModelScope.launch {
            combine(_activeConversationId, activeMessages) { convId, msgs ->
                convId to msgs
            }.collect { (convId, msgs) ->
                if (convId == null || msgs.isEmpty()) return@collect
                val unreadIncomingIds = msgs
                    .filter { msg ->
                        msg.id.isNotBlank() &&
                            msg.senderId != currentUserId &&
                            !msg.read &&
                            msg.id !in markedReadMessageIds
                    }
                    .map { it.id }
                if (unreadIncomingIds.isNotEmpty()) {
                    markedReadMessageIds.addAll(unreadIncomingIds)
                    socialRepo.markMessagesRead(convId, currentUserId, unreadIncomingIds)
                        .onFailure {
                            markedReadMessageIds.removeAll(unreadIncomingIds.toSet())
                        }
                }
            }
        }
        // Real-time WhatsApp-style incoming friend message alerts (Android drawer + over-the-app banner)
        viewModelScope.launch {
            conversationsState.collect { state ->
                val list = (state as? UiState.Success)?.data ?: return@collect
                if (!initialConversationsSeen) {
                    initialConversationsSeen = true
                    list.forEach { conv ->
                        val updatedMs = conv.updatedAt?.toDate()?.time ?: 0L
                        lastConversationFingerprints[conv.id] = Triple(updatedMs, conv.lastMessage, conv.lastSenderId)
                    }
                    return@collect
                }
                for (conv in list) {
                    val updatedMs = conv.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    val fingerprint = Triple(updatedMs, conv.lastMessage, conv.lastSenderId)
                    val previous = lastConversationFingerprints.put(conv.id, fingerprint)
                    val isNewIncoming = previous != fingerprint &&
                        conv.lastSenderId.isNotBlank() &&
                        conv.lastSenderId != currentUserId &&
                        currentUserId in conv.unreadByUids &&
                        conv.lastMessage.isNotBlank()
                    if (!isNewIncoming) continue

                    val isViewingThisChat = isInboxForeground && _activeConversationId.value == conv.id
                    if (isViewingThisChat) {
                        // Already reading this exact chat: mark read silently without notification noise
                        socialRepo.markConversationRead(conv.id, currentUserId)
                        continue
                    }

                    val senderName = if (conv.participantIds.firstOrNull() == conv.lastSenderId) {
                        conv.user1Name
                    } else {
                        conv.user2Name
                    }.ifBlank { "Friend" }

                    val alert = IncomingMessageAlert(
                        conversationId = conv.id,
                        senderId = conv.lastSenderId,
                        senderName = senderName,
                        messagePreview = conv.lastMessage,
                        timestampMs = updatedMs,
                        participantIds = conv.participantIds
                    )
                    _systemMessageAlerts.tryEmit(alert)
                    showInAppBanner(alert)
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(5000L)
                presenceTick.value = System.currentTimeMillis()
            }
        }
    }

    private fun showInAppBanner(alert: IncomingMessageAlert) {
        bannerAutoDismissJob?.cancel()
        _inAppMessageBanner.value = alert
        bannerAutoDismissJob = viewModelScope.launch {
            delay(5000L)
            if (_inAppMessageBanner.value?.conversationId == alert.conversationId &&
                _inAppMessageBanner.value?.timestampMs == alert.timestampMs
            ) {
                _inAppMessageBanner.value = null
            }
        }
    }

    fun dismissInAppMessageBanner() {
        bannerAutoDismissJob?.cancel()
        _inAppMessageBanner.value = null
    }

    fun setInboxForegroundState(inForeground: Boolean) {
        isInboxForeground = inForeground
        val activeId = _activeConversationId.value
        if (inForeground && activeId != null && _inAppMessageBanner.value?.conversationId == activeId) {
            dismissInAppMessageBanner()
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun selectConversation(convId: String?) {
        val prevConvId = _activeConversationId.value
        if (prevConvId != null && prevConvId != convId) {
            clearTypingNow(prevConvId)
        }
        _activeConversationId.value = convId
        if (convId == null) {
            _openedConversation.value = null
        } else {
            if (_inAppMessageBanner.value?.conversationId == convId) {
                dismissInAppMessageBanner()
            }
            val fromList = (conversationsState.value as? UiState.Success)?.data?.firstOrNull { it.id == convId }
            if (fromList != null) {
                _openedConversation.value = fromList
            }
            viewModelScope.launch {
                socialRepo.markConversationRead(convId, currentUserId)
            }
        }
    }

    private fun clearTypingNow(conversationId: String) {
        typingClearJob?.cancel()
        typingClearJob = null
        lastTypingWriteMs = 0L
        if (lastTypingConvId == conversationId) {
            lastTypingConvId = null
        }
        viewModelScope.launch {
            socialRepo.setConversationTyping(conversationId, "", false)
        }
    }

    fun onChatTypingChanged(conversationId: String, draft: String) {
        if (conversationId.isBlank()) return
        val trimmed = draft.trim()
        typingClearJob?.cancel()
        if (trimmed.isEmpty()) {
            clearTypingNow(conversationId)
            return
        }
        val now = System.currentTimeMillis()
        if (lastTypingConvId != conversationId || now - lastTypingWriteMs >= 2200L) {
            lastTypingConvId = conversationId
            lastTypingWriteMs = now
            val myName = myProfile.value?.publicPersonaName ?: "Friend"
            viewModelScope.launch {
                socialRepo.setConversationTyping(conversationId, myName, true)
            }
        }
        typingClearJob = viewModelScope.launch {
            delay(3500L)
            lastTypingWriteMs = 0L
            socialRepo.setConversationTyping(conversationId, "", false)
        }
    }

    private suspend fun resolveMyProfile(): UserProfile? {
        return profileRepo.resolveOrFallbackProfile(myProfile.value)
    }

    fun startConversationWithFriend(otherUserId: String, otherUserName: String) {
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in with Google to message friends."
                return@launch
            }
            socialRepo.openOrCreateConversation(profile, otherUserId, otherUserName)
                .onSuccess { conversation ->
                    _openedConversation.value = conversation
                    _activeConversationId.value = conversation.id
                    socialRepo.markConversationRead(conversation.id, currentUserId)
                }
                .onFailure { _feedback.value = it.message ?: "Could not open conversation" }
        }
    }

    fun startDirectCallWithFriend(
        friendId: String,
        friendName: String,
        onCallStarted: () -> Unit
    ) {
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in with Google to call friends."
                return@launch
            }
            if (profile.accountStatus == "suspended" || profile.accountStatus == "restricted") {
                _feedback.value = "Account ${profile.accountStatus}: voice calling is disabled."
                return@launch
            }
            socialRepo.startDirectFriendCall(profile, friendId, friendName)
                .onSuccess {
                    _feedback.value = "Calling $friendName (1-to-1 Voice)..."
                    onCallStarted()
                }
                .onFailure { _feedback.value = it.message ?: "Could not start call" }
        }
    }

    fun sendMessage(conversation: Conversation, content: String, onAccepted: () -> Unit = {}) {
        val check = HindiProfanityFilter.checkChatMessage(content)
        if (check.isBlocked) {
            _feedback.value = check.message
            return
        }
        val trimmed = content.trim()
        onAccepted()
        clearTypingNow(conversation.id)
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in with Google to send messages."
                return@launch
            }
            if (conversation.isGifApprovedForBoth() && KeyboardMediaResolver.isAutoExpandableGifOrShareUrl(trimmed)) {
                val resolvedMediaUrl = withContext(Dispatchers.IO) {
                    resolveRemoteGifOrShareUrl(trimmed)
                }
                if (!resolvedMediaUrl.isNullOrBlank()) {
                    val sentAsGif = sendResolvedRemoteMedia(
                        conversation = conversation,
                        profile = profile,
                        mediaUrl = resolvedMediaUrl,
                        caption = ""
                    )
                    if (sentAsGif) return@launch
                }
            }
            socialRepo.sendPrivateMessage(conversation, profile, content)
                .onFailure { _feedback.value = it.message ?: "Message failed" }
        }
    }

    fun sendImageMessage(
        conversation: Conversation,
        imageUri: Uri,
        context: Context,
        caption: String = "",
        highQuality: Boolean = false
    ) {
        val mimeType = try {
            context.contentResolver.getType(imageUri)?.lowercase()
        } catch (_: Throwable) {
            null
        }
        if (mimeType == "image/gif") {
            sendGifUriMessage(conversation, imageUri, context, caption)
            return
        }
        clearTypingNow(conversation.id)
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in to send images."
                return@launch
            }
            val base64 = withContext(Dispatchers.IO) {
                compressImageUriToBase64(context.applicationContext, imageUri, highQuality = highQuality)
            }
            if (base64.isNullOrBlank()) {
                _feedback.value = "Could not load selected image."
                return@launch
            }
            socialRepo.sendPrivateImageMessage(conversation, profile, base64, caption)
                .onFailure { _feedback.value = it.message ?: "Could not send image" }
        }
    }

    fun sendGifUrlMessage(
        conversation: Conversation,
        gifUrl: String,
        caption: String = ""
    ) {
        if (!conversation.isGifApprovedForBoth()) {
            _feedback.value = "GIFs are locked until your friend approves your GIF request."
            return
        }
        val cleanUrl = gifUrl.trim()
        if (cleanUrl.isBlank()) return
        clearTypingNow(conversation.id)
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in to send GIFs."
                return@launch
            }
            val resolvedUrl = if (KeyboardMediaResolver.isDirectMediaUrl(cleanUrl)) {
                cleanUrl
            } else {
                withContext(Dispatchers.IO) {
                    resolveRemoteGifOrShareUrl(cleanUrl)
                }
            }
            if (resolvedUrl.isNullOrBlank()) {
                _feedback.value = "Could not load GIF from that link. Try a direct GIF link or use the keyboard GIF tab."
                return@launch
            }
            val sent = sendResolvedRemoteMedia(
                conversation = conversation,
                profile = profile,
                mediaUrl = resolvedUrl,
                caption = if (caption.equals("GIF", ignoreCase = true)) "" else caption
            )
            if (!sent) {
                _feedback.value = "Could not send GIF from that link."
            }
        }
    }

    fun sendGifUriMessage(
        conversation: Conversation,
        gifUri: Uri,
        context: Context,
        caption: String = ""
    ) {
        if (!conversation.isGifApprovedForBoth()) {
            _feedback.value = "GIFs are locked until your friend approves your GIF request."
            return
        }
        clearTypingNow(conversation.id)
        val appContext = context.applicationContext
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in to send GIFs."
                return@launch
            }
            val rawBytes = withContext(Dispatchers.IO) {
                try {
                    appContext.contentResolver.openInputStream(gifUri)?.use { input ->
                        readStreamCapped(input, maxBytes = 10_000_000)
                    }
                } catch (_: Throwable) {
                    null
                }
            }
            if (rawBytes == null || rawBytes.isEmpty()) {
                _feedback.value = "Could not load selected GIF."
                return@launch
            }
            sendAnimatedOrCompressedBytes(
                conversation = conversation,
                profile = profile,
                rawBytes = rawBytes,
                caption = caption
            )
        }
    }

    fun sendVoiceMessage(
        conversation: Conversation,
        audioDataBase64: String,
        audioDurationMs: Long,
        audioMimeType: String = "audio/mp4"
    ) {
        clearTypingNow(conversation.id)
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in to send voice messages."
                return@launch
            }
            socialRepo.sendPrivateVoiceMessage(
                conversation = conversation,
                sender = profile,
                audioDataBase64 = audioDataBase64,
                audioDurationMs = audioDurationMs,
                audioMimeType = audioMimeType
            ).onFailure { err ->
                _feedback.value = err.message ?: "Could not send voice message."
            }
        }
    }

    fun sendKeyboardMediaMessage(
        conversation: Conversation,
        contentUri: Uri?,
        linkUri: Uri?,
        mimeType: String?,
        label: String = "",
        context: Context,
        preOpenedStream: InputStream? = null
    ) {
        clearTypingNow(conversation.id)
        val appContext = context.applicationContext
        // Keep keyboard GIFs/stickers clean without Gboard's verbose accessibility alt-text captions
        val caption = ""
        val normalizedMime = mimeType?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val rawLinkUrl = linkUri?.toString()?.trim().orEmpty()

        viewModelScope.launch {
            try {
                val profile = resolveMyProfile()
                if (profile == null) {
                    _feedback.value = "Please sign in to send GIFs or images."
                    return@launch
                }

                // Fast path 1: Keyboard supplied a direct HTTPS GIF/WebP/CDN media link
                if (KeyboardMediaResolver.isDirectMediaUrl(rawLinkUrl) &&
                    (normalizedMime.isBlank() || normalizedMime == "image/gif" || normalizedMime == "image/webp" || normalizedMime == "image/*")
                ) {
                    if (!conversation.isGifApprovedForBoth()) {
                        _feedback.value = "GIFs are locked until your friend approves your GIF request."
                        return@launch
                    }
                    socialRepo.sendPrivateGifMessage(
                        conversation = conversation,
                        sender = profile,
                        gifUrl = rawLinkUrl,
                        gifDataBase64 = "",
                        caption = caption
                    ).onFailure { _feedback.value = it.message ?: "Could not send GIF" }
                    return@launch
                }

                // Read local content bytes promptly while temporary IME URI grant / FD is live
                val rawBytes: ByteArray? = withContext(Dispatchers.IO) {
                    val stream = preOpenedStream ?: contentUri?.let { uri ->
                        try {
                            appContext.contentResolver.openInputStream(uri)
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    stream?.use { readStreamCapped(it, maxBytes = 10_000_000) }
                }

                val effectiveMime = normalizedMime.ifBlank {
                    contentUri?.let { uri ->
                        try {
                            appContext.contentResolver.getType(uri)?.lowercase(Locale.ROOT)
                        } catch (_: Throwable) {
                            null
                        }
                    }.orEmpty()
                }
                val isAnimated = effectiveMime == "image/gif" ||
                    (rawBytes != null && (KeyboardMediaResolver.isGifBytes(rawBytes) || KeyboardMediaResolver.isAnimatedWebpBytes(rawBytes)))

                if (isAnimated) {
                    if (!conversation.isGifApprovedForBoth()) {
                        _feedback.value = "GIFs are locked until your friend approves your GIF request."
                        return@launch
                    }
                    // Prefer resolving Tenor/Giphy/Google linkUri to a direct HTTPS .gif URL so ANY size keyboard GIF animates cleanly
                    if (KeyboardMediaResolver.isSafePublicHttpsUrl(rawLinkUrl)) {
                        val resolvedUrl = withContext(Dispatchers.IO) {
                            resolveRemoteGifOrShareUrl(rawLinkUrl)
                        }
                        if (!resolvedUrl.isNullOrBlank() &&
                            sendResolvedRemoteMedia(conversation, profile, resolvedUrl, caption)
                        ) {
                            return@launch
                        }
                    }

                    // Otherwise send original or automatically re-encoded animated GIF <= 185 KB
                    if (rawBytes != null) {
                        sendAnimatedOrCompressedBytes(conversation, profile, rawBytes, caption)
                        return@launch
                    }

                    _feedback.value = "Could not load selected keyboard GIF."
                    return@launch
                }

                // Static keyboard sticker / Emoji Kitchen / pasted image
                if (rawBytes != null && rawBytes.isNotEmpty()) {
                    val base64 = withContext(Dispatchers.IO) {
                        // Preserve transparency for compact PNG/WebP stickers when already within Firestore budget
                        if (rawBytes.size <= 165_000 && KeyboardMediaResolver.isPngOrStaticWebpBytes(rawBytes)) {
                            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                            if (opts.outWidth > 0 && opts.outHeight > 0) {
                                Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                            } else {
                                compressImageBytesToBase64(rawBytes)
                            }
                        } else {
                            compressImageBytesToBase64(rawBytes)
                        }
                    }
                    if (!base64.isNullOrBlank()) {
                        socialRepo.sendPrivateImageMessage(
                            conversation = conversation,
                            sender = profile,
                            imageDataBase64 = base64,
                            caption = caption
                        ).onFailure { _feedback.value = it.message ?: "Could not send image" }
                        return@launch
                    }
                }

                // Last-resort linkUri fallback when contentUri was empty
                if (KeyboardMediaResolver.isSafePublicHttpsUrl(rawLinkUrl)) {
                    val resolvedUrl = withContext(Dispatchers.IO) {
                        resolveRemoteGifOrShareUrl(rawLinkUrl)
                    }
                    if (!resolvedUrl.isNullOrBlank() &&
                        sendResolvedRemoteMedia(conversation, profile, resolvedUrl, caption)
                    ) {
                        return@launch
                    }
                }
                _feedback.value = "Could not load keyboard image."
            } finally {
                try {
                    preOpenedStream?.close()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private suspend fun sendResolvedRemoteMedia(
        conversation: Conversation,
        profile: UserProfile,
        mediaUrl: String,
        caption: String
    ): Boolean {
        val clean = mediaUrl.trim()
        if (!KeyboardMediaResolver.isSafePublicHttpsUrl(clean)) return false
        if (clean.length <= 600) {
            val result = socialRepo.sendPrivateGifMessage(
                conversation = conversation,
                sender = profile,
                gifUrl = clean,
                gifDataBase64 = "",
                caption = caption
            )
            result.onFailure { _feedback.value = it.message ?: "Could not send GIF" }
            return result.isSuccess
        }
        // Long signed CDN URL (> 600 chars): download and compress into Firestore Base64 budget
        val downloaded = withContext(Dispatchers.IO) {
            downloadPublicHttpsBytes(clean, maxBytes = 6_000_000)
        } ?: return false
        return sendAnimatedOrCompressedBytes(conversation, profile, downloaded, caption)
    }

    private suspend fun sendAnimatedOrCompressedBytes(
        conversation: Conversation,
        profile: UserProfile,
        rawBytes: ByteArray,
        caption: String
    ): Boolean {
        val animatedTarget = withContext(Dispatchers.IO) {
            if (rawBytes.size <= 185_000 &&
                (KeyboardMediaResolver.isGifBytes(rawBytes) || KeyboardMediaResolver.isAnimatedWebpBytes(rawBytes))
            ) {
                rawBytes
            } else {
                AnimatedGifCompressor.compressGifBytesToAnimatedTarget(rawBytes, maxOutputBytes = 185_000)
            }
        }
        if (animatedTarget != null && animatedTarget.size <= 185_000) {
            val base64 = withContext(Dispatchers.IO) {
                Base64.encodeToString(animatedTarget, Base64.NO_WRAP)
            }
            val res = socialRepo.sendPrivateGifMessage(
                conversation = conversation,
                sender = profile,
                gifUrl = "",
                gifDataBase64 = base64,
                caption = caption
            )
            res.onFailure { _feedback.value = it.message ?: "Could not send GIF" }
            return res.isSuccess
        }

        // Graceful fallback if source is an oversized non-Movie format (e.g., huge animated WebP)
        val previewBase64 = withContext(Dispatchers.IO) {
            compressImageBytesToBase64(rawBytes)
        }
        if (!previewBase64.isNullOrBlank()) {
            val res = socialRepo.sendPrivateImageMessage(
                conversation = conversation,
                sender = profile,
                imageDataBase64 = previewBase64,
                caption = caption
            )
            res.onFailure { _feedback.value = it.message ?: "Could not send GIF" }
            return res.isSuccess
        }
        _feedback.value = "Could not process selected GIF."
        return false
    }

    private fun readStreamCapped(input: InputStream, maxBytes: Int): ByteArray? {
        return try {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
            out.toByteArray().takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun readStreamPrefix(input: InputStream, maxBytes: Int): ByteArray? {
        return try {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (total < maxBytes) {
                val remaining = maxBytes - total
                val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (read <= 0) break
                out.write(buffer, 0, read)
                total += read
            }
            out.toByteArray().takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun downloadPublicHttpsBytes(url: String, maxBytes: Int): ByteArray? {
        if (!KeyboardMediaResolver.isSafePublicHttpsUrl(url)) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as? HttpURLConnection)?.apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            } ?: return null
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { readStreamCapped(it, maxBytes) }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Resolves Google Share links (`https://share.google/...`), Google Images `imgres` URLs,
     * Tenor/Giphy pages, and short redirects into a direct HTTPS GIF/image URL.
     */
    private fun resolveRemoteGifOrShareUrl(rawUrl: String): String? {
        val initial = rawUrl.trim()
        if (!KeyboardMediaResolver.isSafePublicHttpsUrl(initial)) return null

        // Instant zero-network extraction for Google Images /imgres?imgurl=... URLs
        KeyboardMediaResolver.extractGoogleImgUrl(initial)?.let { extracted ->
            if (KeyboardMediaResolver.isDirectMediaUrl(extracted)) return extracted
            if (KeyboardMediaResolver.isSafePublicHttpsUrl(extracted)) {
                return resolveRemoteGifOrShareUrlInternal(extracted, maxHops = 4) ?: extracted
            }
        }
        if (KeyboardMediaResolver.isDirectMediaUrl(initial)) return initial
        return resolveRemoteGifOrShareUrlInternal(initial, maxHops = 6)
    }

    private fun resolveRemoteGifOrShareUrlInternal(startUrl: String, maxHops: Int): String? {
        var currentUrl = startUrl
        val visited = HashSet<String>()
        for (hop in 0 until maxHops) {
            if (!KeyboardMediaResolver.isSafePublicHttpsUrl(currentUrl)) return null
            if (!visited.add(currentUrl)) return null

            KeyboardMediaResolver.extractGoogleImgUrl(currentUrl)?.let { imgUrl ->
                if (KeyboardMediaResolver.isDirectMediaUrl(imgUrl)) return imgUrl
                if (KeyboardMediaResolver.isSafePublicHttpsUrl(imgUrl) && imgUrl !in visited) {
                    currentUrl = imgUrl
                }
            }
            if (KeyboardMediaResolver.isDirectMediaUrl(currentUrl)) return currentUrl

            var conn: HttpURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as? HttpURLConnection)?.apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                    setRequestProperty("Accept", "image/gif,image/webp,image/*,text/html,application/xhtml+xml")
                    setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                } ?: return null

                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isBlank()) return null
                    val nextUrl = try {
                        URL(URL(currentUrl), location).toString()
                    } catch (_: Throwable) {
                        return null
                    }
                    KeyboardMediaResolver.extractGoogleImgUrl(nextUrl)?.let { imgUrl ->
                        if (KeyboardMediaResolver.isDirectMediaUrl(imgUrl)) return imgUrl
                        if (KeyboardMediaResolver.isSafePublicHttpsUrl(imgUrl)) {
                            currentUrl = imgUrl
                            continue
                        }
                    }
                    if (KeyboardMediaResolver.isDirectMediaUrl(nextUrl)) return nextUrl
                    currentUrl = nextUrl
                    continue
                }

                if (code !in 200..299) return null

                val contentType = conn.contentType?.lowercase(Locale.ROOT).orEmpty()
                if (contentType.startsWith("image/")) {
                    return currentUrl
                }

                val htmlBytes = conn.inputStream.use { readStreamPrefix(it, maxBytes = 131_072) } ?: return null
                if (KeyboardMediaResolver.isGifBytes(htmlBytes) || KeyboardMediaResolver.isAnimatedWebpBytes(htmlBytes)) {
                    return currentUrl
                }

                val html = String(htmlBytes, Charsets.UTF_8)
                KeyboardMediaResolver.extractMetaRefreshUrl(html)?.let { refreshUrl ->
                    if (refreshUrl !in visited) {
                        currentUrl = refreshUrl
                        continue
                    }
                }

                val extracted = KeyboardMediaResolver.extractDirectGifUrlFromHtml(html) ?: return null
                if (KeyboardMediaResolver.isDirectMediaUrl(extracted)) return extracted
                if (KeyboardMediaResolver.isResolvableGifPageUrl(extracted) && extracted !in visited) {
                    currentUrl = extracted
                    continue
                }
                return extracted
            } catch (_: Throwable) {
                return null
            } finally {
                try {
                    conn?.disconnect()
                } catch (_: Throwable) {
                }
            }
        }
        return null
    }

    private fun compressImageBytesToBase64(rawBytes: ByteArray): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            val maxDim = 640
            var sampleSize = 1
            val w = boundsOpts.outWidth
            val h = boundsOpts.outHeight
            if (w <= 0 || h <= 0) return null
            if (w > maxDim || h > maxDim) {
                while ((w / sampleSize) > maxDim * 2 || (h / sampleSize) > maxDim * 2) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

            val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
            val bitmap = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            var quality = 72
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 12
            } while (bytes.size > 165_000 && quality >= 30)
            bitmap.recycle()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            null
        }
    }

    fun reportScreenshotTaken(conversation: Conversation) {
        val now = System.currentTimeMillis()
        if (now - lastScreenshotAlertMs < 4000L) return
        lastScreenshotAlertMs = now
        viewModelScope.launch {
            val profile = resolveMyProfile() ?: return@launch
            socialRepo.sendScreenshotAlert(conversation, profile)
                .onSuccess {
                    val myName = profile.publicPersonaName.ifBlank { "You" }
                    _feedback.value = "Screenshot taken by $myName (notified both)"
                }
        }
    }

    private fun compressImageUriToBase64(
        context: Context,
        uri: Uri,
        highQuality: Boolean = false
    ): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            // Standard mode: fast 640px; HD mode: sharp up to 1440px fitting safely under Firestore's 260,000-char Base64 limit
            val maxDim = if (highQuality) 1440 else 640
            val maxBytes = if (highQuality) 186_000 else 135_000
            var sampleSize = 1
            val w = boundsOpts.outWidth
            val h = boundsOpts.outHeight
            if (w > maxDim || h > maxDim) {
                while ((w / sampleSize) > maxDim * 2 || (h / sampleSize) > maxDim * 2) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            var workingMax = maxDim
            var bytes: ByteArray? = null
            while (workingMax >= 512 && bytes == null) {
                val scale = minOf(1f, workingMax.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
                val bitmap = if (scale < 0.99f) {
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).toInt().coerceAtLeast(1),
                        (decoded.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    decoded
                }
                var quality = if (highQuality) 92 else 74
                val minQuality = if (highQuality) 58 else 32
                var candidate: ByteArray
                do {
                    val out = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    candidate = out.toByteArray()
                    quality -= if (highQuality) 8 else 12
                } while (candidate.size > maxBytes && quality >= minQuality)
                if (bitmap !== decoded) bitmap.recycle()
                if (candidate.size <= maxBytes) {
                    bytes = candidate
                } else {
                    workingMax = (workingMax * 0.8f).toInt()
                }
            }
            if (bytes == null) {
                val fallbackScale = minOf(1f, 640f / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
                val fb = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * fallbackScale).toInt().coerceAtLeast(1),
                    (decoded.height * fallbackScale).toInt().coerceAtLeast(1),
                    true
                )
                val out = ByteArrayOutputStream()
                fb.compress(Bitmap.CompressFormat.JPEG, 52, out)
                bytes = out.toByteArray()
                if (fb !== decoded) fb.recycle()
            }
            decoded.recycle()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun shareRoomInConversation(
        conversation: Conversation,
        room: VoiceRoom,
        note: String = "",
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in with Google to share rooms."
                return@launch
            }
            socialRepo.sendRoomInviteMessage(conversation, profile, room, note)
                .onSuccess {
                    launch { profileRepo.recordDailyMissionAction("roomsShared") }
                    _feedback.value = "Shared \"${room.title}\" invite card!"
                    onSent()
                }
                .onFailure { _feedback.value = it.message ?: "Could not share room" }
        }
    }

    fun shareRoomToFriend(
        friendId: String,
        friendName: String,
        room: VoiceRoom,
        note: String = "",
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                val msg = "Please sign in with Google to share rooms."
                _feedback.value = msg
                onResult(false, msg)
                return@launch
            }
            socialRepo.openOrCreateConversation(profile, friendId, friendName)
                .onSuccess { conv ->
                    socialRepo.sendRoomInviteMessage(conv, profile, room, note)
                        .onSuccess {
                            launch { profileRepo.recordDailyMissionAction("roomsShared") }
                            val msg = "Room invite sent to $friendName!"
                            _feedback.value = msg
                            onResult(true, msg)
                        }
                        .onFailure { err ->
                            val msg = err.message ?: "Could not send invite"
                            _feedback.value = msg
                            onResult(false, msg)
                        }
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not open chat with $friendName"
                    _feedback.value = msg
                    onResult(false, msg)
                }
        }
    }

    fun submitReport(targetId: String, reason: String) {
        viewModelScope.launch {
            socialRepo.submitReport(targetId, "", reason)
                .onSuccess {
                    _feedback.value = "Safety report sent to BIG BOSS Safety Admins."
                }
                .onFailure { _feedback.value = it.message ?: "Report failed" }
        }
    }

    fun respondToRequest(request: FriendRequest, accept: Boolean) {
        viewModelScope.launch {
            socialRepo.respondFriendRequest(request, accept)
                .onSuccess {
                    if (accept) profileRepo.awardXp(5L)
                    _feedback.value = if (accept) "Accepted! +5 XP" else "Request declined"
                }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun removeFriend(friendshipId: String, friendName: String) {
        viewModelScope.launch {
            socialRepo.removeFriend(friendshipId)
                .onSuccess {
                    _feedback.value = "Unfollowed $friendName. Max 3 messages can be sent until you follow again."
                }
                .onFailure { _feedback.value = it.message ?: "Could not unfollow" }
        }
    }

    fun reFollowFriend(friendshipId: String, friendName: String) {
        viewModelScope.launch {
            socialRepo.reFollowFriend(friendshipId)
                .onSuccess { _feedback.value = "Following $friendName again" }
                .onFailure { _feedback.value = it.message ?: "Could not follow again" }
        }
    }

    fun blockUser(targetUid: String, targetUsername: String) {
        viewModelScope.launch {
            val myName = resolveMyProfile()?.publicPersonaName ?: ""
            socialRepo.blockUser(targetUid, targetUsername, myName)
                .onSuccess {
                    _feedback.value = "Blocked and unfollowed $targetUsername on both sides"
                }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun unblockUser(blockedUid: String) {
        viewModelScope.launch {
            socialRepo.unblockUser(blockedUid)
                .onSuccess { _feedback.value = "User unblocked" }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun startCoBrowse(
        conversation: Conversation,
        initialUrlOrQuery: String = com.example.ui.components.PrivateBrowserUrlResolver.DEFAULT_HOME_URL
    ) {
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in to open Shared TV Browser."
                return@launch
            }
            socialRepo.startCoBrowseRequest(conversation, profile, initialUrlOrQuery)
                .onSuccess {
                    _feedback.value = "Shared TV invite sent! Both screens will sync once your friend accepts."
                }
                .onFailure { _feedback.value = it.message ?: "Could not start Shared TV Browser" }
        }
    }

    fun acceptCoBrowse(conversation: Conversation) {
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in to accept Shared TV Browser."
                return@launch
            }
            socialRepo.acceptCoBrowseRequest(conversation, profile)
                .onSuccess {
                    val hostName = conversation.coBrowseInitiatorName.ifBlank { "Your friend" }
                    _feedback.value = "Shared TV connected! You are watching $hostName's TV (Viewer Only)."
                }
                .onFailure { _feedback.value = it.message ?: "Could not accept Shared TV Browser" }
        }
    }

    fun navigateCoBrowse(conversation: Conversation, rawUrlOrQuery: String) {
        viewModelScope.launch {
            val profile = resolveMyProfile() ?: return@launch
            socialRepo.updateCoBrowseUrl(conversation, profile, rawUrlOrQuery)
                .onFailure { _feedback.value = it.message ?: "Could not open URL" }
        }
    }

    fun syncCoBrowsePlayback(conversation: Conversation, playing: Boolean, positionSec: Long) {
        viewModelScope.launch {
            val profile = resolveMyProfile() ?: return@launch
            socialRepo.syncCoBrowsePlayback(conversation, profile, playing, positionSec)
        }
    }

    fun closeCoBrowse(conversation: Conversation) {
        viewModelScope.launch {
            val profile = resolveMyProfile() ?: return@launch
            socialRepo.closeCoBrowseSession(conversation, profile)
                .onSuccess { _feedback.value = "Shared TV Browser closed." }
                .onFailure { _feedback.value = it.message ?: "Could not close Shared TV Browser" }
        }
    }

    fun requestGifApproval(conversation: Conversation) {
        viewModelScope.launch {
            val profile = resolveMyProfile()
            if (profile == null) {
                _feedback.value = "Please sign in to request GIF approval."
                return@launch
            }
            socialRepo.requestGifApproval(conversation, profile)
                .onSuccess {
                    _feedback.value = "GIF approval request sent! Both friends can send GIFs once accepted."
                }
                .onFailure { _feedback.value = it.message ?: "Could not request GIF approval" }
        }
    }

    fun respondGifApproval(conversation: Conversation, accept: Boolean) {
        viewModelScope.launch {
            socialRepo.respondGifApproval(conversation, accept)
                .onSuccess {
                    _feedback.value = if (accept) {
                        "GIFs enabled for both of you in this chat!"
                    } else {
                        "GIF request declined."
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Could not update GIF approval" }
        }
    }

    fun disableGifApproval(conversation: Conversation) {
        viewModelScope.launch {
            socialRepo.disableGifApproval(conversation)
                .onSuccess { _feedback.value = "GIFs turned off for this chat." }
                .onFailure { _feedback.value = it.message ?: "Could not turn off GIFs" }
        }
    }

    fun editPrivateMessage(
        conversation: Conversation,
        message: PrivateMessage,
        newContent: String,
        isLatestMessage: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            socialRepo.editPrivateMessage(conversation, message, newContent, isLatestMessage)
                .onSuccess {
                    onSuccess()
                    _feedback.value = "Message edited."
                }
                .onFailure { _feedback.value = it.message ?: "Could not edit message" }
        }
    }

    fun deletePrivateMessageForEveryone(
        conversation: Conversation,
        message: PrivateMessage,
        isLatestMessage: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            socialRepo.deletePrivateMessageForEveryone(conversation, message, isLatestMessage)
                .onSuccess {
                    onSuccess()
                    _feedback.value = "Message deleted for everyone."
                }
                .onFailure { _feedback.value = it.message ?: "Could not delete message" }
        }
    }

    fun sendBondRequest(targetId: String, targetName: String) {
        viewModelScope.launch {
            val prof = resolveMyProfile() ?: return@launch
            socialRepo.sendBondRequest(prof, targetId, targetName)
                .onSuccess { _feedback.value = "Loyal Bond request sent to $targetName!" }
                .onFailure { _feedback.value = it.message ?: "Could not send bond request" }
        }
    }

    fun respondToBondRequest(bond: PartnerBond, accept: Boolean) {
        viewModelScope.launch {
            val prof = resolveMyProfile() ?: return@launch
            socialRepo.respondToBondRequest(bond, prof, accept)
                .onSuccess {
                    _feedback.value = if (accept) {
                        "💞 Loyal Bond formed with ${bond.otherPartnerName(currentUserId)}!"
                    } else {
                        "Bond request declined."
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Could not respond to bond request" }
        }
    }

    fun initiateBondUnlink(bond: PartnerBond) {
        viewModelScope.launch {
            val prof = resolveMyProfile() ?: return@launch
            socialRepo.initiateBondUnlink(bond, prof)
                .onSuccess { _feedback.value = "⏳ 24-hour unlink cooling-off started." }
                .onFailure { _feedback.value = it.message ?: "Could not start unlink" }
        }
    }

    fun cancelBondUnlink(bond: PartnerBond) {
        viewModelScope.launch {
            val prof = resolveMyProfile() ?: return@launch
            socialRepo.cancelBondUnlink(bond, prof)
                .onSuccess { _feedback.value = "💞 Unlink cancelled!" }
                .onFailure { _feedback.value = it.message ?: "Could not cancel unlink" }
        }
    }

    fun finalizeBondUnlink(bond: PartnerBond) {
        viewModelScope.launch {
            val prof = resolveMyProfile() ?: return@launch
            socialRepo.finalizeBondUnlink(bond, prof)
                .onSuccess { _feedback.value = "Loyal Bond ended." }
                .onFailure { _feedback.value = it.message ?: "Cannot finalize unlink yet" }
        }
    }

    override fun onCleared() {
        super.onCleared()
        lastTypingConvId?.let { convId ->
            typingClearJob?.cancel()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
                socialRepo.setConversationTyping(convId, "", false)
            }
        }
    }
}
