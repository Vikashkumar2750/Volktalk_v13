package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

data class RoomBackgroundTheme(
    val id: String,
    val name: String,
    val vibeTag: String,
    val accentColor: Color,
    val secondaryColor: Color,
    @DrawableRes val drawableRes: Int? = null
)

object RoomThemeCatalog {
    const val DEFAULT_THEME_ID = "midnight_obsidian"

    val themes: List<RoomBackgroundTheme> = listOf(
        RoomBackgroundTheme(
            id = "midnight_obsidian",
            name = "Obsidian Studio",
            vibeTag = "Classic",
            accentColor = VdaaTeal,
            secondaryColor = VdaaAccent,
            drawableRes = null
        ),
        RoomBackgroundTheme(
            id = "aurora_night",
            name = "Aurora Midnight",
            vibeTag = "Northern Glow",
            accentColor = Color(0xFF2DD4BF),
            secondaryColor = Color(0xFF818CF8),
            drawableRes = R.drawable.img_room_bg_aurora
        ),
        RoomBackgroundTheme(
            id = "royal_gold",
            name = "Royal Gold",
            vibeTag = "VIP Lounge",
            accentColor = VdaaGold,
            secondaryColor = Color(0xFFD97706),
            drawableRes = R.drawable.img_room_bg_royal_gold
        ),
        RoomBackgroundTheme(
            id = "sakura_night",
            name = "Sakura Night",
            vibeTag = "Neo Tokyo",
            accentColor = Color(0xFF60A5FA),
            secondaryColor = Color(0xFFA855F7),
            drawableRes = R.drawable.img_room_bg_sakura_night
        ),
        RoomBackgroundTheme(
            id = "lofi_rain",
            name = "Lo-Fi Rain Café",
            vibeTag = "Cozy Acoustic",
            accentColor = Color(0xFFFB923C),
            secondaryColor = Color(0xFF38BDF8),
            drawableRes = R.drawable.img_room_bg_lofi_rain
        ),
        RoomBackgroundTheme(
            id = "cosmic_nebula",
            name = "Cosmic Nebula",
            vibeTag = "Starlight Stage",
            accentColor = Color(0xFF38BDF8),
            secondaryColor = Color(0xFFC084FC),
            drawableRes = R.drawable.img_room_bg_cosmic_nebula
        )
    )

    fun resolve(themeId: String?): RoomBackgroundTheme {
        val clean = themeId?.trim().orEmpty()
        return themes.firstOrNull { it.id == clean } ?: themes.first()
    }
}

/**
 * Full-bleed aesthetic voice room background canvas with calibrated obsidian readability scrims
 * so both the artwork and speaker/chat overlays look crisp and luminous.
 */
@Composable
fun RoomBackgroundCanvas(
    themeId: String?,
    modifier: Modifier = Modifier
) {
    val theme = RoomThemeCatalog.resolve(themeId)
    Box(modifier = modifier.fillMaxSize().background(VdaaMidnightDeep)) {
        if (theme.drawableRes != null) {
            Image(
                painter = painterResource(id = theme.drawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Tuned readability scrim: rich header/footer contrast while preserving mid-stage artwork glow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to VdaaMidnightDeep.copy(alpha = 0.78f),
                            0.28f to VdaaMidnightDeep.copy(alpha = 0.46f),
                            0.62f to VdaaMidnightDeep.copy(alpha = 0.62f),
                            1.0f to VdaaMidnightDeep.copy(alpha = 0.90f)
                        )
                    )
            )
        } else {
            // Signature Obsidian Studio radial + linear ambient canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF141B2D),
                                VdaaMidnight,
                                VdaaMidnightDeep
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                theme.accentColor.copy(alpha = 0.14f),
                                theme.secondaryColor.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            radius = 950f
                        )
                    )
            )
        }
    }
}

/**
 * Compact rounded artwork thumbnail representing a room's aesthetic theme.
 * Used across Discover RoomCards, FloatingMiniRoomBar, and Rich Room Invite Cards.
 */
@Composable
fun RoomThemeThumbnail(
    themeId: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    scrimAlpha: Float = 0.22f
) {
    val theme = RoomThemeCatalog.resolve(themeId)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        theme.accentColor.copy(alpha = 0.45f),
                        VdaaSurfaceElevated,
                        theme.secondaryColor.copy(alpha = 0.42f)
                    )
                )
            )
    ) {
        if (theme.drawableRes != null) {
            Image(
                painter = painterResource(id = theme.drawableRes),
                contentDescription = "${theme.name} room theme",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF1A2540),
                                Color(0xFF131A2B),
                                Color(0xFF28193A)
                            )
                        )
                    )
            )
        }
        if (scrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                VdaaMidnightDeep.copy(alpha = scrimAlpha)
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Horizontal compact theme picker strip for Create Room and Room Settings dialogs.
 */
@Composable
fun RoomThemePickerRow(
    selectedThemeId: String,
    onSelectTheme: (RoomBackgroundTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Rounded.Palette,
                contentDescription = null,
                tint = VdaaTeal,
                modifier = Modifier.size(15.dp)
            )
            Text(
                "Room Aesthetic Background",
                style = MaterialTheme.typography.labelLarge,
                color = VdaaTextSecondary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(RoomThemeCatalog.themes, key = { it.id }) { theme ->
                val selected = theme.id == selectedThemeId
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(78.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTheme(theme) }
                        .testTag("theme_chip_${theme.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) theme.accentColor else VdaaOutline.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp)
                            )
                    ) {
                        RoomThemeThumbnail(
                            themeId = theme.id,
                            cornerRadius = 12.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(VdaaMidnightDeep.copy(alpha = 0.85f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = theme.accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = theme.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) VdaaTextPrimary else VdaaTextMuted,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Full visual 2-column room theme gallery modal for Room Owners & BIG BOSS live inside a Voice Room.
 */
@Composable
fun RoomThemePickerDialog(
    currentThemeId: String,
    onSelectTheme: (RoomBackgroundTheme) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(22.dp))
                .testTag("room_theme_picker_dialog"),
            color = VdaaSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.75f))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(VdaaTeal.copy(alpha = 0.16f))
                                .border(1.dp, VdaaTeal.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = VdaaTeal,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                "Room Background Theme",
                                style = MaterialTheme.typography.titleMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Synced live to all listeners in this room",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = VdaaTextSecondary)
                    }
                }

                Spacer(Modifier.height(14.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.height(380.dp)
                ) {
                    items(RoomThemeCatalog.themes, key = { it.id }) { theme ->
                        val isSelected = theme.id == currentThemeId
                        Card(
                            onClick = { onSelectTheme(theme) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = VdaaSurfaceElevated),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) theme.accentColor else VdaaOutline.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.18f)
                                .testTag("theme_card_${theme.id}")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                RoomThemeThumbnail(
                                    themeId = theme.id,
                                    cornerRadius = 16.dp,
                                    scrimAlpha = 0.45f,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.45f to Color.Transparent,
                                                1.0f to VdaaMidnightDeep.copy(alpha = 0.92f)
                                            )
                                        )
                                )
                                if (isSelected) {
                                    Surface(
                                        color = theme.accentColor,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = VdaaMidnightDeep,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                "ACTIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VdaaMidnightDeep,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = theme.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = theme.vibeTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = theme.accentColor,
                                        fontWeight = FontWeight.Medium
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
