package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** Reasons offered wherever someone can be reported. */
internal val PersonReportReasons = listOf(
    "Abusive language",
    "Harassment or threats",
    "Sexual or unsafe content",
    "Spam or scam",
    "Pretending to be someone"
)

/** Someone's profile over the current screen: who they are, then add, block or report. */
@Composable
fun UserProfileReportDialog(
    targetUserId: String,
    displayName: String,
    profile: UserProfile? = null,
    roleSubtitle: String? = null,
    isAlreadyFriend: Boolean = false,
    startWithReportExpanded: Boolean = false,
    onAddFriend: (() -> Unit)? = null,
    onSendBondRequest: (() -> Unit)? = null,
    onBlockUser: (() -> Unit)? = null,
    onSubmitReport: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    var reporting by remember(targetUserId) { mutableStateOf(startWithReportExpanded) }
    var askBlock by remember { mutableStateOf(false) }
    val name = displayName.ifBlank { profile?.publicPersonaName ?: "Voktalk user" }

    VdaaBottomSheet(onDismiss = onDismiss, testTag = "user_profile_dialog") {
        PersonHeader(
            name = name,
            subtitle = listOfNotNull(
                profile?.username?.takeIf { it.isNotBlank() }?.let { "@$it" },
                roleSubtitle?.takeIf { it.isNotBlank() }
            ).joinToString(" · "),
            avatarSeed = profile?.avatarColorIndex?.toInt() ?: targetUserId.hashCode(),
            isPremium = profile?.premiumMember == true
        )
        profile?.bio?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = VdaaTextPrimary)
        }
        if (profile != null) VdaaStatRow(profile.publicStats())

        when {
            isAlreadyFriend -> PersonStatus(Icons.Rounded.Check, "Friends", "profile_dialog_friends_badge")
            onAddFriend != null && profile?.allowFriendRequests == false ->
                PersonStatus(Icons.Rounded.Block, "Not taking friend requests", "profile_dialog_requests_off_badge")
            onAddFriend != null -> VdaaPrimaryButton(
                text = "Add friend",
                onClick = {
                    onAddFriend()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "profile_dialog_add_friend_btn"
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onBlockUser != null) {
                VdaaTonalButton(
                    text = "Block",
                    onClick = { askBlock = true },
                    icon = Icons.Rounded.Block,
                    danger = true,
                    modifier = Modifier.weight(1f),
                    testTag = "profile_dialog_block_btn"
                )
            }
            VdaaTonalButton(
                text = if (reporting) "Close report" else "Report",
                onClick = { reporting = !reporting },
                icon = Icons.Rounded.Flag,
                danger = !reporting,
                modifier = Modifier.weight(1f),
                testTag = "user_profile_report_btn"
            )
        }
        if (reporting) {
            VdaaReportForm(
                reasons = PersonReportReasons,
                onSubmit = {
                    onSubmitReport(it)
                    onDismiss()
                },
                detailsTestTag = "user_profile_report_reason_input",
                submitTestTag = "user_profile_report_submit_btn"
            )
        }
    }

    if (askBlock && onBlockUser != null) {
        BlockPersonDialog(
            name = name,
            onConfirm = {
                askBlock = false
                onBlockUser()
                onDismiss()
            },
            onDismiss = { askBlock = false }
        )
    }
}

/** Level, streak and XP, the numbers anyone can see on a profile. */
internal fun UserProfile.publicStats(): List<Pair<String, String>> = listOf(
    "$level" to "Level",
    "$dailyStreak" to if (dailyStreak == 1L) "Day streak" else "Days streak",
    "%,d".format(totalXp) to "XP"
)

/** Avatar, name and one line about the person. Used at the top of sheets. */
@Composable
internal fun PersonHeader(
    name: String,
    subtitle: String,
    avatarSeed: Int,
    isPremium: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AvatarBubble(name = name, colorSeed = avatarSeed, size = 56.dp, isPremium = isPremium)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Says where things stand with a person when there is nothing to tap. */
@Composable
internal fun PersonStatus(icon: ImageVector, text: String, testTag: String, modifier: Modifier = Modifier) {
    Surface(
        color = VdaaSurfaceElevated,
        shape = VdaaCorners.pill,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            Icon(icon, contentDescription = null, tint = VdaaTextSecondary, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary, maxLines = 1)
        }
    }
}

@Composable
internal fun BlockPersonDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    VdaaConfirmDialog(
        title = "Block $name?",
        text = "They can't call or message you, and you won't hear them or see their chat in rooms.",
        confirmLabel = "Block",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmTestTag = "confirm_block_btn"
    )
}

/** Report the person you are talking to, or have just talked to. */
@Composable
internal fun CallReportSheet(onSubmit: (reason: String) -> Unit, onDismiss: () -> Unit) {
    VdaaBottomSheet(onDismiss = onDismiss, testTag = "call_report_sheet") {
        VdaaReportForm(
            reasons = PersonReportReasons,
            onSubmit = {
                onSubmit(it)
                onDismiss()
            },
            detailsTestTag = "call_report_details_input",
            submitTestTag = "call_report_submit_btn"
        )
    }
}
