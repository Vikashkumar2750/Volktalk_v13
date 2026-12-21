package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

private val DEFAULT_REPORT_REASONS = listOf(
    "Abusive Language / Slurs",
    "Harassment or Threats",
    "Inappropriate Voice Audio",
    "Spam or Scam Links",
    "Impersonation"
)

/**
 * Reusable User Profile Dialog shown when inspecting another member in a Voice Room,
 * Social Inbox, or Community Leaderboard.
 * Prominently includes a "Report User" button that sends a live moderation signal to
 * Firestore (`reports` collection) for BIG BOSS Safety Admins to monitor & act upon.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    var reportExpanded by remember { mutableStateOf(startWithReportExpanded) }
    var selectedPreset by remember { mutableStateOf(DEFAULT_REPORT_REASONS.first()) }
    var customDetails by remember { mutableStateOf("") }

    val resolvedName = displayName.ifBlank { profile?.publicPersonaName ?: "Voktalk User" }
    val resolvedLevel = profile?.level ?: 1L
    val resolvedStreak = profile?.dailyStreak ?: 0L
    val resolvedBio = profile?.bio?.takeIf { it.isNotBlank() }
    val isPremium = profile?.premiumMember == true

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        modifier = Modifier.testTag("user_profile_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AvatarBubble(
                    name = resolvedName,
                    colorSeed = (profile?.avatarColorIndex ?: 0L).toInt(),
                    size = 44.dp,
                    isPremium = isPremium
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = resolvedName,
                            style = MaterialTheme.typography.titleLarge,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isPremium) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Premium member",
                                tint = VdaaGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append("Level $resolvedLevel")
                            if (resolvedStreak > 0L) append(" · ${resolvedStreak}d streak")
                            if (!roleSubtitle.isNullOrBlank()) append(" · $roleSubtitle")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTeal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Profile overview stats
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!profile?.username.isNullOrBlank()) {
                            Text(
                                text = "@${profile.username}",
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = resolvedBio ?: "Active Voktalk social voice member.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = VdaaGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${resolvedStreak.coerceAtMost(30L)}/30d Streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextPrimary
                                )
                            }
                            Text(
                                text = "${profile?.totalXp ?: 0L} XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Quick social actions
                if (isAlreadyFriend || onAddFriend != null || onBlockUser != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isAlreadyFriend) {
                            Surface(
                                color = VdaaTeal.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_dialog_friends_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "Friends ✓",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VdaaTeal,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else if (onAddFriend != null && profile?.allowFriendRequests == false) {
                            Surface(
                                color = VdaaSurfaceElevated,
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_dialog_requests_off_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = "Requests Off",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VdaaTextMuted,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else if (onAddFriend != null) {
                            OutlinedButton(
                                onClick = {
                                    onAddFriend()
                                    onDismiss()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_dialog_add_friend_btn")
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = VdaaTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Add Friend",
                                    color = VdaaTeal,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (onBlockUser != null) {
                            OutlinedButton(
                                onClick = {
                                    onBlockUser()
                                    onDismiss()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_dialog_block_btn")
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = VdaaTextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Block",
                                    color = VdaaTextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Prominent "Report User" Safety Signal Button
                Surface(
                    color = VdaaErrorContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { reportExpanded = !reportExpanded },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaError,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("user_profile_report_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = "Report user",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (reportExpanded) "Hide Report Form" else "Report User",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        AnimatedVisibility(visible = reportExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = VdaaGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Signals BIG BOSS Safety Admins immediately",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DEFAULT_REPORT_REASONS.forEach { preset ->
                                        FilterChip(
                                            selected = selectedPreset == preset,
                                            onClick = { selectedPreset = preset },
                                            label = {
                                                Text(
                                                    text = preset,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = VdaaError.copy(alpha = 0.25f),
                                                selectedLabelColor = VdaaTextPrimary,
                                                containerColor = VdaaMidnightDeep,
                                                labelColor = VdaaTextSecondary
                                            )
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = customDetails,
                                    onValueChange = { customDetails = it.take(220) },
                                    label = { Text("Additional details (optional)") },
                                    placeholder = { Text("Describe what happened in the room...") },
                                    maxLines = 3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_profile_report_reason_input")
                                )
                                Button(
                                    onClick = {
                                        val finalReason = buildString {
                                            append(selectedPreset)
                                            val extra = customDetails.trim()
                                            if (extra.isNotEmpty()) {
                                                append(": ")
                                                append(extra)
                                            }
                                        }.take(300)
                                        onSubmitReport(finalReason)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaGold,
                                        contentColor = VdaaMidnightDeep
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("user_profile_report_submit_btn")
                                ) {
                                    Text(
                                        text = "Send Safety Report",
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}
