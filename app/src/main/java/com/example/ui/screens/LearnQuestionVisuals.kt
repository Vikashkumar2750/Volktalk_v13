package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.learn.LearnQuestion
import com.example.data.learn.LearnQuestionTiming
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun containsDevanagari(text: String): Boolean =
    text.any { it in '\u0900'..'\u097F' }

fun mcqPromptStyle(text: String): TextStyle {
    val isHindi = containsDevanagari(text)
    return TextStyle(
        fontSize = 17.sp,
        lineHeight = if (isHindi) 27.sp else 24.sp,
        letterSpacing = if (isHindi) 0.2.sp else 0.1.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Start
    )
}

fun mcqOptionStyle(text: String): TextStyle {
    val isHindi = containsDevanagari(text)
    return TextStyle(
        fontSize = 14.5.sp,
        lineHeight = if (isHindi) 23.sp else 20.sp,
        letterSpacing = if (isHindi) 0.15.sp else 0.08.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Start
    )
}

fun mcqExplanationStyle(text: String): TextStyle {
    val isHindi = containsDevanagari(text)
    return TextStyle(
        fontSize = 13.5.sp,
        lineHeight = if (isHindi) 22.sp else 19.sp,
        letterSpacing = if (isHindi) 0.12.sp else 0.06.sp,
        fontWeight = FontWeight.Normal,
        textAlign = TextAlign.Start
    )
}

private enum class VisualMotif {
    ORBIT_SPACE,
    SCIENCE_ATOM,
    ECONOMY_CHART,
    ENVIRONMENT_LEAF,
    HISTORY_PILLAR,
    TECH_NODES,
    GK_COMPASS,
    SANATAN_MANDALA,
    GRAMMAR_FLOW,
    VOCAB_BRIDGE,
    SYNONYM_WAVE,
    ANTONYM_CONTRAST
}

private data class QuestionVisualSpec(
    val motif: VisualMotif,
    val primary: Color,
    val secondary: Color,
    val icon: ImageVector,
    val categoryLabel: String,
    val subTopicChip: String,
    val languageLabel: String
)

