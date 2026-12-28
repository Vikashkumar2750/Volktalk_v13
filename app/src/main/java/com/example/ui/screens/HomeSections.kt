package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.ui.components.AvatarBubble
import com.example.ui.components.RoomCover
import com.example.ui.components.RoomThemeThumbnail
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaInk
import com.example.ui.theme.VdaaLiveOnInk
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

internal data class HomeFriendPreview(
    val userId: String,
    val displayName: String,
    val isOnline: Boolean,
    val avatarColorSeed: Int,
    val isPremium: Boolean
)

internal data class HomeRoomFace(
    val userId: String,
    val name: String,
    val colorSeed: Int
)

/** People in the room we can name: the host first, then members whose profiles are loaded. */
internal fun homeRoomFaces(
    room: VoiceRoom,
    profilesByUid: Map<String, UserProfile>,
    limit: Int = 3
): List<HomeRoomFace> = room.memberUids
    .distinct()
    .sortedByDescending { it == room.ownerId }
    .mapNotNull { uid ->
        val profile = profilesByUid[uid]
        val name = if (uid == room.ownerId && room.ownerUsername.isNotBlank()) {
            room.ownerUsername
        } else {
            profile?.publicPersonaName
        }
        name?.takeIf { it.isNotBlank() }?.let {
            HomeRoomFace(uid, it, profile?.avatarColorIndex?.toInt() ?: uid.hashCode())
        }
    }
    .take(limit)

@Composable
internal fun HomeHeader(
    unreadNotifications: Int,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Who's talking",
            style = MaterialTheme.typography.headlineMedium,
            color = VdaaTextPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        HomeRoundButton(
            icon = Icons.Rounded.Search,
            contentDescription = "Search rooms or join by room ID",
            onClick = onOpenSearch,
            modifier = Modifier.testTag("home_search_btn")
        )
        BadgedBox(
            badge = {
                if (unreadNotifications > 0) {
                    Badge(containerColor = VdaaAccent, contentColor = VdaaOnAccent) {
                        Text(unreadNotifications.coerceAtMost(99).toString())
                    }
                }
            }
        ) {
            HomeRoundButton(
                icon = Icons.Rounded.Notifications,
                contentDescription = if (unreadNotifications > 0) {
                    "Notifications, $unreadNotifications unread"
                } else {
                    "Notifications"
                },
                onClick = onOpenNotifications,
                modifier = Modifier.testTag("notifications_bell_btn")
            )
        }
    }
}

@Composable
private fun HomeRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = VdaaSurfaceElevated,
        modifier = modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = VdaaTextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
