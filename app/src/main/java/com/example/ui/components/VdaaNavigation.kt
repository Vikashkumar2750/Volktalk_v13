package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextSecondary

const val TAB_HOME = 0
const val TAB_ROOMS = 1
const val TAB_CALL = 2
const val TAB_INBOX = 3
const val TAB_PROFILE = 4

private val NavigationBarHeight = 80.dp

private data class VdaaNavTab(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    /** The rooms page opens from Home, so Home stays lit while it is showing. */
    fun isSelected(selectedTab: Int): Boolean =
        selectedTab == index || (index == TAB_HOME && selectedTab == TAB_ROOMS)
}

private val vdaaTabs = listOf(
    VdaaNavTab(TAB_HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_discover"),
    VdaaNavTab(TAB_CALL, "Call", Icons.Rounded.PhoneInTalk, Icons.Outlined.PhoneInTalk, "nav_random"),
    VdaaNavTab(TAB_INBOX, "Inbox", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_inbox"),
    VdaaNavTab(TAB_PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
)

/** What the tabs show besides their names. */
data class VdaaNavBadges(
    val callActive: Boolean = false,
    val inboxCount: Int = 0,
    val dailyRewardReady: Boolean = false
)

/** Phone navigation: two tabs either side of the Start button. */
@Composable
fun VdaaNavigationBar(
    selectedTab: Int,
    badges: VdaaNavBadges,
    hasLiveRoom: Boolean,
    onSelectTab: (Int) -> Unit,
    onStartRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        containerColor = VdaaMidnightDeep,
        tonalElevation = 0.dp,
        modifier = modifier.navigationBarsPadding()
    ) {
        vdaaTabs.forEachIndexed { position, tab ->
            if (position == vdaaTabs.size / 2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(NavigationBarHeight),
                    contentAlignment = Alignment.Center
                ) {
                    StartRoomButton(hasLiveRoom = hasLiveRoom, onClick = onStartRoom)
                }
            }
            val selected = tab.isSelected(selectedTab)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab.index) },
                icon = { NavTabIcon(tab, selected, badges) },
                label = { NavTabLabel(tab, selected) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = VdaaAccent,
                    selectedTextColor = VdaaAccent,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = VdaaTextSecondary,
                    unselectedTextColor = VdaaTextSecondary
                ),
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}

/** Tablet and landscape navigation, with Start at the top. */
@Composable
fun VdaaNavigationRail(
    selectedTab: Int,
    badges: VdaaNavBadges,
    hasLiveRoom: Boolean,
    onSelectTab: (Int) -> Unit,
    onStartRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        containerColor = VdaaMidnightDeep,
        modifier = modifier,
        header = {
            Spacer(modifier = Modifier.height(8.dp))
            StartRoomButton(hasLiveRoom = hasLiveRoom, onClick = onStartRoom)
            Spacer(modifier = Modifier.height(8.dp))
        }
    ) {
        vdaaTabs.forEach { tab ->
            val selected = tab.isSelected(selectedTab)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab.index) },
                icon = { NavTabIcon(tab, selected, badges) },
                label = { NavTabLabel(tab, selected) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = VdaaAccent,
                    selectedTextColor = VdaaAccent,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = VdaaTextSecondary,
                    unselectedTextColor = VdaaTextSecondary
                ),
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}

/** Starts a room, or goes back to the one this user is hosting. */
@Composable
private fun StartRoomButton(hasLiveRoom: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = VdaaAccent,
        contentColor = VdaaOnAccent,
        modifier = Modifier
            .size(56.dp)
            .testTag("create_room_fab")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (hasLiveRoom) Icons.Rounded.Mic else Icons.Rounded.Add,
                contentDescription = if (hasLiveRoom) "Go to my live room" else "Start a room",
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun NavTabLabel(tab: VdaaNavTab, selected: Boolean) {
    Text(
        text = tab.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun NavTabIcon(tab: VdaaNavTab, selected: Boolean, badges: VdaaNavBadges) {
    BadgedBox(
        badge = {
            when {
                tab.index == TAB_CALL && badges.callActive -> Badge(
                    containerColor = VdaaTeal,
                    modifier = Modifier.semantics { contentDescription = "Call in progress" }
                )
                tab.index == TAB_INBOX && badges.inboxCount > 0 -> Badge(
                    containerColor = VdaaAccent,
                    contentColor = VdaaOnAccent
                ) {
                    Text(badges.inboxCount.coerceAtMost(99).toString())
                }
                tab.index == TAB_PROFILE && badges.dailyRewardReady -> Badge(
                    containerColor = VdaaGold,
                    modifier = Modifier.semantics { contentDescription = "Daily reward ready" }
                )
            }
        }
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = null
        )
    }
}