private fun resolveVisualSpec(question: LearnQuestion): QuestionVisualSpec {
    val cat = question.category.lowercase()
    val blob = "${question.prompt} ${question.explanation}".lowercase()

    return when (cat) {
        "sanatan" -> {
            val chip = when {
                "गीता" in blob || "कृष्ण" in blob || "अर्जुन" in blob -> "श्रीमद्भगवद्गीता"
                "उपनिषद" in blob || "कठोपनिषद" in blob || "मुण्डक" in blob -> "उपनिषद"
                "योग" in blob || "पतंजलि" in blob || "प्राणायाम" in blob -> "योग सूत्र"
                "रामायण" in blob || "राम" in blob || "हनुमान" in blob -> "रामायण"
                "महाभारत" in blob || "भीष्म" in blob || "विदुर" in blob -> "महाभारत"
                "वेद" in blob || "ऋग्वेद" in blob -> "वैदिक ज्ञान"
                else -> "सनातन विवेक"
            }
            QuestionVisualSpec(
                motif = VisualMotif.SANATAN_MANDALA,
                primary = VdaaGold,
                secondary = VdaaTeal,
                icon = Icons.Rounded.SelfImprovement,
                categoryLabel = "सनातन ज्ञान",
                subTopicChip = chip,
                languageLabel = "हिन्दी"
            )
        }
        "gk" -> when {
            listOf("सौर", "ग्रह", "चंद्र", "isro", "आकाशगंगा", "अंतरिक्ष", "सूर्य", "तारा", "उपग्रह").any { it in blob } ->
                QuestionVisualSpec(
                    motif = VisualMotif.ORBIT_SPACE,
                    primary = VdaaAccent,
                    secondary = VdaaTeal,
                    icon = Icons.Rounded.RocketLaunch,
                    categoryLabel = "सामान्य ज्ञान",
                    subTopicChip = "अंतरिक्ष एवं विज्ञान",
                    languageLabel = "हिन्दी"
                )
            listOf("कोशिका", "dna", "ऊर्जा", "विटामिन", "गैस", "लेंस", "परमाणु", "रक्त", "अम्ल", "ताप").any { it in blob } ->
                QuestionVisualSpec(
                    motif = VisualMotif.SCIENCE_ATOM,
                    primary = VdaaTeal,
                    secondary = VdaaAccent,
                    icon = Icons.Rounded.Biotech,
                    categoryLabel = "सामान्य ज्ञान",
                    subTopicChip = "विज्ञान एवं शोध",
                    languageLabel = "हिन्दी"
                )
            listOf("gdp", "ब्याज", "upi", "मुद्रास्फीति", "बैंक", "gst", "अर्थव्यवस्था", "कर", "निवेश", "रुपया").any { it in blob } ->
                QuestionVisualSpec(
                    motif = VisualMotif.ECONOMY_CHART,
                    primary = VdaaGold,
                    secondary = VdaaTeal,
                    icon = Icons.Rounded.AccountBalance,
                    categoryLabel = "सामान्य ज्ञान",
                    subTopicChip = "अर्थशास्त्र",
                    languageLabel = "हिन्दी"
                )
            listOf("वन", "वर्षा", "ओज़ोन", "पृथ्वी", "नदी", "झील", "जलवायु", "पर्यावरण", "समुद्र", "पर्वत").any { it in blob } ->
                QuestionVisualSpec(
                    motif = VisualMotif.ENVIRONMENT_LEAF,
                    primary = VdaaTeal,
                    secondary = VdaaGold,
                    icon = Icons.Rounded.Eco,
                    categoryLabel = "सामान्य ज्ञान",
                    subTopicChip = "भूगोल एवं पर्यावरण",
                    languageLabel = "हिन्दी"
                )
            listOf("संविधान", "संसद", "अशोक", "नालंदा", "हड़प्पा", "गांधी", "इतिहास", "मौर्य", "अधिकार", "न्यायालय").any { it in blob } ->
                QuestionVisualSpec(
                    motif = VisualMotif.HISTORY_PILLAR,
                    primary = VdaaGold,
                    secondary = VdaaAccent,
                    icon = Icons.Rounded.Gavel,
                    categoryLabel = "सामान्य ज्ञान",
                    subTopicChip = "इतिहास एवं संविधान",
                    languageLabel = "हिन्दी"
                )
            listOf("http", "url", "cpu", "ram", "api", "कंप्यूटर", "सॉफ़्टवेयर", "इंटरनेट", "डेटा", "एल्गोरिदम").any { it in blob } ->
                QuestionVisualSpec(
                    motif = VisualMotif.TECH_NODES,
                    primary = VdaaAccent,
                    secondary = VdaaGold,
                    icon = Icons.Rounded.Computer,
                    categoryLabel = "सामान्य ज्ञान",
                    subTopicChip = "तकनीक",
                    languageLabel = "हिन्दी"
                )
            else ->
                QuestionVisualSpec(
                    motif = VisualMotif.GK_COMPASS,
                    primary = VdaaTeal,
                    secondary = VdaaAccent,
                    icon = Icons.Rounded.Explore,
                    categoryLabel = "सामान्य ज्ञान",
                    subTopicChip = "तर्क एवं सामान्य बोध",
                    languageLabel = "हिन्दी"
                )
        }
        "grammar" -> QuestionVisualSpec(
            motif = VisualMotif.GRAMMAR_FLOW,
            primary = VdaaAccent,
            secondary = VdaaTeal,
            icon = Icons.Rounded.MenuBook,
            categoryLabel = "Grammar",
            subTopicChip = "S → V → O",
            languageLabel = "English"
        )
        "vocab" -> QuestionVisualSpec(
            motif = VisualMotif.VOCAB_BRIDGE,
            primary = VdaaAccent,
            secondary = VdaaGold,
            icon = Icons.Rounded.Translate,
            categoryLabel = "Vocabulary",
            subTopicChip = "EN ⇄ हिन्दी",
            languageLabel = "Bilingual"
        )
        "synonyms" -> QuestionVisualSpec(
            motif = VisualMotif.SYNONYM_WAVE,
            primary = VdaaTeal,
            secondary = VdaaAccent,
            icon = Icons.Rounded.SyncAlt,
            categoryLabel = "समानार्थी शब्द",
            subTopicChip = "≈ Synonym",
            languageLabel = "हिन्दी प्रश्न"
        )
        "antonyms" -> QuestionVisualSpec(
            motif = VisualMotif.ANTONYM_CONTRAST,
            primary = VdaaGold,
            secondary = VdaaTeal,
            icon = Icons.Rounded.CompareArrows,
            categoryLabel = "विलोम शब्द",
            subTopicChip = "⇄ Antonym",
            languageLabel = "हिन्दी प्रश्न"
        )
        else -> QuestionVisualSpec(
            motif = VisualMotif.GK_COMPASS,
            primary = VdaaAccent,
            secondary = VdaaTeal,
            icon = Icons.Rounded.Public,
            categoryLabel = "Practice",
            subTopicChip = question.questionType.replace("_", " "),
            languageLabel = if (containsDevanagari(question.prompt)) "हिन्दी" else "English"
        )
    }
}

