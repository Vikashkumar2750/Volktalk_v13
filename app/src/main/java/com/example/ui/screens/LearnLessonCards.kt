package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.sp
import com.example.data.learn.LearnGrammarLesson
import com.example.data.learn.LearnIntellectualTopic
import com.example.data.learn.LearnSanatanLesson
import com.example.data.learn.LearnVocabWord
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted

@Composable
internal fun StructuredParagraphs(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    lineHeightSp: Int = 21
) {
    val paragraphs = remember(text) {
        text.split(Regex("\\n\\s*\\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        paragraphs.forEach { para ->
            Text(
                text = para,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = lineHeightSp.sp),
                color = color
            )
        }
    }
}

@Composable
internal fun SectionBlockHeader(
    title: String,
    color: Color = VdaaAccent
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = color
    )
}

@Composable
internal fun InlineMiniQuiz(
    questionKey: String,
    prompt: String,
    options: List<String>,
    correctOptionIndex: Int,
    explanation: String,
    label: String = "Quick Check"
) {
    if (prompt.isBlank() || options.size < 2) return
    var selectedIdx by remember(questionKey) { mutableIntStateOf(-1) }
    val answered = selectedIdx >= 0
    val isCorrect = selectedIdx == correctOptionIndex

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VdaaMidnightDeep,
        border = BorderStroke(
            1.dp,
            when {
                !answered -> VdaaOutline.copy(alpha = 0.35f)
                isCorrect -> VdaaTeal.copy(alpha = 0.55f)
                else -> VdaaError.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.Quiz,
                    contentDescription = null,
                    tint = VdaaAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = VdaaAccent
                )
            }
            Text(
                text = prompt,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            options.forEachIndexed { idx, optText ->
                val isPicked = selectedIdx == idx
                val isRight = answered && idx == correctOptionIndex
                val isWrong = answered && isPicked && idx != correctOptionIndex
                val border = when {
                    isRight -> VdaaTeal
                    isWrong -> VdaaError
                    isPicked -> VdaaAccent
                    else -> VdaaOutline.copy(alpha = 0.35f)
                }
                val bg = when {
                    isRight -> VdaaTeal.copy(alpha = 0.16f)
                    isWrong -> VdaaError.copy(alpha = 0.16f)
                    else -> VdaaSurfaceElevated
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bg,
                    border = BorderStroke(1.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !answered) { selectedIdx = idx }
                        .testTag("learn_mini_quiz_${questionKey}_opt_$idx")
                ) {
                    Text(
                        text = "${('A' + idx)}. $optText",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (answered) {
                Text(
                    text = if (isCorrect) "Correct!" else "Not quite — correct answer is ${('A' + correctOptionIndex)}.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isCorrect) VdaaTeal else VdaaGold
                )
                if (explanation.isNotBlank()) {
                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { selectedIdx = -1 },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Try again")
                }
            }
        }
    }
}

@Composable
internal fun VocabWordCard(
    word: LearnVocabWord,
    isLearned: Boolean,
    isBookmarked: Boolean,
    onLearn: () -> Unit,
    onToggleBookmark: () -> Unit,
    isRevisionBadge: Boolean = false
) {
    var revealHindi by remember(word.id) { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, if (isLearned) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLearn)
            .testTag("learn_vocab_card_${word.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = word.word,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (isRevisionBadge) {
                            BadgePill("Revision", VdaaGold)
                        } else {
                            BadgePill(word.partOfSpeech, VdaaAccent)
                        }
                    }
                    Text(
                        text = buildString {
                            if (word.pronunciation.isNotBlank()) append("/${word.pronunciation}/ · ")
                            append(word.level.replaceFirstChar { it.uppercase() })
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextMuted
                    )
                }
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("learn_bookmark_${word.id}")
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark word",
                        tint = if (isBookmarked) VdaaGold else VdaaTextMuted
                    )
                }
            }

            Text(
                text = word.englishMeaning,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Hindi meaning is strictly hidden behind the Reveal Hindi button.
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VdaaSurfaceElevated,
                border = BorderStroke(0.6.dp, if (revealHindi) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (revealHindi) "हिन्दी: ${word.hindiMeaning}" else "हिन्दी: Hidden for active recall",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (revealHindi) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (revealHindi) VdaaTeal else VdaaTextMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedButton(
                        onClick = { revealHindi = !revealHindi },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("learn_reveal_hindi_${word.id}")
                    ) {
                        Icon(
                            imageVector = if (revealHindi) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (revealHindi) "Hide" else "Reveal Hindi", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLearned) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = VdaaTeal, modifier = Modifier.size(18.dp))
                        Text("Learned ✓", style = MaterialTheme.typography.labelMedium, color = VdaaTeal, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "${word.examples.size} examples · Quiz inside",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextMuted
                    )
                }
                Button(
                    onClick = onLearn,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                    modifier = Modifier.testTag("learn_open_vocab_${word.id}")
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Learn")
                }
            }
        }
    }
}

