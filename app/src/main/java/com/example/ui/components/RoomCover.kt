package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.ui.theme.VdaaInk

private data class VoiceRingPalette(val ground: Color, val ring: Color)

/** Grounds are dark enough for white text; rings are the same hue, lighter. */
private val voiceRingPalettes = listOf(
    VoiceRingPalette(Color(0xFF7A2E42), Color(0xFFF2A285)),
    VoiceRingPalette(Color(0xFF1F4A66), Color(0xFF8CC5E4)),
    VoiceRingPalette(Color(0xFF5A4310), Color(0xFFE0BF6A)),
    VoiceRingPalette(Color(0xFF3F2F74), Color(0xFFB9A8F5)),
    VoiceRingPalette(Color(0xFF6B2A5C), Color(0xFFEBA3D3))
)

private const val VOICE_RING_COUNT = 5

/**
 * Voktalk's own cover art: rings spreading from a voice. The same [seed] always gives the same
 * colours, so a room keeps its look everywhere it appears.
 *
 * [centerX], [centerY] and [reach] are fractions of the width, height and shorter side.
 * [lowerFade] keeps text over the lower half readable.
 */
@Composable
fun VoiceRingCover(
    seed: String,
    modifier: Modifier = Modifier,
    centerX: Float = 0.92f,
    centerY: Float = 0.15f,
    reach: Float = 0.7f,
    lowerFade: Float = 0.8f
) {
    val palette = voiceRingPalettes[Math.floorMod(seed.hashCode(), voiceRingPalettes.size)]
    Box(
        modifier = modifier
            .clipToBounds()
            .background(palette.ground)
            .drawBehind {
                val center = Offset(size.width * centerX, size.height * centerY)
                val step = size.minDimension * reach / VOICE_RING_COUNT
                val stroke = Stroke(width = step * 0.36f)
                repeat(VOICE_RING_COUNT) { ring ->
                    drawCircle(
                        color = palette.ring.copy(alpha = 0.95f - ring * 0.13f),
                        radius = step * (ring + 0.7f),
                        center = center,
                        style = stroke
                    )
                }
                // Quieten the rings behind text along the lower edge
                drawRect(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        0.75f to palette.ground.copy(alpha = lowerFade)
                    )
                )
            }
    )
}

/** Large room cover: the host's chosen artwork when there is one, otherwise the voice rings. */
@Composable
fun RoomCover(
    themeId: String?,
    seed: String,
    modifier: Modifier = Modifier
) {
    val artwork = RoomThemeCatalog.resolve(themeId).drawableRes
    if (artwork == null) {
        VoiceRingCover(seed = seed, modifier = modifier)
        return
    }
    Box(modifier = modifier.clipToBounds()) {
        Image(
            painter = painterResource(id = artwork),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to VdaaInk.copy(alpha = 0.20f),
                        1.0f to VdaaInk.copy(alpha = 0.86f)
                    )
                )
        )
    }
}
