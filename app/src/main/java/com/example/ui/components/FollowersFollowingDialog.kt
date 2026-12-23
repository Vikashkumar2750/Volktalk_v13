package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Friendship
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaAccentContainer
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

@Composable
fun FollowersFollowingDialog(
    initialTab: Int,
    currentUserId: String,
    allFriendships: List<Friendship>,
    onUnfollow: (friendshipId: String, peerName: String) -> Unit,
    onFollowBack: (friendshipId: String, peerName: String) -> Unit,
    feedbackMessage: String? = null,
    onDismissFeedback: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var searchQuery by remember { mutableStateOf("") }

    val followers = remember(allFriendships, currentUserId) {
        allFriendships.filter { f ->
            val peerId = if (f.user1Id == currentUserId) f.user2Id else f.user1Id
            f.isFollowingFor(peerId)
        }
    }
    val following = remember(allFriendships, currentUserId) {
        allFriendships.filter { it.isFollowingFor(currentUserId) }
    }
    val activeBaseList = if (selectedTab == 0) followers else following
    val activeList = remember(activeBaseList, searchQuery, currentUserId) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            activeBaseList
        } else {
            activeBaseList.filter { f ->
                val isUser1 = f.user1Id == currentUserId
                val peerName = if (isUser1) f.user2Name else f.user1Name
                peerName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            color = VdaaMidnight,
            modifier = Modifier
                .fillMaxSize()
                .testTag("followers_following_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VdaaMidnight)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = VdaaSurface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("close_followers_dialog_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = VdaaTextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Followers & Following",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${followers.size} followers · ${following.size} following",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = VdaaSurface,
                            contentColor = VdaaAccent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                            indicator = { positions ->
                                if (selectedTab < positions.size) {
                                    TabRowDefaults.SecondaryIndicator(
                                        modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                                        color = VdaaAccent
                                    )
                                }
                            }
                        ) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                modifier = Modifier.testTag("followers_tab"),
                                text = {
                                    Text(
                                        text = "Followers (${followers.size})",
                                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selectedTab == 0) VdaaAccent else VdaaTextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                modifier = Modifier.testTag("following_tab"),
                                text = {
                                    Text(
                                        text = "Following (${following.size})",
                                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selectedTab == 1) VdaaAccent else VdaaTextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                        HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 16.dp)
                ) {
                    Spacer(modifier = Modifier.height(10.dp))
                    if (!feedbackMessage.isNullOrBlank()) {
                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .testTag("followers_feedback_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = feedbackMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissFeedback,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss message",
                                        tint = VdaaTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Both sides following = Friends. Unfollowing only removes them from your Following list.",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextMuted,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = if (selectedTab == 0) "Search followers..." else "Search following...",
                                color = VdaaTextMuted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = VdaaTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = VdaaTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VdaaAccent,
                            unfocusedBorderColor = VdaaOutline.copy(alpha = 0.45f),
                            focusedContainerColor = VdaaSurface,
                            unfocusedContainerColor = VdaaSurface,
                            focusedTextColor = VdaaTextPrimary,
                            unfocusedTextColor = VdaaTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("followers_search_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (activeList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = VdaaAccentContainer,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PeopleOutline,
                                            contentDescription = null,
                                            tint = VdaaAccent,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = when {
                                        searchQuery.isNotBlank() -> "No matching users"
                                        selectedTab == 0 -> "No followers yet"
                                        else -> "Not following anyone yet"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = when {
                                        searchQuery.isNotBlank() -> "Try a different name."
                                        selectedTab == 0 -> "People who follow you will appear here."
                                        else -> "Follow friends from rooms, calls, or Inbox."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VdaaTextSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            items(activeList, key = { it.id }) { friendship ->
                                val isUser1 = friendship.user1Id == currentUserId
                                val peerId = if (isUser1) friendship.user2Id else friendship.user1Id
                                val peerName = (if (isUser1) friendship.user2Name else friendship.user1Name)
                                    .ifBlank { "Member" }
                                val iAmFollowing = friendship.isFollowingFor(currentUserId)
                                val followsMe = friendship.isFollowingFor(peerId)

                                Surface(
                                    color = VdaaSurface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            AvatarBubble(
                                                name = peerName,
                                                colorSeed = peerId.hashCode(),
                                                size = 44.dp
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = peerName,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = VdaaTextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = when {
                                                        iAmFollowing && followsMe -> "Friends · Mutual follow"
                                                        iAmFollowing -> "Following · Not mutual"
                                                        else -> "Follows you"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = when {
                                                        iAmFollowing && followsMe -> VdaaTeal
                                                        iAmFollowing -> VdaaTextSecondary
                                                        else -> VdaaTextMuted
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        if (iAmFollowing) {
                                            OutlinedButton(
                                                onClick = { onUnfollow(friendship.id, peerName) },
                                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.6f)),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("unfollow_btn_${peerId}")
                                            ) {
                                                Text(
                                                    text = "Unfollow",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = VdaaTextSecondary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        } else {
                                            Button(
                                                onClick = { onFollowBack(friendship.id, peerName) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = VdaaAccent,
                                                    contentColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("follow_back_btn_${peerId}")
                                            ) {
                                                Text(
                                                    text = if (followsMe) "Follow Back" else "Follow",
                                                    style = MaterialTheme.typography.labelMedium,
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
                }
            }
        }
    }
}
