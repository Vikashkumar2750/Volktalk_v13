package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.example.data.repository.ProfileWalletRepository
import com.example.data.repository.SocialMatchRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles WhatsApp-style inline replies typed directly in the Android notification shade.
 */
class DirectReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != VdaaSystemNotificationManager.ACTION_DIRECT_REPLY) return
        val remoteInput = RemoteInput.getResultsFromIntent(intent) ?: return
        val replyText = remoteInput.getCharSequence(VdaaSystemNotificationManager.KEY_DIRECT_REPLY)
            ?.toString()
            ?.trim()
            .orEmpty()
        if (replyText.isBlank()) return

        val conversationId = intent.getStringExtra(VdaaSystemNotificationManager.EXTRA_REPLY_CONVERSATION_ID)
            .orEmpty()
        val peerId = intent.getStringExtra(VdaaSystemNotificationManager.EXTRA_REPLY_PEER_ID)
            .orEmpty()
        val peerName = intent.getStringExtra(VdaaSystemNotificationManager.EXTRA_REPLY_PEER_NAME)
            .orEmpty()
        val rawParticipants = intent.getStringArrayListExtra(VdaaSystemNotificationManager.EXTRA_REPLY_PARTICIPANT_IDS)
            ?.filter { it.isNotBlank() }
            .orEmpty()
        if (conversationId.isBlank()) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val auth = Firebase.auth
                val uid = auth.currentUser?.uid
                if (uid.isNullOrBlank()) return@launch
                val dbId = appCtx.getString(R.string.firestore_database_id)
                val db = Firebase.firestore(dbId)
                val profileRepo = ProfileWalletRepository(db, auth)
                val socialRepo = SocialMatchRepository(db, auth)

                val profile = profileRepo.resolveOrFallbackProfile(null)
                    ?: UserProfile(
                        id = uid,
                        userId = uid,
                        username = auth.currentUser?.displayName?.take(30) ?: "User",
                        displayName = auth.currentUser?.displayName?.take(40) ?: "User"
                    )
                val participantIds = if (rawParticipants.size == 2) {
                    rawParticipants
                } else if (peerId.isNotBlank()) {
                    listOf(uid, peerId).sorted()
                } else {
                    conversationId.split("_").filter { it.isNotBlank() }
                }

                val conversation = Conversation(
                    id = conversationId,
                    participantIds = participantIds
                )
                val result = socialRepo.sendPrivateMessage(conversation, profile, replyText)
                if (result.isSuccess) {
                    VdaaSystemNotificationManager.appendSelfReplyToNotification(
                        context = appCtx,
                        conversationId = conversationId,
                        peerId = peerId,
                        peerName = peerName,
                        replyText = replyText,
                        participantIds = participantIds
                    )
                }
            } catch (e: Exception) {
                Log.w("DirectReplyReceiver", "Failed to send direct reply: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
