package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.content.MediaType
import androidx.compose.foundation.content.ReceiveContentListener
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.InboxVoiceNoteHelper
import com.example.data.audio.InboxVoiceNoteManager
import com.example.data.audio.VoiceNotePlaybackState
import com.example.data.firebase.UiState
import com.example.data.model.Conversation
import com.example.data.model.PrivateMessage
import com.example.data.model.TypingStatus
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import kotlinx.coroutines.launch
import com.example.ui.components.AnimatedGifMedia
import com.example.ui.components.AvatarBubble
import com.example.ui.components.InboxFriendProfileScreen
import com.example.ui.components.InboxGifPicker
import com.example.ui.components.InboxSharedTvBrowserWindow
import com.example.ui.components.IncomingSharedTvInviteCard
import com.example.ui.components.LinkifiedMessageText
import com.example.ui.components.RoomEmojiPicker
import com.example.ui.components.RoomThemeCatalog
import com.example.ui.components.RoomThemeThumbnail
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.components.TypingIndicatorBar
import com.example.ui.components.UserProfileReportDialog
import com.example.ui.components.VdaaEmptyStateCard
import com.example.ui.components.VdaaFeedSkeletonList
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.components.VdaaStudioCard
import com.example.ui.components.WaitingForPeerSharedTvPanel
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.viewmodel.SocialInboxViewModel
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SocialInboxScreen(
    viewModel: SocialInboxViewModel,
    currentUserId: String,
    onNavigateToCall: () -> Unit = {},
    onStartDirectFriendCall: ((friendId: String, friendName: String) -> Unit)? = null,
    activeRoomForSharing: VoiceRoom? = null,
    onJoinSharedRoom: (roomId: String) -> Unit = {},
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val friendshipsState by viewModel.friendshipsState.collectAsStateWithLifecycle()
    val requestsState by viewModel.friendRequestsState.collectAsStateWithLifecycle()
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val profilesByUid by viewModel.profilesByUid.collectAsStateWithLifecycle()
    val activeTypingUsers by viewModel.activeConversationTypingUsers.collectAsStateWithLifecycle()
    val activeBond by viewModel.activeBond.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingUnfriend by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var inspectedUser by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var tvIconEnabledByConvId by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val blockedIds = remember(blocks) { blocks.map { it.blockedUserId }.toSet() }
    val conversations = (conversationsState as? UiState.Success)?.data ?: emptyList()
    val friendships = (friendshipsState as? UiState.Success)?.data ?: emptyList()
    val currentConversation = activeConversation
    val requests = (requestsState as? UiState.Success)?.data ?: emptyList()
    val incomingPending = requests.filter { it.receiverId == currentUserId && it.status == "pending" }

    val renderDetailPane: @Composable (com.example.data.model.Conversation, Modifier) -> Unit = { conv, detailModifier ->
        val isFirst = conv.participantIds.firstOrNull() == currentUserId
        val otherId = if (isFirst) conv.participantIds.getOrNull(1).orEmpty()
        else conv.participantIds.firstOrNull().orEmpty()
        val otherName = if (isFirst) conv.user2Name else conv.user1Name
        val otherProfile = profilesByUid[otherId]
        val isTvIconEnabled = tvIconEnabledByConvId[conv.id] ?: true
        val isBlockedByMe = conv.blockedByUid == currentUserId
        val isBlockedByPeer = conv.blockedByUid.isNotBlank() && conv.blockedByUid != currentUserId
        val hasFriendshipRecord = friendships.any { f ->
            f.id == conv.id || (currentUserId in f.userIds && otherId in f.userIds)
        }

        val currentInspected = inspectedUser
        if (currentInspected != null) {
            val (uid, name, startReport) = currentInspected
            val bondWithPeer = activeBond?.takeIf { uid in it.participantIds }
            InboxFriendProfileScreen(
                targetUserId = uid,
                displayName = name,
                profile = if (uid == otherId) otherProfile else profilesByUid[uid],
                isBlockedByMe = isBlockedByMe,
                isBlockedByPeer = isBlockedByPeer,
                isTvIconEnabled = isTvIconEnabled,
                startWithReportExpanded = startReport,
                onToggleTvIconEnabled = { enabled ->
                    tvIconEnabledByConvId = tvIconEnabledByConvId + (conv.id to enabled)
                },
                onOpenSharedTvNow = {
                    tvIconEnabledByConvId = tvIconEnabledByConvId + (conv.id to true)
                    inspectedUser = null
                    if (conv.coBrowseStatus == "off") {
                        viewModel.startCoBrowse(conv)
                    } else if (conv.isCoBrowseIncomingInviteFor(currentUserId)) {
                        viewModel.acceptCoBrowse(conv)
                    }
                },
                onStartCall = {
                    inspectedUser = null
                    if (otherId.isNotBlank()) {
                        if (onStartDirectFriendCall != null) {
                            onStartDirectFriendCall(otherId, otherName)
                        } else {
                            viewModel.startDirectCallWithFriend(otherId, otherName, onNavigateToCall)
                        }
                    }
                },
                onBlockUser = {
                    inspectedUser = null
                    viewModel.blockUser(uid, name)
                },
                onUnblockUser = {
                    inspectedUser = null
                    viewModel.unblockUser(uid)
                },
                onSubmitReport = { reason ->
                    inspectedUser = null
                    viewModel.submitReport(uid, reason)
                },
                onBack = { inspectedUser = null },
                modifier = detailModifier
            )
        } else {
            PrivateChatThreadView(
                conversation = conv,
                currentUserId = currentUserId,
                messages = activeMessages,
                otherProfile = otherProfile,
                typingUsers = activeTypingUsers,
                snackbarHostState = snackbarHostState,
                isTvIconEnabled = isTvIconEnabled,
                hasFriendshipRecord = hasFriendshipRecord,
                onStartCoBrowse = { viewModel.startCoBrowse(conv) },
                onAcceptCoBrowse = { viewModel.acceptCoBrowse(conv) },
                onNavigateCoBrowse = { url -> viewModel.navigateCoBrowse(conv, url) },
                onSyncCoBrowsePlayback = { playing, posSec ->
                    viewModel.syncCoBrowsePlayback(conv, playing, posSec)
                },
                onCloseCoBrowse = { viewModel.closeCoBrowse(conv) },
                onBack = { viewModel.selectConversation(null) },
                onStartCall = {
                    if (otherId.isNotBlank()) {
                        if (onStartDirectFriendCall != null) {
                            onStartDirectFriendCall(otherId, otherName)
                        } else {
                            viewModel.startDirectCallWithFriend(otherId, otherName, onNavigateToCall)
                        }
                    }
                },
                onOpenUserProfile = { startReport ->
                    if (otherId.isNotBlank()) {
                        inspectedUser = Triple(otherId, otherName, startReport)
                    }
                },
                onBlock = {
                    if (otherId.isNotBlank()) {
                        viewModel.blockUser(otherId, otherName)
                    }
                },
                onUnblock = {
                    if (otherId.isNotBlank()) {
                        viewModel.unblockUser(otherId)
                    }
                },
                onReFollow = {
                    viewModel.reFollowFriend(conv.id, otherName)
                },
                onSendWithAck = { text, onAccepted -> viewModel.sendMessage(conv, text, onAccepted) },
                onSendImage = { uri, isHd, caption ->
                    viewModel.sendImageMessage(conv, uri, context, caption = caption, highQuality = isHd)
                },
                onSendGifUrl = { url, title -> viewModel.sendGifUrlMessage(conv, url, title) },
                onSendGifUri = { uri -> viewModel.sendGifUriMessage(conv, uri, context) },
                onRequestGifApproval = { viewModel.requestGifApproval(conv) },
                onRespondGifApproval = { accept -> viewModel.respondGifApproval(conv, accept) },
                onDisableGifApproval = { viewModel.disableGifApproval(conv) },
                onEditMessage = { msg, updatedText, isLatest ->
                    viewModel.editPrivateMessage(conv, msg, updatedText, isLatest)
                },
                onDeleteMessageForEveryone = { msg, isLatest ->
                    viewModel.deletePrivateMessageForEveryone(conv, msg, isLatest)
                },
                onSendVoiceMessage = { audioBase64, durationMs, mimeType ->
                    viewModel.sendVoiceMessage(conv, audioBase64, durationMs, mimeType)
                },
                onSendKeyboardMedia = { contentUri, linkUri, mimeType, label, preOpenedStream ->
                    viewModel.sendKeyboardMediaMessage(
                        conversation = conv,
                        contentUri = contentUri,
                        linkUri = linkUri,
                        mimeType = mimeType,
                        label = label,
                        context = context,
                        preOpenedStream = preOpenedStream
                    )
                },
                onTypingChanged = { draft -> viewModel.onChatTypingChanged(conv.id, draft) },
                onScreenshotDetected = { viewModel.reportScreenshotTaken(conv) },
                activeRoomForSharing = activeRoomForSharing,
                onShareActiveRoom = { room ->
                    viewModel.shareRoomInConversation(conv, room)
                },
                onJoinSharedRoom = onJoinSharedRoom,
                adsEnabled = adsEnabled,
                modifier = detailModifier
            )
        }
    }

    val renderMasterListPane: @Composable (Modifier) -> Unit = { listModifier ->
        Scaffold(
            modifier = listModifier,
            containerColor = VdaaMidnight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inbox",
                            style = MaterialTheme.typography.headlineMedium,
                            color = VdaaTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Chats, friends & requests",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    ThemeModeToggleButton()
                }

                Spacer(modifier = Modifier.height(12.dp))

                val tabs = listOf(
                    "Inbox (${conversations.size})" to "social_tab_inbox",
                    "Friends" to "social_tab_friends",
                    "Requests (${incomingPending.size})" to "social_tab_requests",
                    "Blocked" to "social_tab_blocked"
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(tabs.size) { idx ->
                        val (label, tag) = tabs[idx]
                        val selected = selectedTab == idx
                        FilterChip(
                            selected = selected,
                            onClick = { selectedTab = idx },
                            shape = RoundedCornerShape(999.dp),
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VdaaAccent,
                                selectedLabelColor = Color.White,
                                containerColor = VdaaSurface,
                                labelColor = VdaaTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = VdaaOutline.copy(alpha = 0.50f),
                                selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag(tag)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (selectedTab) {
                    0 -> {
                        when (val state = conversationsState) {
                            is UiState.Loading -> VdaaFeedSkeletonList(
                                count = 4,
                                testTag = "inbox_conversations_skeleton"
                            )
                            is UiState.Error -> Text(state.message, color = VdaaError)
                            is UiState.Success -> {
                                if (conversations.isEmpty()) {
                                    EmptySocialState(
                                        title = "No private conversations yet",
                                        subtitle = "Add friends inside voice rooms or random calls, then tap Chat to message privately.",
                                        actionLabel = "View Friends",
                                        onAction = { selectedTab = 1 }
                                    )
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(conversations, key = { it.id }) { conv ->
                                            val isFirst = conv.participantIds.firstOrNull() == currentUserId
                                            val otherId = conv.participantIds.firstOrNull { it != currentUserId }.orEmpty()
                                            val otherName = if (isFirst) conv.user2Name else conv.user1Name
                                            val hasUnread = currentUserId in conv.unreadByUids
                                            val lastSentByMe = conv.lastSenderId == currentUserId
                                            val lastReadByPeer = lastSentByMe && otherId.isNotBlank() && otherId !in conv.unreadByUids
                                            val otherProfile = profilesByUid[otherId]
                                            val isOtherOnline = otherProfile?.isCurrentlyOnline() == true
                                            val isBlockedThread = conv.blockedByUid.isNotBlank()
                                            val isSelected = currentConversation?.id == conv.id
                                            VdaaStudioCard(
                                                containerColor = if (hasUnread || isSelected) VdaaSurfaceElevated else VdaaSurface,
                                                accentBorder = when {
                                                    isSelected -> VdaaAccent.copy(alpha = 0.72f)
                                                    hasUnread -> VdaaTeal.copy(alpha = 0.65f)
                                                    else -> null
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { viewModel.selectConversation(conv.id) }
                                                    .testTag("conversation_card_${conv.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box {
                                                        AvatarBubble(name = otherName, size = 44.dp)
                                                        if (isOtherOnline) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomEnd)
                                                                    .size(12.dp)
                                                                    .clip(CircleShape)
                                                                    .background(VdaaGreen)
                                                                    .border(2.dp, VdaaSurface, CircleShape)
                                                                    .testTag("conversation_online_dot_$otherId")
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = otherName,
                                                                style = MaterialTheme.typography.titleMedium,
                                                                fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                                                                color = VdaaTextPrimary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            if (isOtherOnline) {
                                                                Text(
                                                                    text = "Online",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = VdaaGreen,
                                                                    fontWeight = FontWeight.Bold,
                                                                    maxLines = 1
                                                                )
                                                            } else if (isBlockedThread) {
                                                                Text(
                                                                    text = "Blocked",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = VdaaError,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                            if (hasUnread) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(8.dp)
                                                                        .background(VdaaTeal, CircleShape)
                                                                        .testTag("conversation_unread_${conv.id}")
                                                                )
                                                            }
                                                        }
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            if (lastSentByMe) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.DoneAll,
                                                                    contentDescription = if (lastReadByPeer) "Read" else "Delivered",
                                                                    tint = if (lastReadByPeer) ReadReceiptBlue else VdaaTextMuted,
                                                                    modifier = Modifier
                                                                        .size(15.dp)
                                                                        .testTag("conversation_tick_${conv.id}")
                                                                )
                                                            }
                                                            Text(
                                                                text = conv.lastMessage,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = if (hasUnread) VdaaTextPrimary else VdaaTextSecondary,
                                                                fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Icon(
                                                        imageVector = Icons.Rounded.ChatBubbleOutline,
                                                        contentDescription = null,
                                                        tint = if (hasUnread) VdaaGold else VdaaTeal
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        when (val state = friendshipsState) {
                            is UiState.Loading -> VdaaFeedSkeletonList(
                                count = 4,
                                testTag = "inbox_friends_skeleton"
                            )
                            is UiState.Error -> Text(state.message, color = VdaaError)
                            is UiState.Success -> {
                                val visibleFriends = state.data.filter { friend ->
                                    val otherId = if (friend.user1Id == currentUserId) friend.user2Id else friend.user1Id
                                    otherId !in blockedIds && friend.isMutualFollow()
                                }
                                if (visibleFriends.isEmpty()) {
                                    EmptySocialState(
                                        title = "No mutual friends yet",
                                        subtitle = "When both sides follow each other, they appear here as Friends.",
                                        actionLabel = "Check Requests",
                                        onAction = { selectedTab = 2 }
                                    )
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(visibleFriends, key = { it.id }) { friend ->
                                            val otherId = if (friend.user1Id == currentUserId) friend.user2Id else friend.user1Id
                                            val otherName = if (friend.user1Id == currentUserId) friend.user2Name else friend.user1Name
                                            val otherProfile = profilesByUid[otherId]
                                            val isOtherOnline = otherProfile?.isCurrentlyOnline() == true
                                            val presenceText = otherProfile?.presenceSubtitle() ?: "Offline"
                                            FriendRowCard(
                                                otherId = otherId,
                                                otherName = otherName,
                                                isOnline = isOtherOnline,
                                                presenceText = presenceText,
                                                onInspectProfile = {
                                                    inspectedUser = Triple(otherId, otherName, false)
                                                },
                                                onCall = {
                                                    if (onStartDirectFriendCall != null) {
                                                        onStartDirectFriendCall(otherId, otherName)
                                                    } else {
                                                        viewModel.startDirectCallWithFriend(otherId, otherName, onNavigateToCall)
                                                    }
                                                },
                                                onMessage = {
                                                    viewModel.startConversationWithFriend(otherId, otherName)
                                                },
                                                onRequestUnfriend = {
                                                    pendingUnfriend = Triple(friend.id, otherId, otherName)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        when (val state = requestsState) {
                            is UiState.Loading -> VdaaFeedSkeletonList(
                                count = 3,
                                testTag = "inbox_requests_skeleton"
                            )
                            is UiState.Error -> Text(state.message, color = VdaaError)
                            is UiState.Success -> {
                                if (state.data.isEmpty()) {
                                    EmptySocialState(
                                        title = "No friend requests",
                                        subtitle = "Incoming and outgoing requests from rooms and calls appear here."
                                    )
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(state.data, key = { it.id }) { req ->
                                            val isIncoming = req.receiverId == currentUserId
                                            val otherName = if (isIncoming) req.senderName else req.receiverName
                                            VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                        AvatarBubble(name = otherName, size = 38.dp)
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Column {
                                                            Text(
                                                                text = otherName,
                                                                style = MaterialTheme.typography.titleMedium,
                                                                color = VdaaTextPrimary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = "${if (isIncoming) "Follow back / Accept" else "Following"} · ${req.source.replace('_', ' ')} · ${req.status}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = VdaaTextSecondary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    if (isIncoming && req.status == "pending") {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            IconButton(
                                                                onClick = { viewModel.respondToRequest(req, false) },
                                                                modifier = Modifier
                                                                    .minimumInteractiveComponentSize()
                                                                    .testTag("decline_request_${req.id}")
                                                            ) {
                                                                Icon(Icons.Rounded.Close, contentDescription = "Decline", tint = VdaaError)
                                                            }
                                                            TextButton(
                                                                onClick = { viewModel.respondToRequest(req, true) },
                                                                modifier = Modifier
                                                                    .minimumInteractiveComponentSize()
                                                                    .testTag("accept_request_${req.id}")
                                                            ) {
                                                                Text("Follow back", color = VdaaTeal, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (blocks.isEmpty()) {
                            EmptySocialState(
                                title = "No blocked users",
                                subtitle = "Blocked users cannot match with you in random 1-to-1 calling."
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(blocks, key = { it.id }) { block ->
                                    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = block.blockedUsername,
                                                color = VdaaTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { viewModel.unblockUser(block.blockedUserId) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text("Unblock", color = VdaaTeal)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Back handling for mobile and split pane
    BackHandler(enabled = currentConversation != null && inspectedUser == null) {
        viewModel.selectConversation(null)
    }
    BackHandler(enabled = currentConversation == null && selectedTab != 0) {
        selectedTab = 0
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useSplitPane = maxWidth >= 720.dp
        if (useSplitPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VdaaMidnight)
            ) {
                renderMasterListPane(
                    Modifier
                        .width(370.dp)
                        .fillMaxHeight()
                )
                VerticalDivider(
                    thickness = 0.75.dp,
                    color = VdaaOutline.copy(alpha = 0.45f)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(VdaaMidnight)
                ) {
                    val tabletInspected = inspectedUser
                    if (currentConversation != null) {
                        renderDetailPane(currentConversation, Modifier.fillMaxSize())
                    } else if (tabletInspected != null) {
                        val (uid, name, startReport) = tabletInspected
                        InboxFriendProfileScreen(
                            targetUserId = uid,
                            displayName = name,
                            profile = profilesByUid[uid],
                            isBlockedByMe = uid in blockedIds,
                            isBlockedByPeer = false,
                            isTvIconEnabled = true,
                            startWithReportExpanded = startReport,
                            onToggleTvIconEnabled = {},
                            onOpenSharedTvNow = {
                                inspectedUser = null
                                viewModel.startConversationWithFriend(uid, name)
                            },
                            onStartCall = {
                                inspectedUser = null
                                if (onStartDirectFriendCall != null) {
                                    onStartDirectFriendCall(uid, name)
                                } else {
                                    viewModel.startDirectCallWithFriend(uid, name, onNavigateToCall)
                                }
                            },
                            onBlockUser = {
                                inspectedUser = null
                                viewModel.blockUser(uid, name)
                            },
                            onUnblockUser = {
                                inspectedUser = null
                                viewModel.unblockUser(uid)
                            },
                            onSubmitReport = { reason ->
                                inspectedUser = null
                                viewModel.submitReport(uid, reason)
                            },
                            onBack = { inspectedUser = null },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            VdaaEmptyStateCard(
                                icon = Icons.Rounded.ChatBubbleOutline,
                                title = "Select a conversation",
                                subtitle = "Pick a friend or chat thread on the left to message privately, send voice notes, or launch Shared TV.",
                                accentColor = VdaaTeal,
                                modifier = Modifier.widthIn(max = 420.dp)
                            )
                        }
                    }
                }
            }
        } else {
            val standaloneInspected = inspectedUser
            if (currentConversation != null) {
                renderDetailPane(currentConversation, Modifier.fillMaxSize())
            } else if (standaloneInspected != null) {
                val (uid, name, startReport) = standaloneInspected
                val isBlockedByMe = uid in blockedIds
                InboxFriendProfileScreen(
                    targetUserId = uid,
                    displayName = name,
                    profile = profilesByUid[uid],
                    isBlockedByMe = isBlockedByMe,
                    isBlockedByPeer = false,
                    isTvIconEnabled = true,
                    startWithReportExpanded = startReport,
                    onToggleTvIconEnabled = {},
                    onOpenSharedTvNow = {
                        inspectedUser = null
                        viewModel.startConversationWithFriend(uid, name)
                    },
                    onStartCall = {
                        inspectedUser = null
                        if (onStartDirectFriendCall != null) {
                            onStartDirectFriendCall(uid, name)
                        } else {
                            viewModel.startDirectCallWithFriend(uid, name, onNavigateToCall)
                        }
                    },
                    onBlockUser = {
                        inspectedUser = null
                        viewModel.blockUser(uid, name)
                    },
                    onUnblockUser = {
                        inspectedUser = null
                        viewModel.unblockUser(uid)
                    },
                    onSubmitReport = { reason ->
                        inspectedUser = null
                        viewModel.submitReport(uid, reason)
                    },
                    onBack = { inspectedUser = null },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                renderMasterListPane(Modifier.fillMaxSize())
            }
        }
    }

    pendingUnfriend?.let { (friendshipId, _, friendName) ->
        AlertDialog(
            onDismissRequest = { pendingUnfriend = null },
            containerColor = VdaaSurface,
            title = { Text("Unfollow $friendName?", color = VdaaTextPrimary) },
            text = {
                Text(
                    text = "This only unfollows $friendName on your side — they will still see you in their list. After unfollowing, only 3 messages can be sent until you follow again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingUnfriend = null
                        viewModel.removeFriend(friendshipId, friendName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaError),
                    modifier = Modifier.testTag("confirm_unfriend_btn")
                ) {
                    Text("Unfollow")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnfriend = null }) {
                    Text("Cancel", color = VdaaTextSecondary)
                }
            }
        )
    }
}

@Composable
internal fun FriendRowCard(
    otherId: String,
    otherName: String,
    isOnline: Boolean = false,
    presenceText: String = "Offline",
    onInspectProfile: () -> Unit = {},
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onRequestUnfriend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalVdaaDarkTheme.current
    val onTeal = if (isDark) VdaaMidnightDeep else Color.White

    VdaaStudioCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("friend_row_$otherId")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onMessage)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("friend_profile_$otherId")
            ) {
                Box {
                    AvatarBubble(name = otherName, size = 44.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) VdaaGreen else VdaaTextMuted.copy(alpha = 0.55f))
                            .border(2.dp, VdaaSurface, CircleShape)
                            .testTag("friend_online_dot_$otherId")
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = presenceText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOnline) VdaaGreen else VdaaTextMuted,
                        fontWeight = if (isOnline) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isOnline) {
                    Surface(
                        color = VdaaGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.75.dp, VdaaGreen.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Online",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.75.dp,
                color = VdaaOutline.copy(alpha = 0.25f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onMessage,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = onTeal),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("message_friend_$otherId")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chat", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                IconButton(
                    onClick = onCall,
                    modifier = Modifier
                        .size(44.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("call_friend_$otherId")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneInTalk,
                        contentDescription = "Voice call $otherName",
                        tint = VdaaTeal
                    )
                }
                IconButton(
                    onClick = onInspectProfile,
                    modifier = Modifier
                        .size(44.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("friend_profile_info_$otherId")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Profile & safety for $otherName",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onRequestUnfriend,
                    modifier = Modifier
                        .size(44.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("unfriend_btn_$otherId")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonRemove,
                        contentDescription = "Unfollow $otherName",
                        tint = VdaaError
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySocialState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    VdaaEmptyStateCard(
        icon = Icons.Rounded.Group,
        title = title,
        subtitle = subtitle,
        accentColor = VdaaGold,
        actionLabel = actionLabel,
        onAction = onAction
    )
}

private val ReadReceiptBlue = Color(0xFF38BDF8)

@Composable
internal fun MessageReadReceiptTick(
    messageId: String,
    isDelivered: Boolean,
    isRead: Boolean,
    modifier: Modifier = Modifier,
    unseenTint: Color = Color.White.copy(alpha = 0.78f)
) {
    val icon = if (isDelivered || isRead) Icons.Rounded.DoneAll else Icons.Rounded.Done
    val tint = when {
        isRead -> ReadReceiptBlue
        else -> unseenTint
    }
    val label = when {
        isRead -> "Read"
        isDelivered -> "Delivered"
        else -> "Sending"
    }
    Icon(
        imageVector = icon,
        contentDescription = label,
        tint = tint,
        modifier = modifier
            .size(15.dp)
            .testTag("private_msg_tick_$messageId")
    )
}

private val SentBubbleVeryLightPink = Color(0xFFEFF6FF)
private val SentBubbleVeryLightPinkBorder = Color(0xFFBFDBFE)
private val SentBubbleDarkInk = Color(0xFF0F172A)
private val SentBubbleMetaInk = Color(0xFF3B5A80)
private val SentBubbleLinkInk = Color(0xFF1D4ED8)

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PrivateChatThreadView(
    conversation: Conversation,
    currentUserId: String,
    messages: List<PrivateMessage>,
    otherProfile: UserProfile? = null,
    typingUsers: List<TypingStatus> = emptyList(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onStartCall: () -> Unit,
    onOpenUserProfile: (startWithReport: Boolean) -> Unit = {},
    onBlock: () -> Unit,
    onUnblock: () -> Unit = {},
    onReFollow: () -> Unit = {},
    onSend: (String) -> Unit = {},
    onSendWithAck: ((String, onAccepted: () -> Unit) -> Unit)? = null,
    onSendImage: (uri: Uri, highQuality: Boolean, caption: String) -> Unit = { _, _, _ -> },
    onSendGifUrl: (url: String, title: String) -> Unit = { _, _ -> },
    onSendGifUri: (Uri) -> Unit = {},
    onRequestGifApproval: () -> Unit = {},
    onRespondGifApproval: (accept: Boolean) -> Unit = {},
    onDisableGifApproval: () -> Unit = {},
    onEditMessage: (message: PrivateMessage, newText: String, isLatest: Boolean) -> Unit = { _, _, _ -> },
    onDeleteMessageForEveryone: (message: PrivateMessage, isLatest: Boolean) -> Unit = { _, _ -> },
    onSendVoiceMessage: (audioBase64: String, durationMs: Long, mimeType: String) -> Unit = { _, _, _ -> },
    onSendKeyboardMedia: (contentUri: Uri?, linkUri: Uri?, mimeType: String?, label: String, preOpenedStream: InputStream?) -> Unit = { _, _, _, _, stream ->
        try {
            stream?.close()
        } catch (_: Throwable) {
        }
    },
    onTypingChanged: (String) -> Unit = {},
    onScreenshotDetected: () -> Unit = {},
    activeRoomForSharing: VoiceRoom? = null,
    onShareActiveRoom: (VoiceRoom) -> Unit = {},
    onJoinSharedRoom: (roomId: String) -> Unit = {},
    isTvIconEnabled: Boolean = true,
    hasFriendshipRecord: Boolean = true,
    onStartCoBrowse: () -> Unit = {},
    onAcceptCoBrowse: () -> Unit = {},
    onNavigateCoBrowse: (String) -> Unit = {},
    onSyncCoBrowsePlayback: (playing: Boolean, positionSec: Long) -> Unit = { _, _ -> },
    onCloseCoBrowse: () -> Unit = {},
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findActivity() }
    val isFirst = conversation.participantIds.firstOrNull() == currentUserId
    val otherName = if (isFirst) conversation.user2Name else conversation.user1Name
    val isOtherOnline = otherProfile?.isCurrentlyOnline() == true
    val presenceSubtitle = otherProfile?.presenceSubtitle() ?: "Offline"

    val isBlockedByPeer = conversation.blockedByUid.isNotBlank() && conversation.blockedByUid != currentUserId
    val isBlockedByMe = conversation.blockedByUid == currentUserId
    val blockedByDisplayName = conversation.blockedByName.ifBlank { otherName }
    val isUnfollowActive = conversation.isUnfollowActive()
    val isUnfollowedByMe = conversation.isUnfollowedBy(currentUserId)
    val unfollowMessagesLeft = conversation.remainingMessagesAfterUnfollow(currentUserId)
    val isUnfollowLimitReached = conversation.isPostUnfollowLimitReached(currentUserId)
    val requiresMutualFollowFirst = !hasFriendshipRecord && !isUnfollowActive && !isBlockedByMe && !isBlockedByPeer
    val canSendMessage = !isBlockedByMe &&
        (!isBlockedByPeer || !conversation.lastChanceUsed) &&
        !isUnfollowLimitReached &&
        !requiresMutualFollowFirst

    val isGifApproved = !isBlockedByMe && !isBlockedByPeer && conversation.isGifApprovedForBoth()
    val isGifIncoming = !isBlockedByMe && !isBlockedByPeer && conversation.isGifIncomingRequestFor(currentUserId)
    val isGifWaiting = !isBlockedByMe && !isBlockedByPeer && conversation.isGifWaitingForPeerFrom(currentUserId)

    val isCoBrowseAccepted = !isBlockedByMe && !isBlockedByPeer && conversation.isCoBrowseAcceptedForBoth()
    val isCoBrowseIncoming = !isBlockedByMe && !isBlockedByPeer && conversation.isCoBrowseIncomingInviteFor(currentUserId)
    val isCoBrowseWaiting = !isBlockedByMe && !isBlockedByPeer && conversation.isCoBrowseWaitingForPeerFrom(currentUserId)
    var isTvExpandedFullscreen by remember(conversation.id) { mutableStateOf(false) }
    var isTvPanelHiddenLocally by remember(conversation.id) { mutableStateOf(false) }

    LaunchedEffect(conversation.coBrowseStatus) {
        if (!conversation.isCoBrowseAcceptedForBoth()) {
            isTvExpandedFullscreen = false
        }
        if (conversation.coBrowseStatus != "off") {
            isTvPanelHiddenLocally = false
        }
    }

    BackHandler(enabled = isCoBrowseAccepted && !isTvPanelHiddenLocally && isTvExpandedFullscreen) {
        isTvExpandedFullscreen = false
    }

    val draftState = rememberTextFieldState()
    var hasTypedInThread by remember(conversation.id) { mutableStateOf(false) }
    val composerInteractionSource = remember { MutableInteractionSource() }
    val isComposerFocused by composerInteractionSource.collectIsFocusedAsState()
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showGifPicker by remember { mutableStateOf(false) }
    var showGifApprovalDialog by remember(conversation.id) { mutableStateOf(false) }
    var messageOptionsTarget by remember { mutableStateOf<PrivateMessage?>(null) }
    var editingMessageTarget by remember { mutableStateOf<PrivateMessage?>(null) }
    var editDraftText by remember { mutableStateOf("") }
    var deleteConfirmTarget by remember { mutableStateOf<PrivateMessage?>(null) }
    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }
    var fullscreenGifMedia by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingImageUri by remember(conversation.id) { mutableStateOf<Uri?>(null) }
    var sendImageAsHd by remember(conversation.id) { mutableStateOf(false) }
    var pendingImageCaption by remember(conversation.id) { mutableStateOf("") }
    var replyingToMessage by remember(conversation.id) { mutableStateOf<PrivateMessage?>(null) }

    LaunchedEffect(conversation.gifApprovalStatus) {
        if (!conversation.isGifApprovedForBoth()) {
            showGifPicker = false
        }
    }
    val listState = rememberLazyListState()
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val isKeyboardOpen = imeBottomPx > 0
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val uiScope = androidx.compose.runtime.rememberCoroutineScope()

    val voiceNoteManager = remember(context.applicationContext) {
        InboxVoiceNoteManager(context.applicationContext)
    }
    DisposableEffect(voiceNoteManager) {
        onDispose { voiceNoteManager.release() }
    }
    val isRecordingVoice by voiceNoteManager.isRecording.collectAsStateWithLifecycle()
    val recordingElapsedMs by voiceNoteManager.recordingElapsedMs.collectAsStateWithLifecycle()
    val recordingAmplitude by voiceNoteManager.recordingAmplitude.collectAsStateWithLifecycle()
    val voicePlaybackState by voiceNoteManager.playbackState.collectAsStateWithLifecycle()
    var isSlidingToCancelVoice by remember { mutableStateOf(false) }
    var hasMicPermission by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        uiScope.launch {
            if (granted) {
                snackbarHostState.showSnackbar("Mic ready — hold the mic button to record a voice message.")
            } else {
                snackbarHostState.showSnackbar("Microphone permission is needed to record voice messages.")
            }
        }
    }
    val latestOnSendVoiceMessage by rememberUpdatedState(onSendVoiceMessage)

    val latestCanSend by rememberUpdatedState(canSendMessage)
    val latestOnSendKeyboardMedia by rememberUpdatedState(onSendKeyboardMedia)
    val receiveContentListener = remember(context) {
        ReceiveContentListener { transferableContent ->
            if (!latestCanSend) {
                return@ReceiveContentListener transferableContent
            }
            val clipData = transferableContent.clipEntry.clipData
            val description = clipData.description
            var detectedMimeType: String? = null
            for (i in 0 until description.mimeTypeCount) {
                val mt = description.getMimeType(i)
                if (mt != null && mt.startsWith("image/", ignoreCase = true)) {
                    detectedMimeType = mt.lowercase(Locale.ROOT)
                    break
                }
            }
            val hasImageContent = transferableContent.hasMediaType(MediaType.Image) || detectedMimeType != null
            if (!hasImageContent) {
                return@ReceiveContentListener transferableContent
            }
            val linkUri = transferableContent.platformTransferableContent?.linkUri
            val label = description.label?.toString()?.trim().orEmpty()
            var handledAny = false
            val remaining = transferableContent.consume { item ->
                val contentUri = item.uri
                if (contentUri != null) {
                    handledAny = true
                    val preOpened = try {
                        context.contentResolver.openInputStream(contentUri)
                    } catch (_: Throwable) {
                        null
                    }
                    latestOnSendKeyboardMedia(contentUri, linkUri, detectedMimeType, label, preOpened)
                    true
                } else {
                    false
                }
            }
            if (!handledAny && linkUri != null) {
                latestOnSendKeyboardMedia(null, linkUri, detectedMimeType, label, null)
                return@ReceiveContentListener null
            }
            remaining
        }
    }

    // Zero-permission Android Photo Picker for sending images in Inbox (opens WhatsApp-style HD preview)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && canSendMessage) {
            pendingImageUri = uri
            sendImageAsHd = false
            pendingImageCaption = ""
        }
    }

    // Zero-permission Android Photo Picker filtered to animated GIFs on device
    val gifPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && canSendMessage) {
            showGifPicker = false
            onSendGifUri(uri)
        }
    }

    // Block screenshots inside Inbox chat (renders black on capture) + notify if OS signals capture
    DisposableEffect(conversation.id, hostActivity) {
        try {
            hostActivity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } catch (_: Throwable) {
        }
        var registeredCallback: Any? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hostActivity != null) {
            val cb = Activity.ScreenCaptureCallback {
                onScreenshotDetected()
            }
            registeredCallback = cb
            try {
                hostActivity.registerScreenCaptureCallback(hostActivity.mainExecutor, cb)
            } catch (_: Throwable) {
            }
        }
        onDispose {
            onTypingChanged("")
            try {
                hostActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } catch (_: Throwable) {
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                hostActivity != null &&
                registeredCallback is Activity.ScreenCaptureCallback
            ) {
                try {
                    hostActivity.unregisterScreenCaptureCallback(registeredCallback)
                } catch (_: Throwable) {
                }
            }
        }
    }

    // Keep latest messages smoothly visible above the composer when new messages arrive,
    // when the keyboard opens (WhatsApp-style), or when emoji/GIF drawers open.
    LaunchedEffect(messages.size, isKeyboardOpen, showEmojiPicker, showGifPicker) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(isKeyboardOpen) {
        if (isKeyboardOpen && showEmojiPicker) {
            showEmojiPicker = false
        }
    }

    LaunchedEffect(draftState.text) {
        val currentText = draftState.text.toString()
        if (currentText.isNotEmpty() || hasTypedInThread) {
            hasTypedInThread = true
            onTypingChanged(currentText)
        }
    }

    fun sendMessageText(text: String, clearDraft: Boolean) {
        if (!canSendMessage) return
        val clean = text.trim()
        if (clean.isNotEmpty()) {
            if (onSendWithAck != null) {
                onSendWithAck(clean) {
                    if (clearDraft) {
                        draftState.clearText()
                        onTypingChanged("")
                    }
                }
            } else {
                onSend(clean)
                if (clearDraft) {
                    draftState.clearText()
                    onTypingChanged("")
                }
            }
        }
    }

    fun submitDraft() {
        val raw = draftState.text.toString().trim()
        if (raw.isEmpty()) return
        val reply = replyingToMessage
        val outgoing = if (reply != null) {
            val replySender = if (reply.senderId == currentUserId) "You" else reply.senderName.ifBlank { otherName }
            val snippet = when {
                reply.messageType == "image" -> "📷 Photo"
                reply.messageType == "gif" -> "🎞️ GIF"
                reply.isVoiceMessage -> "🎤 Voice note"
                else -> reply.content.lineSequence()
                    .firstOrNull { !it.startsWith("↩ ") }
                    .orEmpty()
                    .trim()
                    .take(70)
                    .ifBlank { reply.content.take(70) }
            }
            "↩ $replySender: $snippet\n$raw"
        } else {
            raw
        }
        replyingToMessage = null
        sendMessageText(outgoing, clearDraft = true)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VdaaMidnight,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Surface(color = VdaaMidnightDeep, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = if (isKeyboardOpen) 4.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("private_chat_back_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = VdaaTextPrimary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenUserProfile(false) }
                                .testTag("private_chat_profile_header")
                        ) {
                            Box {
                                AvatarBubble(name = otherName, size = if (isKeyboardOpen) 30.dp else 34.dp)
                                if (isOtherOnline) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(VdaaGreen)
                                            .border(1.5.dp, VdaaMidnightDeep, CircleShape)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = otherName,
                                    style = if (isKeyboardOpen) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                    color = VdaaTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = presenceSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOtherOnline) VdaaGreen else VdaaTextMuted,
                                    fontWeight = if (isOtherOnline) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("private_chat_presence_text")
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if ((isTvIconEnabled || conversation.coBrowseStatus != "off") && !isBlockedByMe && !isBlockedByPeer) {
                            val tvIconTint = when {
                                isCoBrowseAccepted -> VdaaGreen
                                isCoBrowseIncoming || isCoBrowseWaiting -> VdaaGold
                                else -> VdaaTeal
                            }
                            IconButton(
                                onClick = {
                                    when {
                                        conversation.coBrowseStatus == "off" -> onStartCoBrowse()
                                        isCoBrowseIncoming -> onAcceptCoBrowse()
                                        else -> isTvPanelHiddenLocally = !isTvPanelHiddenLocally
                                    }
                                },
                                modifier = Modifier.testTag("private_chat_tv_btn")
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tv,
                                        contentDescription = when {
                                            isCoBrowseAccepted -> "Toggle Shared TV browser"
                                            isCoBrowseIncoming -> "Accept Shared TV invite"
                                            isCoBrowseWaiting -> "Shared TV waiting for $otherName"
                                            else -> "Start Shared TV browser with $otherName"
                                        },
                                        tint = tvIconTint
                                    )
                                    if (isCoBrowseAccepted || isCoBrowseIncoming || isCoBrowseWaiting) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (isCoBrowseAccepted) VdaaGreen else VdaaGold)
                                                .border(1.dp, VdaaMidnightDeep, CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(onClick = onStartCall, modifier = Modifier.testTag("private_chat_call_btn")) {
                            Icon(Icons.Rounded.PhoneInTalk, contentDescription = "Voice call $otherName", tint = VdaaTeal)
                        }
                        IconButton(
                            onClick = { onOpenUserProfile(true) },
                            modifier = Modifier.testTag("private_chat_report_btn")
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = "Report $otherName", tint = VdaaError)
                        }
                    }
                }
            }

            // Shared TV Co-Browse Area: gated strictly on BOTH friends accepting
            val showActiveTvWindow = isCoBrowseAccepted && !isTvPanelHiddenLocally
            when {
                isCoBrowseIncoming -> {
                    IncomingSharedTvInviteCard(
                        initiatorName = conversation.coBrowseInitiatorName.ifBlank { otherName },
                        requestedUrl = conversation.coBrowseUrl,
                        onAccept = onAcceptCoBrowse,
                        onDecline = onCloseCoBrowse
                    )
                }
                isCoBrowseWaiting && !isTvPanelHiddenLocally -> {
                    WaitingForPeerSharedTvPanel(
                        friendName = otherName,
                        currentRequestedUrl = conversation.coBrowseUrl,
                        onUpdatePendingUrl = onNavigateCoBrowse,
                        onCancelRequest = onCloseCoBrowse
                    )
                }
                showActiveTvWindow -> {
                    InboxSharedTvBrowserWindow(
                        conversation = conversation,
                        currentUserId = currentUserId,
                        friendName = otherName,
                        isExpandedFullscreen = isTvExpandedFullscreen,
                        onToggleExpandedFullscreen = { isTvExpandedFullscreen = !isTvExpandedFullscreen },
                        onNavigateUrl = onNavigateCoBrowse,
                        onSyncPlayback = onSyncCoBrowsePlayback,
                        onCloseTv = {
                            isTvExpandedFullscreen = false
                            onCloseCoBrowse()
                        },
                        adsEnabled = adsEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (isTvExpandedFullscreen) 1f else if (isKeyboardOpen) 0.42f else 0.56f)
                    )
                }
            }

            // Mutual GIF Approval Banner (Friend A requests -> Friend B approves -> Both can send GIFs)
            when {
                isGifIncoming -> {
                    Surface(
                        color = VdaaGold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("gif_incoming_request_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GifBox,
                                contentDescription = "GIF approval request",
                                tint = VdaaGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${conversation.gifRequesterName.ifBlank { otherName }} wants to enable GIFs",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Approve so both of you can send GIFs in this chat.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary
                                )
                            }
                            TextButton(
                                onClick = { onRespondGifApproval(false) },
                                modifier = Modifier.testTag("gif_decline_btn")
                            ) {
                                Text("Decline", color = VdaaError, fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = { onRespondGifApproval(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VdaaTeal,
                                    contentColor = VdaaMidnightDeep
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("gif_approve_btn")
                            ) {
                                Text("Approve", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                isGifWaiting -> {
                    Surface(
                        color = VdaaSurfaceElevated,
                        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("gif_waiting_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GifBox,
                                    contentDescription = null,
                                    tint = VdaaGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "GIF request sent — waiting for $otherName to approve",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VdaaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onDisableGifApproval,
                                modifier = Modifier.testTag("gif_cancel_request_btn")
                            ) {
                                Text("Cancel", color = VdaaError, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (!(showActiveTvWindow && isTvExpandedFullscreen)) {
            val messagesWeight = if (showActiveTvWindow) {
                if (isKeyboardOpen) 0.58f else 0.44f
            } else {
                1f
            }

            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(messagesWeight)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptySocialState(
                        title = "Start chatting with $otherName",
                        subtitle = "Send messages, photos, voice notes & emojis privately."
                    )
                }
            } else {
                val latestMessageId = messages.lastOrNull()?.id
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(messagesWeight)
                        .fillMaxWidth()
                        .testTag("private_chat_messages_list"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val mine = msg.senderId == currentUserId
                        val timestampText = msg.createdAt?.toDate()?.let { timeFormat.format(it) } ?: "now"
                        val metaLabel = buildString {
                            if (!mine) append("${msg.senderName.ifBlank { otherName }} · ")
                            if (msg.edited && !msg.deletedForEveryone) append("Edited · ")
                            append(timestampText)
                        }
                        if (msg.messageType == "screenshot_alert") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = VdaaGold.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.45f)),
                                    modifier = Modifier.testTag("screenshot_alert_pill_${msg.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Screenshot,
                                            contentDescription = "Screenshot alert",
                                            tint = VdaaGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${msg.content} · $timestampText",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaGold,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        } else if (msg.messageType == "text" && msg.content.startsWith("📞 ")) {
                            val lowerCallText = msg.content.lowercase(Locale.ROOT)
                            val isBadOutcome = lowerCallText.contains("missed") ||
                                lowerCallText.contains("declined") ||
                                lowerCallText.contains("unanswered")
                            val callAccent = if (isBadOutcome) VdaaError else VdaaGreen
                            val callIcon = when {
                                lowerCallText.contains("missed") -> Icons.Rounded.CallMissed
                                lowerCallText.contains("declined") || lowerCallText.contains("unanswered") -> Icons.Rounded.CallEnd
                                else -> Icons.Rounded.Call
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = VdaaSurfaceElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, callAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .widthIn(max = 290.dp)
                                        .clickable { onStartCall() }
                                        .testTag("call_log_card_${msg.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(callAccent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = callIcon,
                                                contentDescription = "Call log",
                                                tint = callAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f, fill = false)) {
                                            Text(
                                                text = msg.content.removePrefix("📞 ").trim(),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = VdaaTextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "$timestampText · Tap to call back",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = callAccent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            var swipeOffsetPx by remember(msg.id) { mutableFloatStateOf(0f) }
                            val swipeReplyThresholdPx = with(density) { 56.dp.toPx() }
                            val maxSwipePx = with(density) { 78.dp.toPx() }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(msg.id, canSendMessage) {
                                        if (!canSendMessage || msg.deletedForEveryone) return@pointerInput
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (swipeOffsetPx >= swipeReplyThresholdPx) {
                                                    replyingToMessage = msg
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                swipeOffsetPx = 0f
                                            },
                                            onDragCancel = { swipeOffsetPx = 0f },
                                            onHorizontalDrag = { _, dragAmount ->
                                                val next = (swipeOffsetPx + dragAmount).coerceIn(0f, maxSwipePx)
                                                swipeOffsetPx = next
                                            }
                                        )
                                    }
                            ) {
                                if (swipeOffsetPx > 8f) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(start = 6.dp)
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(VdaaTeal.copy(alpha = (swipeOffsetPx / swipeReplyThresholdPx).coerceIn(0.2f, 0.9f) * 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                                            contentDescription = "Reply",
                                            tint = VdaaTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset { IntOffset(swipeOffsetPx.roundToInt(), 0) },
                                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                                ) {
                                if (msg.deletedForEveryone) {
                                    Surface(
                                        color = if (mine) SentBubbleVeryLightPink.copy(alpha = 0.65f) else VdaaSurfaceElevated.copy(alpha = 0.72f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (mine) SentBubbleVeryLightPinkBorder.copy(alpha = 0.7f) else VdaaOutline.copy(alpha = 0.35f)
                                        ),
                                        shape = RoundedCornerShape(
                                            topStart = 16.dp,
                                            topEnd = 16.dp,
                                            bottomStart = if (mine) 16.dp else 4.dp,
                                            bottomEnd = if (mine) 4.dp else 16.dp
                                        ),
                                        modifier = Modifier
                                            .widthIn(max = 285.dp)
                                            .testTag("private_deleted_bubble_${msg.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Block,
                                                    contentDescription = "Deleted message",
                                                    tint = if (mine) SentBubbleMetaInk else VdaaTextMuted,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = if (mine) "You deleted this message" else "This message was deleted",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                                    color = if (mine) SentBubbleMetaInk else VdaaTextMuted
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = if (mine) timestampText else "${msg.senderName.ifBlank { otherName }} · $timestampText",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (mine) SentBubbleMetaInk else VdaaTextSecondary
                                            )
                                        }
                                    }
                                } else if (msg.messageType == "room_invite" && msg.roomId.isNotBlank()) {
                                    Box(
                                        modifier = Modifier.combinedClickable(
                                            onClick = { if (mine) messageOptionsTarget = msg },
                                            onLongClick = { if (mine) messageOptionsTarget = msg }
                                        )
                                    ) {
                                        RoomInviteMessageCard(
                                            message = msg,
                                            mine = mine,
                                            senderLabel = if (mine) "You" else msg.senderName.ifBlank { otherName },
                                            timestampText = timestampText,
                                            onJoinRoom = { onJoinSharedRoom(msg.roomId) }
                                        )
                                    }
                                } else if (msg.messageType == "image" && msg.imageDataBase64.isNotBlank()) {
                                    val bitmap = remember(msg.id, msg.imageDataBase64) {
                                        try {
                                            val bytes = Base64.decode(msg.imageDataBase64, Base64.DEFAULT)
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                        } catch (_: Throwable) {
                                            null
                                        }
                                    }
                                    Surface(
                                        color = if (mine) SentBubbleVeryLightPink else VdaaSurfaceElevated,
                                        border = if (mine) BorderStroke(1.dp, SentBubbleVeryLightPinkBorder) else null,
                                        shape = RoundedCornerShape(
                                            topStart = 16.dp,
                                            topEnd = 16.dp,
                                            bottomStart = if (mine) 16.dp else 4.dp,
                                            bottomEnd = if (mine) 4.dp else 16.dp
                                        ),
                                        modifier = Modifier
                                            .widthIn(max = 260.dp)
                                            .combinedClickable(
                                                onClick = { fullscreenImageBase64 = msg.imageDataBase64 },
                                                onLongClick = { if (mine) messageOptionsTarget = msg }
                                            )
                                            .testTag("private_image_bubble_${msg.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(6.dp)) {
                                            if (bitmap != null) {
                                                Image(
                                                    bitmap = bitmap,
                                                    contentDescription = "Photo message from ${msg.senderName}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 120.dp, max = 240.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                )
                                            } else {
                                                Text(
                                                    text = "Photo unavailable",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (mine) SentBubbleDarkInk else VdaaTextSecondary,
                                                    modifier = Modifier.padding(8.dp)
                                                )
                                            }
                                            if (msg.content.isNotBlank() && msg.content != "📷 Photo") {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                LinkifiedMessageText(
                                                    text = msg.content,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (mine) SentBubbleDarkInk else VdaaTextPrimary,
                                                    linkColor = if (mine) SentBubbleLinkInk else VdaaTeal,
                                                    modifier = Modifier.padding(horizontal = 6.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = metaLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (mine) SentBubbleMetaInk else VdaaTextSecondary
                                                )
                                                if (mine) {
                                                    MessageReadReceiptTick(
                                                        messageId = msg.id,
                                                        isDelivered = msg.createdAt != null,
                                                        isRead = msg.read,
                                                        unseenTint = SentBubbleMetaInk
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (msg.messageType == "gif" && (msg.gifUrl.isNotBlank() || msg.imageDataBase64.isNotBlank())) {
                                    var gifAspectRatio by remember(msg.id) { mutableStateOf<Float?>(null) }
                                    Surface(
                                        color = if (mine) SentBubbleVeryLightPink else VdaaSurfaceElevated,
                                        border = if (mine) BorderStroke(1.dp, SentBubbleVeryLightPinkBorder) else null,
                                        shape = RoundedCornerShape(
                                            topStart = 16.dp,
                                            topEnd = 16.dp,
                                            bottomStart = if (mine) 16.dp else 4.dp,
                                            bottomEnd = if (mine) 4.dp else 16.dp
                                        ),
                                        modifier = Modifier
                                            .widthIn(min = 150.dp, max = 260.dp)
                                            .combinedClickable(
                                                onClick = { fullscreenGifMedia = msg.gifUrl to msg.imageDataBase64 },
                                                onLongClick = { if (mine) messageOptionsTarget = msg }
                                            )
                                            .testTag("private_gif_bubble_${msg.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .then(
                                                        if (gifAspectRatio != null) {
                                                            Modifier.aspectRatio(gifAspectRatio!!)
                                                        } else {
                                                            Modifier.heightIn(min = 100.dp, max = 260.dp)
                                                        }
                                                    )
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(VdaaMidnightDeep)
                                            ) {
                                                AnimatedGifMedia(
                                                    gifUrl = msg.gifUrl,
                                                    gifDataBase64 = msg.imageDataBase64,
                                                    contentDescription = "Animated GIF from ${msg.senderName}",
                                                    contentScale = ContentScale.Fit,
                                                    onAspectRatioResolved = { ratio ->
                                                        if (gifAspectRatio == null) gifAspectRatio = ratio
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .then(
                                                            if (gifAspectRatio != null) {
                                                                Modifier.fillMaxHeight()
                                                            } else {
                                                                Modifier.heightIn(min = 100.dp, max = 260.dp)
                                                            }
                                                        )
                                                )
                                                Surface(
                                                    color = VdaaGold.copy(alpha = 0.92f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(6.dp)
                                                ) {
                                                    Text(
                                                        text = "GIF",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VdaaMidnightDeep,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (msg.content.isNotBlank() && msg.content != "🎞️ GIF" && msg.content != "GIF") {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                LinkifiedMessageText(
                                                    text = msg.content,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (mine) SentBubbleDarkInk else VdaaTextPrimary,
                                                    linkColor = if (mine) SentBubbleLinkInk else VdaaTeal,
                                                    modifier = Modifier.padding(horizontal = 6.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = metaLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (mine) SentBubbleMetaInk else VdaaTextSecondary
                                                )
                                                if (mine) {
                                                    MessageReadReceiptTick(
                                                        messageId = msg.id,
                                                        isDelivered = msg.createdAt != null,
                                                        isRead = msg.read,
                                                        unseenTint = SentBubbleMetaInk
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (msg.isVoiceMessage) {
                                    Box(
                                        modifier = Modifier.combinedClickable(
                                            onClick = { if (mine) messageOptionsTarget = msg },
                                            onLongClick = { if (mine) messageOptionsTarget = msg }
                                        )
                                    ) {
                                        InboxVoiceNoteBubble(
                                            message = msg,
                                            mine = mine,
                                            senderLabel = if (mine) "You" else msg.senderName.ifBlank { otherName },
                                            timestampText = timestampText,
                                            playbackState = voicePlaybackState,
                                            onTogglePlay = {
                                                voiceNoteManager.togglePlayback(
                                                    messageId = msg.id,
                                                    audioBase64 = msg.audioDataBase64,
                                                    fallbackDurationMs = msg.audioDurationMs
                                                )
                                            }
                                        )
                                    }
                                } else {
                                    Surface(
                                        color = if (mine) SentBubbleVeryLightPink else VdaaSurfaceElevated,
                                        border = if (mine) BorderStroke(1.dp, SentBubbleVeryLightPinkBorder) else null,
                                        shape = RoundedCornerShape(
                                            topStart = 16.dp,
                                            topEnd = 16.dp,
                                            bottomStart = if (mine) 16.dp else 4.dp,
                                            bottomEnd = if (mine) 4.dp else 16.dp
                                        ),
                                        modifier = Modifier
                                            .widthIn(max = 285.dp)
                                            .combinedClickable(
                                                onClick = { if (mine) messageOptionsTarget = msg },
                                                onLongClick = { if (mine) messageOptionsTarget = msg }
                                            )
                                            .testTag("private_message_bubble_${msg.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)) {
                                            val firstNewline = msg.content.indexOf('\n')
                                            if (msg.content.startsWith("↩ ") && firstNewline > 0) {
                                                val quoteHeader = msg.content.substring(2, firstNewline)
                                                val replyBody = msg.content.substring(firstNewline + 1)
                                                Surface(
                                                    color = if (mine) Color(0x14000000) else VdaaMidnightDeep.copy(alpha = 0.72f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(bottom = 5.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .width(3.dp)
                                                                .height(28.dp)
                                                                .clip(RoundedCornerShape(2.dp))
                                                                .background(if (mine) SentBubbleLinkInk else VdaaTeal)
                                                        )
                                                        Spacer(modifier = Modifier.width(7.dp))
                                                        Text(
                                                            text = quoteHeader,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (mine) SentBubbleMetaInk else VdaaTextSecondary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                LinkifiedMessageText(
                                                    text = replyBody,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (mine) SentBubbleDarkInk else VdaaTextPrimary,
                                                    linkColor = if (mine) SentBubbleLinkInk else VdaaTeal
                                                )
                                            } else {
                                                LinkifiedMessageText(
                                                    text = msg.content,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (mine) SentBubbleDarkInk else VdaaTextPrimary,
                                                    linkColor = if (mine) SentBubbleLinkInk else VdaaTeal
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = metaLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (mine) SentBubbleMetaInk else VdaaTextSecondary
                                                )
                                                if (mine) {
                                                    MessageReadReceiptTick(
                                                        messageId = msg.id,
                                                        isDelivered = msg.createdAt != null,
                                                        isRead = msg.read,
                                                        unseenTint = SentBubbleMetaInk
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            }

            // Blocked Banner: Last-Chance 1-Message Notice or Blocker Unblock Strip
            if (isBlockedByPeer) {
                Surface(
                    color = VdaaError.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("blocked_last_chance_banner")
                ) {
                    Text(
                        text = if (!conversation.lastChanceUsed) {
                            "This is your last message because $blockedByDisplayName blocked you."
                        } else {
                            "You have used your last message because $blockedByDisplayName blocked you."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaError,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else if (isBlockedByMe) {
                Surface(
                    color = VdaaSurfaceElevated,
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("blocked_by_me_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "You blocked $otherName.",
                            style = MaterialTheme.typography.labelMedium,
                            color = VdaaTextSecondary
                        )
                        TextButton(
                            onClick = onUnblock,
                            modifier = Modifier.testTag("chat_unblock_btn")
                        ) {
                            Text("Unblock", color = VdaaTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (requiresMutualFollowFirst) {
                Surface(
                    color = VdaaGold.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("mutual_follow_required_banner")
                ) {
                    Text(
                        text = "Both you and $otherName need to follow each other before sending a message for the first time.",
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaGold,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else if (isUnfollowActive) {
                Surface(
                    color = if (isUnfollowLimitReached) VdaaError.copy(alpha = 0.12f) else VdaaAccent.copy(alpha = 0.10f),
                    border = BorderStroke(
                        1.dp,
                        if (isUnfollowLimitReached) VdaaError.copy(alpha = 0.45f) else VdaaAccent.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("unfollow_message_limit_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when {
                                isUnfollowLimitReached -> "3/3 messages sent after unfollow. Messages are locked."
                                isUnfollowedByMe -> "You unfollowed $otherName · $unfollowMessagesLeft of 3 messages left"
                                else -> "$otherName unfollowed you · $unfollowMessagesLeft of 3 messages left"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isUnfollowLimitReached) VdaaError else VdaaTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (isUnfollowedByMe) {
                            TextButton(
                                onClick = onReFollow,
                                modifier = Modifier.testTag("chat_refollow_btn")
                            ) {
                                Text("Follow", color = VdaaAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Live "User is typing..." indicator right above the composer
            TypingIndicatorBar(
                typingUsers = typingUsers,
                accentColor = VdaaAccent
            )

            // 1-Tap Share Live Room Strip (auto-hides while typing or browsing emojis/GIFs so chat messages stay visible)
            if (canSendMessage && activeRoomForSharing != null && !isKeyboardOpen && !showEmojiPicker && !showGifPicker) {
                val shareTheme = RoomThemeCatalog.resolve(activeRoomForSharing.backgroundThemeId)
                Surface(
                    color = VdaaSurfaceElevated.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, shareTheme.accentColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("chat_share_active_room_bar"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoomThemeThumbnail(
                            themeId = activeRoomForSharing.backgroundThemeId,
                            cornerRadius = 8.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live in ${activeRoomForSharing.title}",
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Send a Join Room card",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = { onShareActiveRoom(activeRoomForSharing) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaTeal,
                                contentColor = VdaaMidnightDeep
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("chat_share_room_now_btn")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // WhatsApp-style Reply Preview Banner above composer
            replyingToMessage?.let { reply ->
                val replyAuthor = if (reply.senderId == currentUserId) "You" else reply.senderName.ifBlank { otherName }
                val replySnippet = when {
                    reply.messageType == "image" -> "📷 Photo"
                    reply.messageType == "gif" -> "🎞️ GIF"
                    reply.isVoiceMessage -> "🎤 Voice note"
                    else -> reply.content.lineSequence()
                        .firstOrNull { !it.startsWith("↩ ") }
                        .orEmpty()
                        .trim()
                        .ifBlank { reply.content }
                }
                Surface(
                    color = VdaaSurfaceElevated,
                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("inbox_reply_preview_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(VdaaTeal)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Replying to $replyAuthor",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTeal,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = replySnippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { replyingToMessage = null },
                            modifier = Modifier.testTag("inbox_reply_cancel_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel reply", tint = VdaaTextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Message Composer with Android Keyboard GIF/Sticker Support, Emoji Toggle, GIF Drawer, Photo Picker, Long-Press Voice Mic & Send
            if (canSendMessage) {
                val hasTextDraft = draftState.text.toString().isNotBlank()
                val cancelDragThresholdPx = with(density) { -88.dp.toPx() }
                Surface(color = VdaaMidnightDeep, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isRecordingVoice) {
                            Surface(
                                color = if (isSlidingToCancelVoice) VdaaError.copy(alpha = 0.18f) else VdaaSurface,
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(
                                    width = 1.5.dp,
                                    color = if (isSlidingToCancelVoice) VdaaError else VdaaError.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("inbox_voice_recording_bar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(VdaaError)
                                    )
                                    Text(
                                        text = InboxVoiceNoteHelper.formatDurationMs(recordingElapsedMs),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VdaaError,
                                        fontWeight = FontWeight.Bold
                                    )
                                    // Live compact audio waveform indicator
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.height(22.dp)
                                    ) {
                                        val weights = listOf(0.45f, 0.85f, 0.6f, 1f, 0.7f, 0.5f, 0.9f)
                                        weights.forEach { w ->
                                            val hDp = (5f + 16f * (recordingAmplitude * w).coerceIn(0.08f, 1f)).dp
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(hDp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(if (isSlidingToCancelVoice) VdaaError else VdaaTeal)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = if (isSlidingToCancelVoice) "Release to cancel" else "← Slide to cancel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSlidingToCancelVoice) VdaaError else VdaaTextSecondary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = VdaaSurface,
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(
                                    width = if (isComposerFocused) 1.5.dp else 1.dp,
                                    color = if (isComposerFocused) VdaaAccent else VdaaOutline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (!showEmojiPicker) {
                                                keyboardController?.hide()
                                                showGifPicker = false
                                            }
                                            showEmojiPicker = !showEmojiPicker
                                        },
                                        modifier = Modifier.testTag("private_chat_emoji_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEmotions,
                                            contentDescription = "Open emoji picker",
                                            tint = if (showEmojiPicker) VdaaGold else VdaaTextSecondary
                                        )
                                    }

                                    BasicTextField(
                                        state = draftState,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = VdaaTextPrimary),
                                        cursorBrush = SolidColor(VdaaAccent),
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        inputTransformation = InputTransformation.maxLength(500),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                        onKeyboardAction = { submitDraft() },
                                        interactionSource = composerInteractionSource,
                                        decorator = { innerTextField ->
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                if (draftState.text.isEmpty()) {
                                                    Text(
                                                        text = if (isBlockedByPeer) "Send your last message..." else "Message $otherName...",
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = VdaaTextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .contentReceiver(receiveContentListener)
                                            .testTag("private_message_input")
                                    )

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                if (isGifApproved) {
                                                    if (!showGifPicker) {
                                                        keyboardController?.hide()
                                                        showEmojiPicker = false
                                                    }
                                                    showGifPicker = !showGifPicker
                                                } else {
                                                    keyboardController?.hide()
                                                    showEmojiPicker = false
                                                    showGifPicker = false
                                                    showGifApprovalDialog = true
                                                }
                                            },
                                            modifier = Modifier.testTag("private_chat_gif_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.GifBox,
                                                contentDescription = if (isGifApproved) "Send GIF" else "Request GIF approval",
                                                tint = when {
                                                    showGifPicker -> VdaaGold
                                                    isGifApproved -> VdaaTeal
                                                    isGifIncoming || isGifWaiting -> VdaaGold
                                                    else -> VdaaTextMuted
                                                }
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                showGifPicker = false
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier.testTag("private_chat_image_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Image,
                                                contentDescription = "Send photo",
                                                tint = VdaaTeal
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        if (hasTextDraft && !isRecordingVoice) {
                            IconButton(
                                onClick = { submitDraft() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(VdaaAccent, RoundedCornerShape(50))
                                    .testTag("private_message_send_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color.White)
                            }
                        } else {
                            // Long-Press Mic Button: hold to record voice message, release to send, slide left to cancel
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(if (isRecordingVoice) 56.dp else 48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isRecordingVoice && isSlidingToCancelVoice -> VdaaError
                                            isRecordingVoice -> VdaaTeal
                                            else -> VdaaAccent
                                        }
                                    )
                                    .pointerInput(hasMicPermission, canSendMessage) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            if (!canSendMessage) return@awaitEachGesture
                                            val grantedNow = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            hasMicPermission = grantedNow
                                            if (!grantedNow) {
                                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                return@awaitEachGesture
                                            }

                                            // Distinguish quick tap vs long-press hold (>= 160ms)
                                            var releasedBeforeLongPress = false
                                            val downTime = System.currentTimeMillis()
                                            while (System.currentTimeMillis() - downTime < 160L) {
                                                val event = withTimeoutOrNull(40L) { awaitPointerEvent() }
                                                val change = event?.changes?.firstOrNull { it.id == down.id }
                                                if (change != null && !change.pressed) {
                                                    releasedBeforeLongPress = true
                                                    break
                                                }
                                            }
                                            if (releasedBeforeLongPress) {
                                                uiScope.launch {
                                                    snackbarHostState.showSnackbar("Hold mic button to record a voice message")
                                                }
                                                return@awaitEachGesture
                                            }

                                            keyboardController?.hide()
                                            showEmojiPicker = false
                                            showGifPicker = false
                                            isSlidingToCancelVoice = false
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                                            val started = voiceNoteManager.startRecording(
                                                onAutoMaxReached = { autoNote ->
                                                    isSlidingToCancelVoice = false
                                                    latestOnSendVoiceMessage(
                                                        autoNote.audioBase64,
                                                        autoNote.durationMs,
                                                        autoNote.mimeType
                                                    )
                                                }
                                            )
                                            if (!started) {
                                                uiScope.launch {
                                                    snackbarHostState.showSnackbar("Could not access microphone right now.")
                                                }
                                                return@awaitEachGesture
                                            }

                                            var totalDragX = 0f
                                            var cancelledByGesture = false
                                            try {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                    if (change == null || !change.pressed) {
                                                        break
                                                    }
                                                    val dx = change.positionChange().x
                                                    if (dx != 0f) {
                                                        totalDragX += dx
                                                        val nowCancel = totalDragX <= cancelDragThresholdPx
                                                        if (nowCancel != isSlidingToCancelVoice) {
                                                            isSlidingToCancelVoice = nowCancel
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                }
                                            } catch (_: Throwable) {
                                                cancelledByGesture = true
                                            }

                                            val shouldCancel = cancelledByGesture || isSlidingToCancelVoice
                                            isSlidingToCancelVoice = false
                                            if (shouldCancel) {
                                                voiceNoteManager.cancelRecording()
                                            } else if (voiceNoteManager.isRecording.value) {
                                                val recorded = voiceNoteManager.stopRecordingAndEncode()
                                                if (recorded != null) {
                                                    latestOnSendVoiceMessage(
                                                        recorded.audioBase64,
                                                        recorded.durationMs,
                                                        recorded.mimeType
                                                    )
                                                } else {
                                                    uiScope.launch {
                                                        snackbarHostState.showSnackbar("Hold mic longer to record a voice message")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .testTag("inbox_voice_record_btn")
                            ) {
                                Icon(
                                    imageVector = if (isRecordingVoice && isSlidingToCancelVoice) Icons.Rounded.Close else Icons.Rounded.Mic,
                                    contentDescription = "Hold to record voice message",
                                    tint = if (isRecordingVoice && !isSlidingToCancelVoice) VdaaMidnightDeep else Color.White,
                                    modifier = Modifier.size(if (isRecordingVoice) 26.dp else 22.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Full Categorized Emoji Picker inside Private Chat
            AnimatedVisibility(visible = showEmojiPicker && canSendMessage) {
                RoomEmojiPicker(
                    onEmojiSelected = { emoji ->
                        draftState.edit {
                            if (length + emoji.length <= 500) {
                                append(emoji)
                            }
                        }
                    },
                    onQuickSendEmoji = { emoji ->
                        sendMessageText(emoji, clearDraft = false)
                    },
                    onClose = { showEmojiPicker = false }
                )
            }

            // Animated GIF Picker Drawer inside Private Chat (strictly gated on Mutual GIF Approval)
            AnimatedVisibility(visible = showGifPicker && canSendMessage && isGifApproved) {
                InboxGifPicker(
                    onSelectGifUrl = { url, title ->
                        showGifPicker = false
                        onSendGifUrl(url, title)
                    },
                    onPickDeviceGif = {
                        gifPickerLauncher.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.SingleMimeType("image/gif")
                            )
                        )
                    },
                    onClose = { showGifPicker = false }
                )
            }
            } // end if (!(showActiveTvWindow && isTvExpandedFullscreen))
        }
    }

    // WhatsApp-style Full-Screen Image Send Preview with HD Quality Toggle & Pinned Bottom Controls
    pendingImageUri?.let { previewUri ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { pendingImageUri = null },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                color = VdaaMidnightDeep,
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top bar: Close + HD Toggle Pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { pendingImageUri = null },
                            modifier = Modifier.testTag("image_preview_close_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = VdaaTextPrimary)
                        }
                        Surface(
                            color = if (sendImageAsHd) VdaaTeal.copy(alpha = 0.22f) else VdaaSurfaceElevated,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, if (sendImageAsHd) VdaaTeal else VdaaOutline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { sendImageAsHd = !sendImageAsHd }
                                .testTag("image_preview_hd_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Hd,
                                    contentDescription = "HD quality toggle",
                                    tint = if (sendImageAsHd) VdaaTeal else VdaaTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (sendImageAsHd) "HD · Sharp" else "Standard",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (sendImageAsHd) VdaaTeal else VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Center image constrained to remaining viewport so bottom send controls are ALWAYS visible
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        coil.compose.AsyncImage(
                            model = previewUri,
                            contentDescription = "Selected photo preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }

                    // Bottom bar: Optional caption + Send button pinned safely above system nav bar & keyboard
                    Surface(
                        color = VdaaSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (sendImageAsHd) {
                                    "HD sends up to 1440px resolution at maximum allowed quality."
                                } else {
                                    "Standard sends faster with lighter data usage."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sendImageAsHd) VdaaTeal else VdaaTextMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = pendingImageCaption,
                                    onValueChange = { if (it.length <= 200) pendingImageCaption = it },
                                    placeholder = { Text("Add a caption...", color = VdaaTextMuted) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(24.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = VdaaTextPrimary,
                                        unfocusedTextColor = VdaaTextPrimary,
                                        focusedBorderColor = VdaaTeal,
                                        unfocusedBorderColor = VdaaOutline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("image_preview_caption_input")
                                )
                                Button(
                                    onClick = {
                                        val uriToSend = previewUri
                                        val hdFlag = sendImageAsHd
                                        val cap = pendingImageCaption.trim()
                                        pendingImageUri = null
                                        pendingImageCaption = ""
                                        onSendImage(uriToSend, hdFlag, cap)
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaTeal,
                                        contentColor = VdaaMidnightDeep
                                    ),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(52.dp)
                                        .testTag("image_preview_send_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send photo"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Mutual GIF Approval Request / Status Dialog
    if (showGifApprovalDialog) {
        AlertDialog(
            onDismissRequest = { showGifApprovalDialog = false },
            containerColor = VdaaSurface,
            title = {
                Text(
                    text = when {
                        isGifIncoming -> "Approve GIFs with $otherName?"
                        isGifWaiting -> "Waiting for $otherName"
                        else -> "Request GIFs with $otherName?"
                    },
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = when {
                        isGifIncoming -> "${conversation.gifRequesterName.ifBlank { otherName }} wants to enable GIFs. Once approved, BOTH of you can send GIFs in this chat."
                        isGifWaiting -> "Your GIF approval request has been sent to $otherName. Once they approve, both of you can send GIFs."
                        else -> "GIFs require mutual approval. Send a request to $otherName — once they approve, both of you can send GIFs."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
            },
            confirmButton = {
                when {
                    isGifIncoming -> {
                        Button(
                            onClick = {
                                showGifApprovalDialog = false
                                onRespondGifApproval(true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep),
                            modifier = Modifier.testTag("dialog_gif_approve_btn")
                        ) {
                            Text("Approve GIFs", fontWeight = FontWeight.Bold)
                        }
                    }
                    isGifWaiting -> {
                        TextButton(onClick = { showGifApprovalDialog = false }) {
                            Text("OK", color = VdaaTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = {
                                showGifApprovalDialog = false
                                onRequestGifApproval()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = Color.White),
                            modifier = Modifier.testTag("dialog_gif_request_btn")
                        ) {
                            Text("Request GIFs", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            dismissButton = {
                when {
                    isGifIncoming -> {
                        TextButton(
                            onClick = {
                                showGifApprovalDialog = false
                                onRespondGifApproval(false)
                            }
                        ) {
                            Text("Decline", color = VdaaError)
                        }
                    }
                    isGifWaiting -> {
                        TextButton(
                            onClick = {
                                showGifApprovalDialog = false
                                onDisableGifApproval()
                            }
                        ) {
                            Text("Cancel Request", color = VdaaError)
                        }
                    }
                    else -> {
                        TextButton(onClick = { showGifApprovalDialog = false }) {
                            Text("Cancel", color = VdaaTextSecondary)
                        }
                    }
                }
            }
        )
    }

    // Message Actions (5-minute WhatsApp-style Edit & Delete for Everyone)
    messageOptionsTarget?.let { target ->
        val nowMs = System.currentTimeMillis()
        val canEdit = target.canEditBy(currentUserId, nowMs)
        val canDelete = target.canDeleteForEveryoneBy(currentUserId, nowMs)
        AlertDialog(
            onDismissRequest = { messageOptionsTarget = null },
            containerColor = VdaaSurface,
            title = {
                Text(
                    text = "Message Options",
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canEdit) {
                        OutlinedButton(
                            onClick = {
                                editDraftText = target.content
                                editingMessageTarget = target
                                messageOptionsTarget = null
                            },
                            border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("msg_option_edit_btn")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = VdaaTeal, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Edit Message (within 5 min)", color = VdaaTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (canDelete) {
                        OutlinedButton(
                            onClick = {
                                deleteConfirmTarget = target
                                messageOptionsTarget = null
                            },
                            border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("msg_option_delete_everyone_btn")
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = VdaaError, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Delete for Everyone", color = VdaaError, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (!canEdit && !canDelete) {
                        Text(
                            text = "Edit & Delete for Everyone are only available within 5 minutes of sending a message.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VdaaTextSecondary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { messageOptionsTarget = null }) {
                    Text("Close", color = VdaaTextSecondary)
                }
            }
        )
    }

    // Edit Message Dialog (within 5 min)
    editingMessageTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { editingMessageTarget = null },
            containerColor = VdaaSurface,
            title = {
                Text("Edit Message", color = VdaaTextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = editDraftText,
                    onValueChange = { editDraftText = it.take(500) },
                    label = { Text("Updated message") },
                    singleLine = false,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VdaaTeal,
                        unfocusedBorderColor = VdaaOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_private_message_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = editDraftText.trim()
                        if (cleaned.isNotEmpty()) {
                            onEditMessage(target, cleaned, target.id == messages.lastOrNull()?.id)
                        }
                        editingMessageTarget = null
                    },
                    enabled = editDraftText.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep),
                    modifier = Modifier.testTag("edit_private_message_save_btn")
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessageTarget = null }) {
                    Text("Cancel", color = VdaaTextSecondary)
                }
            }
        )
    }

    // Confirm Delete for Everyone Dialog
    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            containerColor = VdaaSurface,
            title = {
                Text("Delete for Everyone?", color = VdaaTextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "This will remove the message for both you and $otherName and show \"This message was deleted\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessageForEveryone(target, target.id == messages.lastOrNull()?.id)
                        deleteConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaError, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_for_everyone_btn")
                ) {
                    Text("Delete for Everyone", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text("Cancel", color = VdaaTextSecondary)
                }
            }
        )
    }

    // Full-screen photo preview dialog when tapping an image message (screenshot-protected)
    fullscreenImageBase64?.let { encoded ->
        val previewBitmap = remember(encoded) {
            try {
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
        Dialog(
            onDismissRequest = { fullscreenImageBase64 = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val dialogView = LocalView.current
            DisposableEffect(dialogView) {
                val win = (dialogView.parent as? DialogWindowProvider)?.window
                try {
                    win?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } catch (_: Throwable) {
                }
                onDispose {
                    try {
                        win?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } catch (_: Throwable) {
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF333333).copy(alpha = 0.96f))
                    .clickable { fullscreenImageBase64 = null }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Full photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                IconButton(
                    onClick = { fullscreenImageBase64 = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 24.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2B2B2B).copy(alpha = 0.78f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close photo", tint = Color.White)
                }
            }
        }
    }

    // Full-screen animated GIF preview dialog when tapping a GIF message (screenshot-protected)
    fullscreenGifMedia?.let { (url, base64) ->
        Dialog(
            onDismissRequest = { fullscreenGifMedia = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val dialogView = LocalView.current
            DisposableEffect(dialogView) {
                val win = (dialogView.parent as? DialogWindowProvider)?.window
                try {
                    win?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } catch (_: Throwable) {
                }
                onDispose {
                    try {
                        win?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } catch (_: Throwable) {
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF333333).copy(alpha = 0.96f))
                    .clickable { fullscreenGifMedia = null }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedGifMedia(
                    gifUrl = url,
                    gifDataBase64 = base64,
                    contentDescription = "Full animated GIF preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { fullscreenGifMedia = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 24.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2B2B2B).copy(alpha = 0.78f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close GIF", tint = Color.White)
                }
            }
        }
    }
}

@Composable
internal fun RoomInviteMessageCard(
    message: PrivateMessage,
    mine: Boolean,
    senderLabel: String,
    timestampText: String,
    onJoinRoom: () -> Unit
) {
    val theme = RoomThemeCatalog.resolve(message.roomThemeId)
    Surface(
        color = VdaaSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (mine) theme.accentColor.copy(alpha = 0.65f) else VdaaTeal.copy(alpha = 0.55f)
        ),
        shadowElevation = 4.dp,
        modifier = Modifier
            .widthIn(min = 240.dp, max = 290.dp)
            .testTag("room_invite_card_${message.id}")
    ) {
        Column {
            // Room Theme Thumbnail Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
            ) {
                RoomThemeThumbnail(
                    themeId = message.roomThemeId,
                    cornerRadius = 0.dp,
                    scrimAlpha = 0.48f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xFF333333).copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VdaaLiveBadge("VOICE ROOM", VdaaTeal)
                    if (message.roomCategory.isNotBlank()) {
                        Surface(
                            color = VdaaMidnightDeep.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, theme.accentColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = message.roomCategory,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.accentColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = message.roomTitle.ifBlank { "Live Voice Room" },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (message.roomCode.isNotBlank()) append("Code ${message.roomCode} · ")
                            append("${message.roomMemberCount.coerceAtLeast(1)}/50 listeners")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (message.content.isNotBlank()) {
                    LinkifiedMessageText(
                        text = message.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        linkColor = VdaaTeal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Button(
                    onClick = onJoinRoom,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("join_shared_room_${message.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(listOf(VdaaAccent, theme.accentColor)),
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Join Room",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$senderLabel · $timestampText",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextMuted
                    )
                    if (mine) {
                        MessageReadReceiptTick(
                            messageId = message.id,
                            isDelivered = message.createdAt != null,
                            isRead = message.read,
                            unseenTint = VdaaTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxVoiceNoteBubble(
    message: PrivateMessage,
    mine: Boolean,
    senderLabel: String,
    timestampText: String,
    playbackState: VoiceNotePlaybackState,
    onTogglePlay: () -> Unit
) {
    val isThisMessage = playbackState.activeMessageId == message.id
    val isPlayingThis = isThisMessage && playbackState.isPlaying
    val progress = if (isThisMessage) playbackState.progress else 0f
    val totalMs = if (isThisMessage && playbackState.durationMs > 0L) {
        playbackState.durationMs
    } else {
        message.audioDurationMs.coerceAtLeast(1000L)
    }
    val displayTime = if (isThisMessage && playbackState.positionMs > 0L) {
        "${InboxVoiceNoteHelper.formatDurationMs(playbackState.positionMs)} / ${InboxVoiceNoteHelper.formatDurationMs(totalMs)}"
    } else {
        InboxVoiceNoteHelper.formatDurationMs(totalMs)
    }

    val barHeights = remember(message.id) {
        val seed = message.id.hashCode()
        List(20) { idx ->
            val v = ((seed * (idx + 7) + idx * 31) and 0x7FFFFFFF) % 100
            (8 + (v % 16)).dp
        }
    }

    Surface(
        color = if (mine) SentBubbleVeryLightPink else VdaaSurfaceElevated,
        border = if (mine) BorderStroke(1.dp, SentBubbleVeryLightPinkBorder) else BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(
            topStart = 16.dp,
            topEnd = 16.dp,
            bottomStart = if (mine) 16.dp else 4.dp,
            bottomEnd = if (mine) 4.dp else 16.dp
        ),
        modifier = Modifier
            .widthIn(min = 216.dp, max = 274.dp)
            .testTag("private_voice_bubble_${message.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (mine) VdaaAccent else VdaaTeal)
                        .testTag("private_voice_play_btn_${message.id}")
                ) {
                    Icon(
                        imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlayingThis) "Pause voice message" else "Play voice message",
                        tint = if (mine) Color.White else VdaaMidnightDeep,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        barHeights.forEachIndexed { idx, h ->
                            val frac = (idx + 1).toFloat() / barHeights.size.toFloat()
                            val active = frac <= progress
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(h)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        when {
                                            active && mine -> VdaaAccent
                                            active -> VdaaTeal
                                            mine -> SentBubbleMetaInk.copy(alpha = 0.35f)
                                            else -> VdaaTextMuted.copy(alpha = 0.45f)
                                        }
                                    )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = if (mine) VdaaAccent else VdaaTeal,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = displayTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mine) SentBubbleDarkInk else VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (mine) timestampText else "$senderLabel · $timestampText",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mine) SentBubbleMetaInk else VdaaTextSecondary
                            )
                            if (mine) {
                                MessageReadReceiptTick(
                                    messageId = message.id,
                                    isDelivered = message.createdAt != null,
                                    isRead = message.read,
                                    unseenTint = SentBubbleMetaInk
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


