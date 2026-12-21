package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PartnerBond
import com.example.data.model.UserProfile
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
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

private val INBOX_REPORT_REASONS = listOf(
    "Abusive Language / Slurs",
    "Harassment or Threats",
    "Spam or Scam Links",
    "Inappropriate Content",
    "Impersonation"
)

/**
 * Full-screen Friend Profile & Safety screen opened when tapping a friend's name while chatting
 * in the Inbox (replaces the small popup dialog with a full edge-to-edge screen).
 */
@OptIn(ExperimentalLayoutApi::class)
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

    var reportExpanded by remember(targetUserId, startWithReportExpanded) {
        mutableStateOf(startWithReportExpanded)
    }
    var selectedPreset by remember { mutableStateOf(INBOX_REPORT_REASONS.first()) }
    var customDetails by remember { mutableStateOf("") }
    var confirmBlockExpanded by remember { mutableStateOf(false) }

    val resolvedName = displayName.ifBlank { profile?.publicPersonaName ?: "Voktalk Friend" }
    val resolvedLevel = profile?.level ?: 1L
    val resolvedStreak = profile?.dailyStreak ?: 0L
    val resolvedBio = profile?.bio?.takeIf { it.isNotBlank() }
    val isPremium = profile?.premiumMember == true
    val isOnline = profile?.isCurrentlyOnline() == true
    val presenceText = profile?.presenceSubtitle() ?: "Offline"

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("inbox_friend_profile_fullscreen"),
        containerColor = VdaaMidnight,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Full-Screen Top App Bar
            Surface(
                color = VdaaMidnightDeep,
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("inbox_friend_profile_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to chat",
                            tint = VdaaTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Friend Profile",
                            style = MaterialTheme.typography.titleLarge,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Profile, Shared TV & Safety Controls",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Scrollable Full-Screen Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Hero Profile Card
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            VdaaAccent.copy(alpha = 0.12f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AvatarBubble(
                                    name = resolvedName,
                                    colorSeed = (profile?.avatarColorIndex ?: 0L).toInt(),
                                    size = 84.dp,
                                    isPremium = isPremium
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (isOnline) VdaaGreen else VdaaTextMuted)
                                        .border(3.dp, VdaaSurface, CircleShape)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = resolvedName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isPremium) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = "Premium member",
                                        tint = VdaaGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (!profile?.username.isNullOrBlank()) {
                                Text(
                                    text = "@${profile.username}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VdaaGold,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Text(
                                text = presenceText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isOnline) VdaaGreen else VdaaTextSecondary,
                                fontWeight = if (isOnline) FontWeight.SemiBold else FontWeight.Normal
                            )

                            // Stats Pills Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProfileStatPill(
                                    label = "Level $resolvedLevel",
                                    accent = VdaaTeal,
                                    modifier = Modifier.weight(1f)
                                )
                                ProfileStatPill(
                                    label = "${resolvedStreak.coerceAtMost(30L)}d Streak",
                                    accent = VdaaGold,
                                    leadingIcon = Icons.Rounded.LocalFireDepartment,
                                    modifier = Modifier.weight(1f)
                                )
                                ProfileStatPill(
                                    label = "${profile?.totalXp ?: 0L} XP",
                                    accent = VdaaAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Surface(
                                color = VdaaSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = resolvedBio ?: "Active Voktalk friend.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }

                            // Primary Voice Call Action
                            if (!isBlockedByMe && !isBlockedByPeer) {
                                Button(
                                    onClick = {
                                        onBack()
                                        onStartCall()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaTeal,
                                        contentColor = VdaaMidnightDeep
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("friend_profile_voice_call_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhoneInTalk,
                                        contentDescription = "Voice call $resolvedName",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Voice Call $resolvedName",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 2. Shared TV Browser Feature Settings Card
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        color = VdaaTeal.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tv,
                                                contentDescription = "Shared TV Browser",
                                                tint = VdaaTeal,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Enable TV Icon in Chat",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Browse Google, YouTube & video sites together once accepted by both friends.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VdaaTextSecondary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Switch(
                                    checked = isTvIconEnabled,
                                    onCheckedChange = onToggleTvIconEnabled,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = VdaaMidnightDeep,
                                        checkedTrackColor = VdaaTeal
                                    ),
                                    modifier = Modifier.testTag("friend_profile_tv_toggle")
                                )
                            }

                            if (isTvIconEnabled && !isBlockedByMe && !isBlockedByPeer) {
                                OutlinedButton(
                                    onClick = {
                                        onBack()
                                        onOpenSharedTvNow()
                                    },
                                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.65f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("friend_profile_launch_tv_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tv,
                                        contentDescription = null,
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Open Shared TV Browser Now",
                                        color = VdaaTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // 3. Block / Unblock Control Card
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isBlockedByMe) VdaaTeal.copy(alpha = 0.5f) else VdaaError.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isBlockedByMe) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = if (isBlockedByMe) VdaaTeal else VdaaError,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (isBlockedByMe) "User Blocked" else "Block $resolvedName",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (isBlockedByMe) {
                                    "$resolvedName is currently blocked from calling you or sending further messages."
                                } else {
                                    "Blocking prevents calls, Shared TV invites, and random call matching with $resolvedName."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextSecondary
                            )

                            if (isBlockedByMe) {
                                Button(
                                    onClick = {
                                        onUnblockUser()
                                        onBack()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaTeal,
                                        contentColor = VdaaMidnightDeep
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("friend_profile_unblock_btn")
                                ) {
                                    Text("Unblock $resolvedName", fontWeight = FontWeight.Bold)
                                }
                            } else if (!confirmBlockExpanded) {
                                OutlinedButton(
                                    onClick = { confirmBlockExpanded = true },
                                    border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_dialog_block_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = "Block user",
                                        tint = VdaaError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Block $resolvedName",
                                        color = VdaaError,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { confirmBlockExpanded = false },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Cancel", color = VdaaTextSecondary)
                                    }
                                    Button(
                                        onClick = {
                                            confirmBlockExpanded = false
                                            onBlockUser()
                                            onBack()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VdaaError,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("friend_profile_confirm_block_btn")
                                    ) {
                                        Text("Confirm Block", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // 4. Report Safety Card
                    Surface(
                        color = VdaaErrorContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    text = if (reportExpanded) "Hide Report Form" else "Report $resolvedName",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            AnimatedVisibility(visible = reportExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = VdaaGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Signals BIG BOSS Safety Admins immediately",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaGold,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        INBOX_REPORT_REASONS.forEach { preset ->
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
                                        placeholder = { Text("Describe what happened...") },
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
                                            onBack()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VdaaGold,
                                            contentColor = VdaaMidnightDeep
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("user_profile_report_submit_btn")
                                    ) {
                                        Text(
                                            text = "Send Safety Report",
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ProfileStatPill(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
