package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PartnerBond
import com.example.data.model.UserProfile
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** A friend's full profile, opened from their name in a chat or in the friends list. */
@Composable
fun InboxFriendProfileScreen(
    targetUserId: String,
    displayName: String,
    profile: UserProfile?,
    isBlockedByMe: Boolean,
    isBlockedByPeer: Boolean,
    isTvIconEnabled: Boolean,
    startWithReportExpanded: Boolean = false,
    onToggleTvIconEnabled: (Boolean) -> Unit,
    onOpenSharedTvNow: () -> Unit,
    onStartCall: () -> Unit,
    onBlockUser: () -> Unit,
    onUnblockUser: () -> Unit,
    onSubmitReport: (reason: String) -> Unit,
    onBack: () -> Unit,
    activeBondWithPeer: PartnerBond? = null,
    onSendBondRequest: (() -> Unit)? = null,
    onOpenCoupleSanctuary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var reporting by remember(targetUserId, startWithReportExpanded) { mutableStateOf(startWithReportExpanded) }
    var askBlock by remember { mutableStateOf(false) }
    val name = displayName.ifBlank { profile?.publicPersonaName ?: "Voktalk friend" }
    val isOnline = profile?.isCurrentlyOnline() == true
    val canReach = !isBlockedByMe && !isBlockedByPeer

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("inbox_friend_profile_fullscreen"),
        containerColor = VdaaMidnight,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            VdaaTopBar(
                title = "Profile",
                onBack = onBack,
                backDescription = "Back to chat",
                backTestTag = "inbox_friend_profile_back_btn",
                modifier = Modifier.windowInsetsTopAndSides()
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FriendIntro(name = name, profile = profile, isOnline = isOnline)
                if (profile != null) VdaaStatRow(profile.publicStats(), container = VdaaSurface)
                if (canReach) {
                    VdaaPrimaryButton(
                        text = "Call",
                        onClick = {
                            onBack()
                            onStartCall()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "friend_profile_voice_call_btn"
                    )
                }

                SettingsGroup(title = "Watch together") {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Tv,
                        title = "Show TV in chat",
                        subtitle = "Watch YouTube and other sites together. You both have to accept.",
                        checked = isTvIconEnabled,
                        onCheckedChange = onToggleTvIconEnabled,
                        testTag = "friend_profile_tv_toggle"
                    )
                    if (isTvIconEnabled && canReach) {
                        SettingsRow(
                            icon = Icons.Rounded.PlayCircle,
                            title = "Start watching now",
                            testTag = "friend_profile_launch_tv_btn",
                            onClick = {
                                onBack()
                                onOpenSharedTvNow()
                            }
                        )
                    }
                }

                SettingsGroup(title = "Safety") {
                    if (isBlockedByMe) {
                        SettingsRow(
                            icon = Icons.Rounded.Block,
                            title = "Unblock $name",
                            subtitle = "They can't call or message you now.",
                            testTag = "friend_profile_unblock_btn",
                            onClick = {
                                onUnblockUser()
                                onBack()
                            }
                        )
                    } else {
                        SettingsRow(
                            icon = Icons.Rounded.Block,
                            title = "Block $name",
                            iconTint = VdaaError,
                            titleColor = VdaaError,
                            testTag = "profile_dialog_block_btn",
                            onClick = { askBlock = true }
                        )
                    }
                    SettingsRow(
                        icon = Icons.Rounded.Flag,
                        title = if (reporting) "Close report" else "Report $name",
                        iconTint = VdaaError,
                        titleColor = VdaaError,
                        testTag = "user_profile_report_btn",
                        onClick = { reporting = !reporting }
                    )
                    if (reporting) {
                        VdaaReportForm(
                            reasons = PersonReportReasons,
                            onSubmit = {
                                onSubmitReport(it)
                                onBack()
                            },
                            modifier = Modifier.padding(16.dp),
                            detailsTestTag = "user_profile_report_reason_input",
                            submitTestTag = "user_profile_report_submit_btn"
                        )
                    }
                }
                if (isBlockedByPeer) {
                    VdaaNotice(
                        text = "You can't call or message $name right now.",
                        icon = Icons.Rounded.Block,
                        tint = VdaaError,
                        container = VdaaErrorContainer
                    )
                }
            }
        }
    }

    if (askBlock) {
        BlockPersonDialog(
            name = name,
            onConfirm = {
                askBlock = false
                onBlockUser()
                onBack()
            },
            onDismiss = { askBlock = false }
        )
    }
}

@Composable
private fun FriendIntro(name: String, profile: UserProfile?, isOnline: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.padding(bottom = 6.dp)) {
            AvatarBubble(
                name = name,
                colorSeed = (profile?.avatarColorIndex ?: 0L).toInt(),
                size = 96.dp,
                isPremium = profile?.premiumMember == true
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) VdaaGreen else VdaaTextMuted)
                    .border(4.dp, VdaaMidnight, CircleShape)
            )
        }
        Text(
            text = name,
            style = MaterialTheme.typography.headlineLarge,
            color = VdaaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = listOfNotNull(
                profile?.username?.takeIf { it.isNotBlank() }?.let { "@$it" },
                profile?.presenceSubtitle() ?: "Offline"
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = VdaaTextSecondary,
            maxLines = 1
        )
        profile?.bio?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = VdaaTextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