@Composable
internal fun GrammarLessonCard(
    lesson: LearnGrammarLesson,
    isCompleted: Boolean,
    onLearn: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, if (isCompleted) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLearn)
            .testTag("learn_grammar_card_${lesson.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                BadgePill("Ch.${lesson.chapterOrder} · ${lesson.level.replaceFirstChar { it.uppercase() }}", VdaaAccent)
                if (isCompleted) BadgePill("Completed ✓", VdaaTeal)
            }
            Text(lesson.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = lesson.englishExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${lesson.rules.size} rules · ${lesson.examples.size} examples · 700 MCQs",
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaAccent,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onLearn,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                    modifier = Modifier.testTag("learn_open_grammar_${lesson.id}")
                ) {
                    Text("Learn")
                }
            }
        }
    }
}

@Composable
internal fun IntellectualTopicCard(
    topic: LearnIntellectualTopic,
    isCompleted: Boolean,
    onLearn: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, if (isCompleted) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLearn)
            .testTag("learn_intel_card_${topic.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BadgePill(topic.topicCategory, VdaaTeal)
                    BadgePill(topic.level.replaceFirstChar { it.uppercase() }, VdaaAccent)
                }
                if (isCompleted) BadgePill("Completed ✓", VdaaTeal)
            }
            Text(topic.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = topic.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${topic.facts.size} facts · 360 MCQs / 36 tests",
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaTeal,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onLearn,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep),
                    modifier = Modifier.testTag("learn_open_intel_${topic.id}")
                ) {
                    Text("Learn", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun SanatanLessonCard(
    lesson: LearnSanatanLesson,
    isCompleted: Boolean,
    onLearn: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, if (isCompleted) VdaaTeal.copy(alpha = 0.5f) else VdaaGold.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLearn)
            .testTag("learn_sanatan_card_${lesson.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                BadgePill("${lesson.sourceScripture} · ${lesson.reference}", VdaaGold)
                if (isCompleted) BadgePill("Completed ✓", VdaaTeal) else if (lesson.verified) BadgePill("Verified", VdaaTeal)
            }
            Text(lesson.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = lesson.originalSanskrit.ifBlank { lesson.englishExplanation },
                style = MaterialTheme.typography.bodySmall,
                color = if (lesson.originalSanskrit.isNotBlank()) VdaaGold else VdaaTextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${lesson.takeaways.size} takeaways · 360 MCQs / 36 tests",
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaGold,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onLearn,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaGold, contentColor = VdaaMidnightDeep),
                    modifier = Modifier.testTag("learn_open_sanatan_${lesson.id}")
                ) {
                    Text("Learn", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun BadgePill(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.15f)) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
internal fun PreviewHighlightCard(
    badge: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    onLearn: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLearn)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BadgePill(badge, accentColor)
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onLearn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = if (accentColor == VdaaAccent) Color.White else VdaaMidnightDeep
                    )
                ) {
                    Text("Learn", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
