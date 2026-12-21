package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TypingStatus
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.PI
import kotlin.math.sin

/**
 * Compact, subtle animated typing indicator shown right above chat input docks
 * in both Voice Rooms and Private Inbox conversations.
 */
@Composable
fun TypingIndicatorBar(
    typingUsers: List<TypingStatus>,
    accentColor: Color = VdaaTeal,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = typingUsers.isNotEmpty(),
        enter = fadeIn(tween(180)) + expandVertically(tween(180)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(160)),
        modifier = modifier
    ) {
        val names = typingUsers
            .map { it.displayName.trim().ifBlank { "Someone" } }
            .distinct()
        val typingLabel = when (names.size) {
            0 -> ""
            1 -> "${names[0]} is typing..."
            2 -> "${names[0]} & ${names[1]} are typing..."
            else -> "${names[0]}, ${names[1]} & ${names.size - 2} more are typing..."
        }
        val transition = rememberInfiniteTransition(label = "typing_dots_wave")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 960, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "typing_phase"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 3.dp)
                .testTag("typing_indicator_bar"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = VdaaSurface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(3) { index ->
                            val offset = index * 0.9f
                            val wave = ((sin((phase - offset).toDouble()) + 1.0) / 2.0).toFloat()
                            val dotColor = if (index == 1) VdaaAccent else accentColor
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .graphicsLayer {
                                        translationY = -wave * 3.5f
                                        alpha = 0.45f + (wave * 0.55f)
                                    }
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = typingLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontStyle = FontStyle.Italic
                        ),
                        color = VdaaTextSecondary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("typing_indicator_text")
                    )
                }
            }
        }
    }
}
