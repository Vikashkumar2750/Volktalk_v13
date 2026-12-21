package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.VoiceRoom
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.LocalVdaaThemeToggle
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.abs

@Composable
fun VdaaLiveBadge(
    label: String = "LIVE",
    color: Color = VdaaAccent
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "pulse_scale"
    )
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.75.dp, color.copy(alpha = 0.36f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.5.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AvatarBubble(
    name: String,
    colorSeed: Int = abs(name.hashCode()),
    size: Dp = 44.dp,
    isSpeaking: Boolean = false,
    audioLevel: Float = 0f,
    isPremium: Boolean = false,
    speakingColor: Color = VdaaGreen
) {
    val baseColor = AvatarPalette[abs(colorSeed) % AvatarPalette.size]

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size + 8.dp)
    ) {
        if (isSpeaking) {
            val speakTransition = rememberInfiniteTransition(label = "speaker_halo")
            val waveProgress by speakTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1050, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "speaker_wave_phase"
            )
            val glowPulse by speakTransition.animateFloat(
                initialValue = 0.86f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 320, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "speaker_glow_pulse"
            )
            val levelBoost = audioLevel.coerceIn(0f, 1f) * 0.22f
            val wave1 = waveProgress
            val wave2 = (waveProgress + 0.33f) % 1f
            val wave3 = (waveProgress + 0.66f) % 1f

            // Three staggered expanding circular vibration rings around the seat
            listOf(
                Triple(wave1, 2.2.dp, 0.90f),
                Triple(wave2, 1.9.dp, 0.78f),
                Triple(wave3, 1.5.dp, 0.64f)
            ).forEach { (phase, strokeWidth, maxAlpha) ->
                val ringScale = 1.0f + phase * (0.40f + levelBoost)
                val ringAlpha = ((1f - phase) * maxAlpha).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .size(size + 6.dp)
                        .graphicsLayer {
                            scaleX = ringScale
                            scaleY = ringScale
                            alpha = ringAlpha
                        }
                        .border(
                            width = strokeWidth,
                            color = speakingColor,
                            shape = CircleShape
                        )
                )
            }

            // Soft continuous glowing vibration aura directly hugging the avatar circle
            Box(
                modifier = Modifier
                    .size(size + 8.dp)
                    .graphicsLayer {
                        scaleX = glowPulse + levelBoost * 0.25f
                        scaleY = glowPulse + levelBoost * 0.25f
                    }
                    .clip(CircleShape)
                    .background(speakingColor.copy(alpha = 0.22f))
            )

            // Crisp bright speaking ring around the avatar circumference
            Box(
                modifier = Modifier
                    .size(size + 5.dp)
                    .clip(CircleShape)
                    .border(2.4.dp, speakingColor, CircleShape)
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(baseColor, baseColor.copy(alpha = 0.65f))
                    )
                )
                .border(
                    width = if (isPremium) 2.dp else 1.dp,
                    color = if (isPremium) VdaaGold else Color.White.copy(alpha = 0.25f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.take(2).uppercase().ifBlank { "VD" },
                style = if (size <= 34.dp) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
        if (isPremium) {
            val badgeSize = if (size <= 34.dp) 14.dp else 18.dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(VdaaMidnightDeep)
                    .border(1.dp, VdaaGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = "Premium member",
                    tint = VdaaGold,
                    modifier = Modifier.size(if (size <= 34.dp) 9.dp else 12.dp)
                )
            }
        }
    }
}

@Composable
fun RoomCard(
    room: VoiceRoom,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = RoomThemeCatalog.resolve(room.backgroundThemeId)
    val isDark = LocalVdaaDarkTheme.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("room_card_${room.roomCode}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
        border = BorderStroke(
            width = 0.75.dp,
            color = if (room.announcementLocked) {
                VdaaGold.copy(alpha = 0.65f)
            } else if (isDark) {
                VdaaOutline.copy(alpha = 0.55f)
            } else {
                VdaaOutline.copy(alpha = 0.75f)
            }
        )
    ) {
        Column {
            // Clean Studio Artwork Header Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
            ) {
                RoomThemeThumbnail(
                    themeId = room.backgroundThemeId,
                    cornerRadius = 0.dp,
                    scrimAlpha = 0.50f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF333333).copy(alpha = 0.24f),
                                    Color(0xFF333333).copy(alpha = 0.86f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        VdaaLiveBadge(
                            label = if (room.status == "locked") "LOCKED" else "LIVE",
                            color = if (room.status == "locked") VdaaGold else VdaaAccent
                        )
                        Surface(
                            color = Color(0xFF333333).copy(alpha = 0.72f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = room.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = Color(0xFF333333).copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = room.roomCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.90f),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp)
                        )
                    }
                }
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (room.description.isNotBlank()) {
                    Text(
                        text = room.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (room.announcementLocked && room.announcementText.isNotBlank()) {
                    Surface(
                        color = VdaaGold.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, VdaaGold.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Safety Announcement",
                                tint = VdaaGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = room.announcementText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VdaaGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        AvatarBubble(name = room.ownerUsername, size = 30.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = room.ownerUsername,
                                style = MaterialTheme.typography.labelLarge,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Host · ${theme.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = VdaaTeal.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Speakers",
                                    tint = VdaaTeal,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${room.speakerCount}/10",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTeal,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = "Members",
                                    tint = VdaaTextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${room.memberCount}/50",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        if (room.status == "locked") {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Room Locked",
                                tint = VdaaGold,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VdaaGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = ""
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(50.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        contentPadding = PaddingValues(0.dp),
        shape = RoundedCornerShape(16.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = VdaaSurfaceElevated
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .background(
                    brush = if (enabled) {
                        Brush.horizontalGradient(listOf(VdaaAccent, Color(0xFFFF5E78)))
                    } else {
                        Brush.horizontalGradient(listOf(VdaaSurfaceElevated, VdaaSurfaceElevated))
                    },
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact, accessible top-bar Dark / Light Mode toggle button.
 * Reads [LocalVdaaDarkTheme] and invokes [LocalVdaaThemeToggle] by default so any screen header
 * can place it effortlessly with consistent styling and 48dp touch target.
 */
@Composable
fun ThemeModeToggleButton(
    modifier: Modifier = Modifier,
    isDark: Boolean = LocalVdaaDarkTheme.current,
    onToggle: () -> Unit = LocalVdaaThemeToggle.current,
    compactIconOnly: Boolean = false
) {
    if (compactIconOnly) {
        IconButton(
            onClick = onToggle,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .testTag("theme_mode_toggle_btn")
        ) {
            Surface(
                shape = CircleShape,
                color = VdaaSurface,
                border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.55f)),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDark) "Switch to Light Mode" else "Switch to Dark Mode",
                        tint = if (isDark) VdaaGold else VdaaAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    } else {
        Surface(
            onClick = onToggle,
            shape = RoundedCornerShape(999.dp),
            color = VdaaSurface,
            border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.55f)),
            modifier = modifier
                .minimumInteractiveComponentSize()
                .height(38.dp)
                .testTag("theme_mode_toggle_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDark) "Switch to Light Mode" else "Switch to Dark Mode",
                    tint = if (isDark) VdaaGold else VdaaAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isDark) "Light" else "Dark",
                    style = MaterialTheme.typography.labelMedium,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
