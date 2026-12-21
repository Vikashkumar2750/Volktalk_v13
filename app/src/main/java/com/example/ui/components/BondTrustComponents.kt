package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.games.VelvetLoungeEngine
import com.example.data.model.PartnerBond
import com.example.data.model.UserProfile
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

@Composable
fun ActivityPresenceBadge(
    presence: String,
    online: Boolean = true,
    modifier: Modifier = Modifier
) {
    val label = VelvetLoungeEngine.activityPresenceLabel(
        if (!online && presence == UserProfile.PRESENCE_ONLINE) UserProfile.PRESENCE_OFFLINE else presence
    )
    val dotColor = when (presence) {
        UserProfile.PRESENCE_COUPLE_ROOM -> VdaaAccent
        UserProfile.PRESENCE_SOCIAL_LOUNGE -> VdaaGold
        UserProfile.PRESENCE_OFFLINE -> VdaaTextMuted
        else -> if (online) VdaaGreen else VdaaTextMuted
    }
    Surface(
        color = dotColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
        modifier = modifier.testTag("activity_presence_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Surface(
                color = dotColor,
                shape = CircleShape,
                modifier = Modifier.size(7.dp)
            ) {
                Box(Modifier.size(7.dp))
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = dotColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileTransparencyPills(
    profile: UserProfile,
    modifier: Modifier = Modifier
) {
    val tags = VelvetLoungeEngine.computeTransparencyTags(profile)
    val vibe = VelvetLoungeEngine.computeVibeMeter(profile)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.testTag("profile_transparency_pills")
    ) {
        ActivityPresenceBadge(
            presence = profile.activityPresence,
            online = profile.online
        )
        Surface(
            color = VdaaTeal.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.45f))
        ) {
            Text(
                text = vibe.badgeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = VdaaTeal,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        tags.forEach { tag ->
            val pillColor: Color = when (tag) {
                "Shield Off" -> VdaaError
                "Recently Unlinked" -> VdaaGold
                "Recently Flirted" -> VdaaAccent
                "Loyal Bond" -> VdaaGreen
                else -> VdaaTextSecondary
            }
            Surface(
                color = pillColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = pillColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun VibeMeterCard(
    profile: UserProfile,
    modifier: Modifier = Modifier
) {
    val summary = VelvetLoungeEngine.computeVibeMeter(profile)
    Surface(
        color = VdaaSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("vibe_meter_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Loyalty vs Flirt Vibe Meter",
                        tint = VdaaTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Vibe & Trust Score",
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${summary.loyaltyScore}% · ${summary.badgeLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = VdaaGold,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { summary.loyaltyScore / 100f },
                color = if (summary.loyaltyScore >= 70) VdaaGreen else if (summary.loyaltyScore >= 40) VdaaGold else VdaaAccent,
                trackColor = VdaaMidnightDeep,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Text(
                text = if (summary.loyalStreakDays > 0) {
                    "Loyal Streak: ${summary.loyalStreakDays} day(s) · Flirt events: ${profile.flirtActivityCount}"
                } else {
                    "Lounge visits: ${profile.loungeSessionsCount} · Flirt events: ${profile.flirtActivityCount}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = VdaaTextSecondary
            )
        }
    }
}

@Composable
fun OneBondManagerCard(
    currentUserId: String,
    profile: UserProfile,
    activeBond: PartnerBond?,
    incomingPendingBond: PartnerBond?,
    outgoingPendingBond: PartnerBond?,
    onAcceptBond: (PartnerBond) -> Unit,
    onDeclineBond: (PartnerBond) -> Unit,
    onOpenCoupleSanctuary: () -> Unit,
    onInitiateUnlink: (PartnerBond) -> Unit,
    onCancelUnlink: (PartnerBond) -> Unit,
    onFinalizeUnlink: (PartnerBond) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VdaaSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (activeBond != null) VdaaAccent.copy(alpha = 0.55f) else VdaaOutline.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("one_bond_manager_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (profile.bondShieldOff) Icons.Rounded.Shield else Icons.Rounded.Favorite,
                        contentDescription = "One-Bond Partner Status",
                        tint = if (profile.bondShieldOff) VdaaError else VdaaAccent
                    )
                    Text(
                        text = "One-Bond Partner Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (profile.bondShieldOff) {
                    Surface(
                        color = VdaaError.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Shield Off",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaError,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            when {
                activeBond != null -> {
                    val partnerName = activeBond.otherPartnerName(currentUserId).ifBlank { profile.bondedPartnerName.ifBlank { "Partner" } }
                    val isCoolingOff = activeBond.status == PartnerBond.STATUS_COOLING_OFF
                    Text(
                        text = if (isCoolingOff) {
                            "⏳ Unlink Grace Period with $partnerName"
                        } else {
                            "💞 Exclusive Loyal Bond with $partnerName"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isCoolingOff) VdaaGold else VdaaTeal,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (isCoolingOff) {
                        val remainingMs = activeBond.remainingCoolingOffMs()
                        val hrs = remainingMs / 3_600_000L
                        val mins = (remainingMs % 3_600_000L) / 60_000L
                        val isPartnerMutual = activeBond.unlinkRequestedBy.isNotBlank() && activeBond.unlinkRequestedBy != currentUserId
                        Text(
                            text = if (isPartnerMutual) {
                                "$partnerName requested unlink (${hrs}h ${mins}m left). You can mutually confirm or cancel."
                            } else {
                                "24-hour cooling-off active: ${hrs}h ${mins}m left before returning to Single."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onCancelUnlink(activeBond) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cancel_bond_unlink_btn")
                            ) {
                                Text("Keep Bond", color = VdaaTeal, maxLines = 1, softWrap = false)
                            }
                            if (isPartnerMutual || remainingMs <= 0L) {
                                Button(
                                    onClick = { onFinalizeUnlink(activeBond) },
                                    colors = ButtonDefaults.buttonColors(containerColor = VdaaError, contentColor = VdaaOnAccent),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("finalize_bond_unlink_btn")
                                ) {
                                    Text(
                                        text = if (isPartnerMutual) "Confirm Mutual" else "Finish Unlink",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onOpenCoupleSanctuary,
                                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_couple_sanctuary_btn")
                            ) {
                                Icon(Icons.Rounded.Weekend, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Couple Sanctuary", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onInitiateUnlink(activeBond) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("initiate_bond_unlink_btn")
                            ) {
                                Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = VdaaGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("24h Unlink", color = VdaaGold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                incomingPendingBond != null -> {
                    Text(
                        text = "${incomingPendingBond.requesterName} sent you an exclusive Loyal Bond request!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onAcceptBond(incomingPendingBond) },
                            colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("accept_bond_request_btn")
                        ) {
                            Text("Accept Bond", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { onDeclineBond(incomingPendingBond) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("decline_bond_request_btn")
                        ) {
                            Text("Decline", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
                        }
                    }
                }

                outgoingPendingBond != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = VdaaGold, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Pending Loyal Bond request sent to ${outgoingPendingBond.partnerName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaGold
                        )
                    }
                }

                else -> {
                    Text(
                        text = "Single · Open any friend's profile in Inbox or a Voice Room to send a Loyal Bond request (strictly 1 partner at a time).",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary
                    )
                }
            }
        }
    }
}