internal fun HomeSectionHeader(
    title: String,
    actionLabel: String? = null,
    actionTestTag: String = "",
    onAction: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = VdaaTextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (actionLabel != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.testTag(actionTestTag)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = VdaaAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/** The busiest room right now, given the most space on Home. */
@Composable
internal fun HomeFeaturedRoomCard(
    room: VoiceRoom,
    faces: List<HomeRoomFace>,
    enabled: Boolean,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onJoin,
        enabled = enabled,
        shape = VdaaCorners.extraLarge,
        color = VdaaInk,
        contentColor = Color.White,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_featured_room_${room.id}")
    ) {
        Box {
            RoomCover(
                themeId = room.backgroundThemeId,
                seed = room.id,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 256.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                HomeLivePill(room)
                Column {
                    Spacer(modifier = Modifier.height(48.dp))
                    Text(
                        text = room.title.ifBlank { "Voice room" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(0.72f)
                    )
                    Text(
                        text = hostedBy(room),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f)) {
                            faces.forEach { face ->
                                AvatarBubble(name = face.name, colorSeed = face.colorSeed, size = 34.dp)
                            }
                        }
                        Button(
                            onClick = onJoin,
                            enabled = enabled,
                            shape = VdaaCorners.pill,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = VdaaInk,
                                disabledContainerColor = Color.White.copy(alpha = 0.6f),
                                disabledContentColor = VdaaInk
                            ),
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_featured_join_btn")
                        ) {
                            Text(
                                text = "Join room",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLivePill(room: VoiceRoom) {
    val isLive = room.memberCount > 0L
    Surface(color = VdaaInk, contentColor = Color.White, shape = VdaaCorners.pill) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            when {
                room.status == "locked" -> Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Locked",
                    modifier = Modifier.size(13.dp)
                )
                isLive -> Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(VdaaLiveOnInk)
                )
            }
            Text(
                text = if (isLive) "${room.memberCount} live" else "Be the first in",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun HomeRoomRow(
    room: VoiceRoom,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(VdaaCorners.large)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag("home_room_row_${room.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        RoomThemeThumbnail(
            themeId = room.backgroundThemeId,
            seed = room.id,
            cornerRadius = 16.dp,
            scrimAlpha = 0f,
            modifier = Modifier.size(64.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = room.title.ifBlank { "Voice room" },
                style = MaterialTheme.typography.titleMedium,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = hostedBy(room),
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (room.status == "locked") Icons.Rounded.Lock else Icons.Rounded.Groups,
                contentDescription = if (room.status == "locked") "Locked, people inside" else "People inside",
                tint = VdaaTextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = room.memberCount.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = VdaaTextSecondary
            )
        }
    }
}

private fun hostedBy(room: VoiceRoom): String =
    "Hosted by ${room.ownerUsername.ifBlank { "Voktalk" }}"

/** Online friends when there are any, otherwise everyone. Tapping a friend opens their chat. */
@Composable
internal fun HomeFriendsSection(
    friends: List<HomeFriendPreview>,
    onOpenChat: (HomeFriendPreview) -> Unit,
    onSeeAll: () -> Unit,
    onMeetPeople: () -> Unit
) {
    if (friends.isEmpty()) {
        Surface(
            onClick = onMeetPeople,
            shape = VdaaCorners.large,
            color = VdaaSurface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_meet_people_card")
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneInTalk,
                    contentDescription = null,
                    tint = VdaaAccent,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Meet someone new",
                        style = MaterialTheme.typography.titleMedium,
                        color = VdaaTextPrimary
                    )
                    Text(
                        text = "Start a voice call. Friends you add show up here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextSecondary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = VdaaTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        return
    }

    val online = remember(friends) { friends.filter { it.isOnline } }
    Column {
        HomeSectionHeader(
            title = if (online.isEmpty()) "Friends" else "Friends online",
            actionLabel = "See all",
            actionTestTag = "home_friends_see_all_btn",
            onAction = onSeeAll
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.testTag("home_friends_row")
        ) {
            items(online.ifEmpty { friends }, key = { it.userId }) { friend ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .width(72.dp)
                        .clip(VdaaCorners.medium)
                        .clickable(
                            onClickLabel = "Chat with ${friend.displayName}",
                            onClick = { onOpenChat(friend) }
                        )
                        .testTag("home_friend_${friend.userId}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(68.dp)
                            .border(
                                width = 2.5.dp,
                                color = if (friend.isOnline) VdaaTeal else Color.Transparent,
                                shape = CircleShape
                            )
                    ) {
                        AvatarBubble(
                            name = friend.displayName,
                            colorSeed = friend.avatarColorSeed,
                            size = 56.dp,
                            isPremium = friend.isPremium
                        )
                    }
                    Text(
                        text = friend.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (friend.isOnline) VdaaTextPrimary else VdaaTextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeRoomsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_rooms_loading"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(256.dp)
                .clip(VdaaCorners.extraLarge)
                .background(VdaaSurface)
        )
        repeat(2) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(VdaaCorners.large)
                        .background(VdaaSurface)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(18.dp)
                        .clip(VdaaCorners.small)
                        .background(VdaaSurface)
                )
            }
        }
    }
}
