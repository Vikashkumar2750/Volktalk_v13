package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Conversation
import com.example.data.model.Friendship
import com.example.data.model.UserProfile
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

private const val SEARCH_FROM_PEOPLE = 8

/** The other person in a [Friendship], as the signed-in user sees them. */
private data class Connection(
    val friendshipId: String,
    val uid: String,
    val name: String,
    val iFollow: Boolean,
    val followsMe: Boolean
)

private fun Friendship.toConnection(myUid: String): Connection {
    val iAmFirst = user1Id == myUid
    val peerId = if (iAmFirst) user2Id else user1Id
    return Connection(
        friendshipId = id,
        uid = peerId,
        name = (if (iAmFirst) user2Name else user1Name).ifBlank { "Member" },
        iFollow = isFollowingFor(myUid),
        followsMe = isFollowingFor(peerId)
    )
}

/** Followers and following, opened from the numbers on your profile. Tapping a person opens them. */
@Composable
fun FollowersFollowingDialog(
    initialTab: Int,
    currentUserId: String,
    allFriendships: List<Friendship>,
    onUnfollow: (friendshipId: String, peerName: String) -> Unit,
    onFollowBack: (friendshipId: String, peerName: String) -> Unit,
    feedbackMessage: String? = null,
    onDismissFeedback: () -> Unit = {},
    onDismiss: () -> Unit,
    profilesByUid: Map<String, UserProfile> = emptyMap(),
    onOpenProfile: (userId: String, name: String) -> Unit = { _, _ -> }
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var search by remember { mutableStateOf("") }
    var askUnfollow by remember { mutableStateOf<Connection?>(null) }

    val connections = remember(allFriendships, currentUserId) { allFriendships.map { it.toConnection(currentUserId) } }
    val followers = connections.filter { it.followsMe }
    val following = connections.filter { it.iFollow }
    val people = if (selectedTab == 0) followers else following
    val shown = people.filter { it.name.contains(search.trim(), ignoreCase = true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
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
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(modifier = Modifier.widthIn(max = 720.dp)) {
                    VdaaTopBar(title = "Your people", onBack = onDismiss, backTestTag = "close_followers_dialog_btn")
                    VdaaSegmentedTabs(
                        options = listOf(
                            VdaaTabOption("Followers", followers.size, "followers_tab"),
                            VdaaTabOption("Following", following.size, "following_tab")
                        ),
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        if (!feedbackMessage.isNullOrBlank()) {
                            item(key = "feedback") { FeedbackLine(feedbackMessage, onDismissFeedback) }
                        }
                        if (connections.size > SEARCH_FROM_PEOPLE || search.isNotEmpty()) {
                            item(key = "search") {
                                VdaaSearchField(
                                    value = search,
                                    onValueChange = { search = it },
                                    placeholder = "Search a name",
                                    testTag = "followers_search_input"
                                )
                            }
                        }
                        if (shown.isEmpty()) {
                            item(key = "empty") { NoPeople(searching = search.isNotBlank(), followersTab = selectedTab == 0) }
                        }
                        items(shown, key = { it.friendshipId }) { person ->
                            ConnectionRow(
                                person = person,
                                profile = profilesByUid[person.uid],
                                onOpen = { onOpenProfile(person.uid, person.name) },
                                onFollow = { onFollowBack(person.friendshipId, person.name) },
                                onAskUnfollow = { askUnfollow = person }
                            )
                        }
                    }
                }
            }
        }
    }

    askUnfollow?.let { person ->
        VdaaConfirmDialog(
            title = "Unfollow ${person.name}?",
            text = "Your chat with them is limited to ${Conversation.MAX_MESSAGES_AFTER_UNFOLLOW} messages until you follow them again.",
            confirmLabel = "Unfollow",
            onConfirm = {
                askUnfollow = null
                onUnfollow(person.friendshipId, person.name)
            },
            onDismiss = { askUnfollow = null },
            confirmTestTag = "confirm_unfollow_btn"
        )
    }
}

@Composable
private fun ConnectionRow(
    person: Connection,
    profile: UserProfile?,
    onOpen: () -> Unit,
    onFollow: () -> Unit,
    onAskUnfollow: () -> Unit
) {
    Surface(color = VdaaSurface, shape = VdaaCorners.large, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .clickable(onClickLabel = "Open profile", onClick = onOpen)
                .testTag("connection_row_${person.uid}")
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvatarBubble(
                name = person.name,
                colorSeed = profile?.avatarColorIndex?.toInt() ?: person.uid.hashCode(),
                size = 48.dp,
                isPremium = profile?.premiumMember == true
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = person.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        person.iFollow && person.followsMe -> "Friends"
                        person.followsMe -> "Follows you"
                        else -> "Doesn't follow you back"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (person.iFollow) {
                VdaaTonalButton(
                    text = "Following",
                    onClick = onAskUnfollow,
                    testTag = "unfollow_btn_${person.uid}"
                )
            } else {
                Button(
                    onClick = onFollow,
                    shape = VdaaCorners.pill,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("follow_back_btn_${person.uid}")
                ) { Text("Follow back", style = MaterialTheme.typography.labelLarge, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun FeedbackLine(message: String, onDismiss: () -> Unit) {
    Surface(
        color = VdaaSurfaceElevated,
        shape = VdaaCorners.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("followers_feedback_banner")
    ) {
        Row(modifier = Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss message", tint = VdaaTextSecondary)
            }
        }
    }
}

@Composable
private fun NoPeople(searching: Boolean, followersTab: Boolean) {
    when {
        searching -> VdaaEmptyList(Icons.Rounded.Search, "No one by that name", "Check the spelling and try again.")
        followersTab -> VdaaEmptyList(
            Icons.Rounded.PeopleOutline,
            "No followers yet",
            "Join a room and talk. People who follow you show up here."
        )
        else -> VdaaEmptyList(
            Icons.Rounded.PeopleOutline,
            "You don't follow anyone yet",
            "Tap a person in a room or call and add them as a friend."
        )
    }
}
