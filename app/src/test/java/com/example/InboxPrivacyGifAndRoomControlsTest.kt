package com.example

import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.model.Conversation
import com.example.data.model.PrivateMessage
import com.example.data.model.RoomMessage
import com.example.data.security.DeviceIntegrityGuard
import com.example.ui.viewmodel.VoiceRoomViewModel
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InboxPrivacyGifAndRoomControlsTest {

    @Test
    fun conversationMutualGifApproval_gatesSendingUntilPeerAccepts() {
        val offConv = Conversation(
            id = "c1",
            participantIds = listOf("alice", "bob"),
            gifApprovalStatus = "off"
        )
        assertFalse(offConv.isGifApprovedForBoth())
        assertFalse(offConv.isGifPending())
        assertFalse(offConv.isGifIncomingRequestFor("bob"))

        val pendingConv = offConv.copy(
            gifApprovalStatus = "pending",
            gifRequesterId = "alice",
            gifRequesterName = "Alice",
            gifApprovedById = ""
        )
        assertFalse(pendingConv.isGifApprovedForBoth())
        assertTrue(pendingConv.isGifPending())
        assertTrue(pendingConv.isGifWaitingForPeerFrom("alice"))
        assertFalse(pendingConv.isGifIncomingRequestFor("alice"))
        assertTrue(pendingConv.isGifIncomingRequestFor("bob"))

        // Same-UID self-approval must never satisfy mutual approval
        val selfApprovedSpoof = pendingConv.copy(
            gifApprovalStatus = "accepted",
            gifApprovedById = "alice"
        )
        assertFalse(selfApprovedSpoof.isGifApprovedForBoth())

        val acceptedConv = pendingConv.copy(
            gifApprovalStatus = "accepted",
            gifApprovedById = "bob"
        )
        assertTrue(acceptedConv.isGifApprovedForBoth())
        assertFalse(acceptedConv.isGifPending())
    }

    @Test
    fun privateMessageEditAndDeleteForEveryone_enforceFiveMinuteWindowAndOwnership() {
        val nowMs = 1_700_000_000_000L
        val recentTs = Timestamp(Date(nowMs - 60_000L))
        val exactCutoffTs = Timestamp(Date(nowMs - PrivateMessage.EDIT_DELETE_WINDOW_MS))
        val expiredTs = Timestamp(Date(nowMs - PrivateMessage.EDIT_DELETE_WINDOW_MS - 1_000L))

        val recentText = PrivateMessage(
            id = "m1",
            senderId = "alice",
            messageType = "text",
            content = "Hello",
            createdAt = recentTs
        )
        assertTrue(recentText.canEditBy("alice", nowMs))
        assertTrue(recentText.canDeleteForEveryoneBy("alice", nowMs))
        assertFalse(recentText.canEditBy("bob", nowMs))
        assertFalse(recentText.canDeleteForEveryoneBy("bob", nowMs))

        val boundaryText = recentText.copy(createdAt = exactCutoffTs)
        assertTrue(boundaryText.canEditBy("alice", nowMs))
        assertTrue(boundaryText.canDeleteForEveryoneBy("alice", nowMs))

        val expiredText = recentText.copy(createdAt = expiredTs)
        assertFalse(expiredText.canEditBy("alice", nowMs))
        assertFalse(expiredText.canDeleteForEveryoneBy("alice", nowMs))

        val deletedMsg = recentText.copy(deletedForEveryone = true, content = "This message was deleted")
        assertFalse(deletedMsg.canEditBy("alice", nowMs))
        assertFalse(deletedMsg.canDeleteForEveryoneBy("alice", nowMs))

        val recentGif = recentText.copy(messageType = "gif", gifUrl = "https://example.com/a.gif")
        assertFalse(recentGif.canEditBy("alice", nowMs))
        assertTrue(recentGif.canDeleteForEveryoneBy("alice", nowMs))

        val screenshotAlert = recentText.copy(messageType = "screenshot_alert")
        assertFalse(screenshotAlert.canEditBy("alice", nowMs))
        assertFalse(screenshotAlert.canDeleteForEveryoneBy("alice", nowMs))
    }

    @Test
    fun filterSessionMessages_respectsLocalClearChatWhileKeepingNewMessages() {
        val entryMs = 1_000_000L
        val m1 = RoomMessage(
            id = "msg_1",
            senderId = "bob",
            content = "Before clear",
            createdAt = Timestamp(Date(entryMs + 5_000L))
        )
        val mNoTs = RoomMessage(
            id = "msg_no_ts",
            senderId = "bob",
            content = "Server pending",
            createdAt = null
        )
        val clearMs = entryMs + 10_000L
        val m2 = RoomMessage(
            id = "msg_2",
            senderId = "charlie",
            content = "After clear",
            createdAt = Timestamp(Date(clearMs + 2_000L))
        )

        val result = VoiceRoomViewModel.filterSessionMessages(
            allMessages = listOf(m1, mNoTs, m2),
            preExistingMessageIds = emptySet(),
            sessionActive = true,
            sessionEntryEpochMs = entryMs,
            nowMs = clearMs + 5_000L,
            localClearEpochMs = clearMs,
            locallyClearedIds = setOf("msg_no_ts")
        )
        assertEquals(listOf("msg_2"), result.map { it.id })
    }

    @Test
    fun jitsiBridge_effectiveSpeakerVolume_keepsUnmutedSpeakersAudibleWhenOneMuted() {
        val bridge = JitsiConferenceBridge(RuntimeEnvironment.getApplication())
        assertNull(bridge.getEffectiveSpeakerVolumeFactor(listOf("bob", "charlie"), myUserId = "alice"))

        bridge.setParticipantVolume("bob", "Bob", 0f)
        // Charlie is unmuted (defaults to 1f), so master output must remain 1f while Bob is muted
        val factorWithCharleActive = bridge.getEffectiveSpeakerVolumeFactor(
            activeSpeakerIds = listOf("bob", "charlie"),
            myUserId = "alice"
        )
        assertEquals(1f, factorWithCharleActive ?: -1f, 0.001f)

        // When ONLY muted Bob is actively speaking, factor drops to 0f
        val factorOnlyBob = bridge.getEffectiveSpeakerVolumeFactor(
            activeSpeakerIds = listOf("bob"),
            myUserId = "alice"
        )
        assertEquals(0f, factorOnlyBob ?: -1f, 0.001f)
    }

    @Test
    fun deviceIntegrityGuard_exemptsCleanAppAndFlagsClonerPaths() {
        val clean = DeviceIntegrityGuard.evaluateSignals(
            actualPackageName = "com.example.vdaatalk",
            expectedPackageName = "com.example.vdaatalk",
            androidUserId = 0,
            filesDirPath = "/data/user/0/com.example.vdaatalk/files",
            packageCodePath = "/data/app/~~abc/com.example.vdaatalk/base.apk",
            procMapsSample = "",
            deviceIdHash = "hash_123"
        )
        assertFalse(clean.isCloned)

        val dualApp = DeviceIntegrityGuard.evaluateSignals(
            actualPackageName = "com.example.vdaatalk",
            expectedPackageName = "com.example.vdaatalk",
            androidUserId = 999,
            filesDirPath = "/data/user/999/com.example.vdaatalk/files",
            packageCodePath = "/data/app/~~abc/com.example.vdaatalk/base.apk",
            procMapsSample = "",
            deviceIdHash = "hash_123"
        )
        assertTrue(dualApp.isCloned)
    }

    @Test
    fun deviceIntegrityGuard_detectsCuttlefishStreamingAndAvdEmulatorsButNotPhysicalPhones() {
        // AI Studio / Cuttlefish cloud streaming emulator
        assertTrue(
            DeviceIntegrityGuard.matchesEmulatorSignals(
                fingerprint = "google/aosp_cf_x86_64_phone/vsoc_x86_64:14/AP2A/123:userdebug/test-keys",
                model = "Cuttlefish x86_64 phone",
                manufacturer = "Google",
                brand = "google",
                device = "vsoc_x86_64",
                hardware = "cutf_cvm",
                product = "aosp_cf_x86_64_phone",
                board = "cutf"
            )
        )
        // Standard Android Studio AVD
        assertTrue(
            DeviceIntegrityGuard.matchesEmulatorSignals(
                fingerprint = "google/sdk_gphone64_arm64/emu64a:14/UE1A/123:userdebug/dev-keys",
                model = "sdk_gphone64_arm64",
                manufacturer = "Google",
                brand = "google",
                device = "emu64a",
                hardware = "ranchu",
                product = "sdk_gphone64_arm64",
                board = "goldfish_arm64"
            )
        )
        // Physical phone must NOT match emulator exemption
        assertFalse(
            DeviceIntegrityGuard.matchesEmulatorSignals(
                fingerprint = "OnePlus/CPH2449IN/OP5913L1:14/UKQ1.230924.001/S.18f12:user/release-keys",
                model = "CPH2449",
                manufacturer = "OnePlus",
                brand = "OnePlus",
                device = "OP5913L1",
                hardware = "qcom",
                product = "CPH2449IN",
                board = "kalama"
            )
        )
        // Robolectric returns false so JVM unit tests run normal path
        assertFalse(
            DeviceIntegrityGuard.matchesEmulatorSignals(
                fingerprint = "robolectric",
                model = "robolectric",
                manufacturer = "robolectric",
                brand = "robolectric",
                device = "robolectric",
                hardware = "robolectric",
                product = "robolectric"
            )
        )
    }
}