@Composable
fun LearnQuestionVisualBanner(
    question: LearnQuestion,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val spec = remember(question.id, question.category, question.prompt) {
        resolveVisualSpec(question)
    }
    val recommendedSec = remember(question.category, question.level) {
        LearnQuestionTiming.secondsFor(question.category, question.level)
    }
    val bannerHeight = if (compact) 76.dp else 108.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(bannerHeight),
        shape = RoundedCornerShape(16.dp),
        color = VdaaMidnightDeep,
        border = BorderStroke(1.dp, spec.primary.copy(alpha = 0.35f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            spec.primary.copy(alpha = 0.22f),
                            VdaaSurfaceElevated.copy(alpha = 0.92f),
                            spec.secondary.copy(alpha = 0.16f)
                        )
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawVisualMotif(spec.motif, spec.primary, spec.secondary)
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = spec.primary.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, spec.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.size(if (compact) 42.dp else 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = spec.categoryLabel,
                            tint = spec.primary,
                            modifier = Modifier.size(if (compact) 22.dp else 26.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VisualMiniChip(
                            text = spec.categoryLabel,
                            color = spec.primary
                        )
                        VisualMiniChip(
                            text = spec.languageLabel,
                            color = spec.secondary
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = spec.subTopicChip,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!compact) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = question.level.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted,
                                maxLines = 1
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted
                            )
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = spec.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${recommendedSec}s timer",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = spec.primary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualMiniChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp
            ),
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun DrawScope.drawVisualMotif(
    motif: VisualMotif,
    primary: Color,
    secondary: Color
) {
    val w = size.width
    val h = size.height
    val rightCenter = Offset(w * 0.87f, h * 0.52f)
    val baseRadius = h * 0.42f

    when (motif) {
        VisualMotif.SANATAN_MANDALA -> {
            // Concentric glowing mandala + lotus petals + soft flame
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent),
                    center = rightCenter,
                    radius = baseRadius * 1.65f
                ),
                radius = baseRadius * 1.65f,
                center = rightCenter
            )
            drawCircle(primary.copy(alpha = 0.26f), baseRadius * 1.08f, rightCenter, style = Stroke(1.5f))
            drawCircle(secondary.copy(alpha = 0.26f), baseRadius * 0.72f, rightCenter, style = Stroke(1.3f))
            val petals = 8
            for (i in 0 until petals) {
                val angle = (i * 2.0 * PI) / petals
                val px = rightCenter.x + (cos(angle) * baseRadius * 0.84f).toFloat()
                val py = rightCenter.y + (sin(angle) * baseRadius * 0.84f).toFloat()
                drawCircle(primary.copy(alpha = 0.22f), baseRadius * 0.22f, Offset(px, py))
            }
            val flame = Path().apply {
                moveTo(rightCenter.x, rightCenter.y - baseRadius * 0.42f)
                quadraticTo(
                    rightCenter.x + baseRadius * 0.28f, rightCenter.y,
                    rightCenter.x, rightCenter.y + baseRadius * 0.34f
                )
                quadraticTo(
                    rightCenter.x - baseRadius * 0.28f, rightCenter.y,
                    rightCenter.x, rightCenter.y - baseRadius * 0.42f
                )
                close()
            }
            drawPath(flame, color = primary.copy(alpha = 0.48f))
        }

        VisualMotif.ORBIT_SPACE -> {
            drawOval(
                color = primary.copy(alpha = 0.35f),
                topLeft = Offset(rightCenter.x - baseRadius * 1.35f, rightCenter.y - baseRadius * 0.48f),
                size = Size(baseRadius * 2.7f, baseRadius * 0.96f),
                style = Stroke(width = 2f)
            )
            drawOval(
                color = secondary.copy(alpha = 0.26f),
                topLeft = Offset(rightCenter.x - baseRadius * 0.82f, rightCenter.y - baseRadius * 0.82f),
                size = Size(baseRadius * 1.64f, baseRadius * 1.64f),
                style = Stroke(width = 1.4f)
            )
            drawCircle(primary.copy(alpha = 0.35f), baseRadius * 0.34f, rightCenter)
            drawCircle(secondary.copy(alpha = 0.7f), 5.5f, Offset(rightCenter.x + baseRadius * 1.24f, rightCenter.y - 6f))
            drawCircle(primary.copy(alpha = 0.65f), 3.8f, Offset(rightCenter.x - baseRadius * 0.72f, rightCenter.y - baseRadius * 0.62f))
        }

        VisualMotif.SCIENCE_ATOM -> {
            for (offsetY in listOf(-0.42f, 0.42f)) {
                drawOval(
                    color = primary.copy(alpha = 0.32f),
                    topLeft = Offset(rightCenter.x - baseRadius * 1.15f, rightCenter.y - baseRadius * (0.48f + offsetY * 0.2f)),
                    size = Size(baseRadius * 2.3f, baseRadius * 0.78f),
                    style = Stroke(width = 1.6f)
                )
            }
            drawCircle(secondary.copy(alpha = 0.32f), baseRadius * 0.82f, rightCenter, style = Stroke(1.5f))
            drawCircle(primary.copy(alpha = 0.55f), baseRadius * 0.24f, rightCenter)
            drawCircle(secondary.copy(alpha = 0.8f), 5f, Offset(rightCenter.x + baseRadius * 0.82f, rightCenter.y))
        }

        VisualMotif.ECONOMY_CHART -> {
            val barW = 14f
            val baseX = rightCenter.x - 42f
            val bottomY = h * 0.80f
            val heights = listOf(0.28f, 0.44f, 0.38f, 0.64f, 0.78f)
            heights.forEachIndexed { idx, frac ->
                val bh = h * frac * 0.7f
                drawRect(
                    color = (if (idx == heights.lastIndex) primary else secondary).copy(alpha = 0.25f + idx * 0.08f),
                    topLeft = Offset(baseX + idx * 20f, bottomY - bh),
                    size = Size(barW, bh)
                )
            }
            val trend = Path().apply {
                heights.forEachIndexed { idx, frac ->
                    val x = baseX + idx * 20f + barW / 2f
                    val y = bottomY - h * frac * 0.7f - 6f
                    if (idx == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(trend, color = primary.copy(alpha = 0.65f), style = Stroke(2.2f, cap = StrokeCap.Round))
        }

        VisualMotif.ENVIRONMENT_LEAF -> {
            val leaf = Path().apply {
                moveTo(rightCenter.x - baseRadius * 0.8f, rightCenter.y + baseRadius * 0.55f)
                quadraticTo(
                    rightCenter.x - baseRadius * 0.2f, rightCenter.y - baseRadius * 0.95f,
                    rightCenter.x + baseRadius * 0.9f, rightCenter.y - baseRadius * 0.5f
                )
                quadraticTo(
                    rightCenter.x + baseRadius * 0.65f, rightCenter.y + baseRadius * 0.72f,
                    rightCenter.x - baseRadius * 0.8f, rightCenter.y + baseRadius * 0.55f
                )
                close()
            }
            drawPath(leaf, color = primary.copy(alpha = 0.26f))
            drawLine(
                color = secondary.copy(alpha = 0.52f),
                start = Offset(rightCenter.x - baseRadius * 0.65f, rightCenter.y + baseRadius * 0.48f),
                end = Offset(rightCenter.x + baseRadius * 0.72f, rightCenter.y - baseRadius * 0.36f),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round
            )
            drawCircle(secondary.copy(alpha = 0.2f), baseRadius * 1.15f, rightCenter, style = Stroke(1.2f))
        }

        VisualMotif.HISTORY_PILLAR -> {
            val baseX = rightCenter.x - 42f
            val topY = h * 0.26f
            val bottomY = h * 0.80f
            drawLine(primary.copy(alpha = 0.48f), Offset(baseX - 8f, topY), Offset(baseX + 86f, topY), 4f)
            drawLine(primary.copy(alpha = 0.48f), Offset(baseX - 10f, bottomY), Offset(baseX + 88f, bottomY), 4f)
            for (i in 0..3) {
                val x = baseX + i * 24f
                drawRect(
                    color = secondary.copy(alpha = 0.26f),
                    topLeft = Offset(x, topY + 6f),
                    size = Size(10f, bottomY - topY - 12f)
                )
            }
        }

        VisualMotif.TECH_NODES -> {
            val pts = listOf(
                Offset(rightCenter.x - 42f, h * 0.30f),
                Offset(rightCenter.x - 10f, h * 0.66f),
                Offset(rightCenter.x + 22f, h * 0.28f),
                Offset(rightCenter.x + 48f, h * 0.62f)
            )
            for (i in 0 until pts.size - 1) {
                drawLine(primary.copy(alpha = 0.38f), pts[i], pts[i + 1], 2f)
            }
            pts.forEachIndexed { idx, p ->
                drawCircle((if (idx % 2 == 0) primary else secondary).copy(alpha = 0.48f), 7f, p)
                drawCircle(primary.copy(alpha = 0.16f), 14f, p)
            }
        }

        VisualMotif.GK_COMPASS -> {
            drawCircle(primary.copy(alpha = 0.28f), baseRadius * 1.0f, rightCenter, style = Stroke(1.8f))
            drawCircle(secondary.copy(alpha = 0.22f), baseRadius * 0.62f, rightCenter, style = Stroke(1.3f))
            drawLine(
                primary.copy(alpha = 0.42f),
                Offset(rightCenter.x - baseRadius, rightCenter.y),
                Offset(rightCenter.x + baseRadius, rightCenter.y),
                1.5f
            )
            drawLine(
                secondary.copy(alpha = 0.42f),
                Offset(rightCenter.x, rightCenter.y - baseRadius),
                Offset(rightCenter.x, rightCenter.y + baseRadius),
                1.5f
            )
            drawCircle(primary.copy(alpha = 0.55f), 6f, rightCenter)
        }

        VisualMotif.GRAMMAR_FLOW -> {
            val blockY = h * 0.40f
            val blockH = h * 0.28f
            val x1 = w * 0.72f
            val x2 = w * 0.81f
            val x3 = w * 0.90f
            listOf(x1 to primary, x2 to secondary, x3 to primary).forEachIndexed { idx, (bx, c) ->
                drawRoundRect(
                    color = c.copy(alpha = 0.28f),
                    topLeft = Offset(bx, blockY),
                    size = Size(24f, blockH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                )
                if (idx < 2) {
                    drawLine(
                        color = secondary.copy(alpha = 0.5f),
                        start = Offset(bx + 24f, blockY + blockH / 2f),
                        end = Offset(bx + 36f, blockY + blockH / 2f),
                        strokeWidth = 2f
                    )
                }
            }
        }

        VisualMotif.VOCAB_BRIDGE -> {
            val p1 = Offset(w * 0.74f, h * 0.56f)
            val p2 = Offset(w * 0.93f, h * 0.56f)
            val arch = Path().apply {
                moveTo(p1.x, p1.y)
                quadraticTo((p1.x + p2.x) / 2f, h * 0.10f, p2.x, p2.y)
            }
            drawPath(arch, color = primary.copy(alpha = 0.42f), style = Stroke(2.4f, cap = StrokeCap.Round))
            drawCircle(primary.copy(alpha = 0.55f), 8f, p1)
            drawCircle(secondary.copy(alpha = 0.55f), 8f, p2)
            drawLine(secondary.copy(alpha = 0.35f), p1, p2, 1.5f)
        }

        VisualMotif.SYNONYM_WAVE -> {
            for (dy in listOf(-12f, 0f, 12f)) {
                val wave = Path().apply {
                    val startX = w * 0.70f
                    moveTo(startX, rightCenter.y + dy)
                    quadraticTo(startX + 26f, rightCenter.y + dy - 14f, startX + 52f, rightCenter.y + dy)
                    quadraticTo(startX + 78f, rightCenter.y + dy + 14f, startX + 104f, rightCenter.y + dy)
                }
                drawPath(
                    wave,
                    color = (if (dy == 0f) primary else secondary).copy(alpha = if (dy == 0f) 0.55f else 0.28f),
                    style = Stroke(2.2f, cap = StrokeCap.Round)
                )
            }
        }

        VisualMotif.ANTONYM_CONTRAST -> {
            val left = Offset(rightCenter.x - baseRadius * 0.56f, rightCenter.y)
            val right = Offset(rightCenter.x + baseRadius * 0.56f, rightCenter.y)
            drawCircle(primary.copy(alpha = 0.34f), baseRadius * 0.62f, left)
            drawCircle(secondary.copy(alpha = 0.34f), baseRadius * 0.62f, right)
            drawCircle(primary.copy(alpha = 0.52f), baseRadius * 0.62f, left, style = Stroke(1.5f))
            drawCircle(secondary.copy(alpha = 0.52f), baseRadius * 0.62f, right, style = Stroke(1.5f))
        }
    }
}
