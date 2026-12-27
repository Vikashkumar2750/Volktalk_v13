package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.VdaaCatalog
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/**
 * Full categorized Emoji Picker panel for Voice Room chat so users have all emojis available
 * to append into their message draft or quick-send directly as a reaction.
 */
@Composable
fun RoomEmojiPicker(
    onEmojiSelected: (String) -> Unit,
    onQuickSendEmoji: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = VdaaCatalog.emojiCategories
    var selectedCategoryId by remember { mutableStateOf(categories.first().id) }
    var tapToSendDirectly by remember { mutableStateOf(false) }

    val activeCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.first()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("room_emoji_picker"),
        color = VdaaSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp)
        ) {
            // Top bar: Title + Mode toggle (Insert vs Instant Send) + Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${activeCategory.icon} ${activeCategory.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (tapToSendDirectly) VdaaAccent.copy(alpha = 0.2f) else VdaaSurfaceElevated,
                        shape = VdaaCorners.pill,
                        border = BorderStroke(
                            1.dp,
                            if (tapToSendDirectly) VdaaAccent else VdaaOutline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .clickable { tapToSendDirectly = !tapToSendDirectly }
                            .testTag("emoji_mode_toggle")
                    ) {
                        Text(
                            text = if (tapToSendDirectly) "Tap = Send Now" else "Tap = Add to Chat",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tapToSendDirectly) VdaaAccent else VdaaTeal,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close emoji picker",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Category selector strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(categories, key = { it.id }) { category ->
                    val selected = category.id == activeCategory.id
                    Surface(
                        color = if (selected) VdaaAccent.copy(alpha = 0.2f) else VdaaMidnightDeep,
                        shape = VdaaCorners.medium,
                        border = BorderStroke(
                            1.dp,
                            if (selected) VdaaAccent else VdaaOutline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .clickable { selectedCategoryId = category.id }
                            .testTag("emoji_cat_${category.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = category.icon, fontSize = 15.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) VdaaAccent else VdaaTextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Scrollable Emoji Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 44.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(activeCategory.emojis) { emoji ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(VdaaCorners.medium)
                            .background(Color.Transparent)
                            .clickable {
                                if (tapToSendDirectly) {
                                    onQuickSendEmoji(emoji)
                                } else {
                                    onEmojiSelected(emoji)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = emoji,
                            fontSize = 22.sp
                        )
                    }
                }
            }
        }
    }
}
