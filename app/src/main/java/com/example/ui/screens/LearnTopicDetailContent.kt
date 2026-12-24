package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.learn.LearnDetailTarget
import com.example.data.learn.LearnEmbeddedQuestion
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
internal fun CollapsibleDescriptionCard(
    target: LearnDetailTarget,
    accentColor: Color,
    icon: ImageVector,
    eyebrow: String,
    heading: String,
    summaryHint: String,
    modifier: Modifier = Modifier
) {
    // Collapsed by default so the user sees the clean arrow accordion first.
    var expanded by remember(target) { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) accentColor.copy(alpha = 0.55f) else accentColor.copy(alpha = 0.28f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("learn_detail_accordion_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                accentColor.copy(alpha = 0.16f),
                                VdaaSurface
                            )
                        )
                    )
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("learn_detail_accordion_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.18f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = eyebrow,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (expanded) "Tap arrow to collapse lesson" else summaryHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextMuted
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (expanded) "Collapse description" else "Expand description",
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))
                    when (target) {
                        is LearnDetailTarget.GrammarChapter -> GrammarTeacherDescriptionBody(target.lesson)
                        is LearnDetailTarget.IntellectualEssay -> IntellectualEssayDescriptionBody(target.topic)
                        is LearnDetailTarget.SanatanStudy -> SanatanStudyDescriptionBody(target.lesson)
                        is LearnDetailTarget.VocabWord -> VocabWordDescriptionBody(target.word)
                        LearnDetailTarget.VocabTrack -> VocabTrackGuideBody()
                        LearnDetailTarget.SynonymsTrack -> SynonymsTrackGuideBody()
                        LearnDetailTarget.AntonymsTrack -> AntonymsTrackGuideBody()
                    }
                }
            }
        }
    }
}

@Composable
private fun GrammarTeacherDescriptionBody(lesson: LearnGrammarLesson) {
    var showAnswer by remember(lesson.id) { mutableStateOf(false) }

    TeacherStepBadge(step = "Step 1", title = "Concept Overview (English)", color = VdaaAccent)
    StructuredParagraphs(lesson.englishExplanation, lineHeightSp = 22)

    if (lesson.hindiExplanation.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaSurfaceElevated,
            border = BorderStroke(0.5.dp, VdaaTeal.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TeacherStepBadge(step = "Step 2", title = "हिन्दी में समझें", color = VdaaTeal)
                StructuredParagraphs(lesson.hindiExplanation, color = VdaaTeal, lineHeightSp = 22)
            }
        }
    }

    if (lesson.rules.isNotEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaMidnightDeep,
            border = BorderStroke(0.8.dp, VdaaAccent.copy(alpha = 0.38f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TeacherStepBadge(step = "Step 3", title = "Formulas & Classroom Rules", color = VdaaAccent)
                lesson.rules.forEachIndexed { idx, rule ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        BadgePill("${idx + 1}", VdaaAccent)
                        Text(
                            text = rule,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (lesson.examples.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TeacherStepBadge(step = "Step 4", title = "Worked Bilingual Examples (${lesson.examples.size})", color = VdaaTeal)
            lesson.examples.forEachIndexed { idx, ex ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VdaaSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${idx + 1}. $ex",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (lesson.commonMistakes.isNotEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaGold.copy(alpha = 0.1f),
            border = BorderStroke(0.6.dp, VdaaGold.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = VdaaGold, modifier = Modifier.size(18.dp))
                    TeacherStepBadge(step = "Step 5", title = "Common Mistakes & Teacher Tip", color = VdaaGold)
                }
                lesson.commonMistakes.forEach { mistake ->
                    Text(
                        text = "• $mistake",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                        color = VdaaGold
                    )
                }
            }
        }
    }

    if (lesson.dailyApplications.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = VdaaTeal, modifier = Modifier.size(18.dp))
                TeacherStepBadge(step = "Step 6", title = "Daily Speaking & Writing Uses", color = VdaaTeal)
            }
            lesson.dailyApplications.forEach { useCase ->
                Text(
                    text = "• $useCase",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (lesson.exercisePrompt.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaMidnightDeep,
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TeacherStepBadge(step = "Step 7", title = "Guided Practice Drill", color = VdaaAccent)
                Text(
                    text = lesson.exercisePrompt,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    fontWeight = FontWeight.SemiBold
                )
                if (showAnswer) {
                    HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))
                    Text(
                        text = lesson.exerciseAnswer,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                        color = VdaaTeal
                    )
                }
                TextButton(
                    onClick = { showAnswer = !showAnswer },
                    modifier = Modifier.testTag("learn_grammar_drill_toggle_${lesson.id}")
                ) {
                    Text(if (showAnswer) "Hide Answer" else "Reveal Step-by-Step Answer")
                }
            }
        }
    }
}

@Composable
private fun IntellectualEssayDescriptionBody(topic: LearnIntellectualTopic) {
    TeacherStepBadge(step = "Deep Study", title = topic.topicCategory, color = VdaaTeal)
    StructuredParagraphs(topic.explanation, lineHeightSp = 22)

    if (topic.facts.isNotEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaMidnightDeep,
            border = BorderStroke(0.6.dp, VdaaTeal.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionBlockHeader("Verified Key Facts (${topic.facts.size})", VdaaTeal)
                topic.facts.forEachIndexed { idx, fact ->
                    Text(
                        text = "${idx + 1}. $fact",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp)
                    )
                }
            }
        }
    }

    if (topic.practicalApplication.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaSurfaceElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionBlockHeader("Practical Playbook", VdaaAccent)
                StructuredParagraphs(
                    topic.practicalApplication,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeightSp = 20
                )
            }
        }
    }

    topic.questions.forEachIndexed { qIdx, q: LearnEmbeddedQuestion ->
        InlineMiniQuiz(
            questionKey = "detail_intel_${topic.id}_$qIdx",
            prompt = q.prompt,
            options = q.options,
            correctOptionIndex = q.correctOptionIndex,
            explanation = q.explanation,
            label = "Comprehension Check ${qIdx + 1}/${topic.questions.size}"
        )
    }

    if (topic.sourceReference.isNotBlank()) {
        Text(
            text = "Sources: ${topic.sourceReference}",
            style = MaterialTheme.typography.labelSmall,
            color = VdaaTextMuted,
            fontStyle = FontStyle.Italic
        )
    }
}

@Composable
private fun SanatanStudyDescriptionBody(lesson: LearnSanatanLesson) {
    if (lesson.originalSanskrit.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaGold.copy(alpha = 0.12f),
            border = BorderStroke(0.8.dp, VdaaGold.copy(alpha = 0.48f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionBlockHeader("मूल श्लोक / सूत्र", VdaaGold)
                Text(
                    text = lesson.originalSanskrit,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }

    if (lesson.hindiMeaning.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaSurfaceElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionBlockHeader("पदार्थ व भावार्थ (हिन्दी)", VdaaTeal)
                StructuredParagraphs(lesson.hindiMeaning, color = VdaaTeal, lineHeightSp = 22)
            }
        }
    }

    SectionBlockHeader("Context & Deep Meaning", VdaaAccent)
    StructuredParagraphs(lesson.englishExplanation, lineHeightSp = 22)

    if (lesson.commentaryNote.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaMidnightDeep,
            border = BorderStroke(0.6.dp, VdaaGold.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionBlockHeader("Traditional & Modern Commentary", VdaaGold)
                StructuredParagraphs(
                    lesson.commentaryNote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeightSp = 20
                )
            }
        }
    }

    if (lesson.takeaways.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionBlockHeader("Key Takeaways (${lesson.takeaways.size})", VdaaAccent)
            lesson.takeaways.forEachIndexed { idx, take ->
                Text(
                    text = "${idx + 1}. $take",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp)
                )
            }
        }
    }

    if (lesson.practicalApplication.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaSurfaceElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionBlockHeader("Daily Practice / Modern Application", VdaaTeal)
                StructuredParagraphs(
                    lesson.practicalApplication,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeightSp = 20
                )
            }
        }
    }

    lesson.questions.forEachIndexed { qIdx, q: LearnEmbeddedQuestion ->
        InlineMiniQuiz(
            questionKey = "detail_sanatan_${lesson.id}_$qIdx",
            prompt = q.prompt,
            options = q.options,
            correctOptionIndex = q.correctOptionIndex,
            explanation = q.explanation,
            label = "Reflection Check ${qIdx + 1}/${lesson.questions.size}"
        )
    }

    if (lesson.sourceEdition.isNotBlank()) {
        Text(
            text = "Verified Edition: ${lesson.sourceEdition}",
            style = MaterialTheme.typography.labelSmall,
            color = VdaaTextMuted,
            fontStyle = FontStyle.Italic
        )
    }
}

@Composable
private fun VocabWordDescriptionBody(word: LearnVocabWord) {
    var revealHindi by remember(word.id) { mutableStateOf(false) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        BadgePill(word.partOfSpeech.replaceFirstChar { it.uppercase() }, VdaaAccent)
        BadgePill(word.level.replaceFirstChar { it.uppercase() }, VdaaGold)
        if (word.pronunciation.isNotBlank()) {
            Text(
                text = "/${word.pronunciation}/",
                style = MaterialTheme.typography.labelMedium,
                color = VdaaTextMuted
            )
        }
    }

    Text(
        text = word.englishMeaning,
        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
        fontWeight = FontWeight.Medium
    )

    // Hindi meaning stays hidden until explicitly revealed.
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = VdaaSurfaceElevated,
        border = BorderStroke(0.6.dp, VdaaTeal.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("हिन्दी अर्थ", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                Text(
                    text = if (revealHindi) word.hindiMeaning else "Tap button to recall meaning first",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (revealHindi) FontWeight.Bold else FontWeight.Normal,
                    color = if (revealHindi) VdaaTeal else VdaaTextMuted
                )
            }
            OutlinedButton(
                onClick = { revealHindi = !revealHindi },
                modifier = Modifier.testTag("learn_detail_reveal_hindi_${word.id}")
            ) {
                Icon(
                    imageVector = if (revealHindi) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text(if (revealHindi) "Hide" else "Reveal Hindi")
            }
        }
    }

    if (word.examples.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionBlockHeader("Real-Life Examples", VdaaAccent)
            word.examples.forEachIndexed { idx, ex ->
                Text(
                    text = "${idx + 1}. $ex",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (word.synonyms.isNotEmpty() || word.antonyms.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (word.synonyms.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VdaaTeal.copy(alpha = 0.1f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionBlockHeader("Synonyms", VdaaTeal)
                        Text(word.synonyms.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = VdaaTeal)
                    }
                }
            }
            if (word.antonyms.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VdaaError.copy(alpha = 0.1f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionBlockHeader("Antonyms", VdaaError)
                        Text(word.antonyms.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = VdaaError)
                    }
                }
            }
        }
    }

    if (word.commonMistake.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = VdaaGold.copy(alpha = 0.12f),
            border = BorderStroke(0.5.dp, VdaaGold.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = VdaaGold, modifier = Modifier.size(18.dp))
                Text(
                    text = "Common mistake: ${word.commonMistake}",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaGold
                )
            }
        }
    }

    if (word.practiceQuestion.isNotBlank() && word.practiceOptions.size >= 2) {
        InlineMiniQuiz(
            questionKey = "detail_vocab_${word.id}",
            prompt = word.practiceQuestion,
            options = word.practiceOptions,
            correctOptionIndex = word.correctOptionIndex,
            explanation = word.practiceExplanation,
            label = "Word Check"
        )
    }
}

@Composable
private fun VocabTrackGuideBody() {
    TeacherStepBadge(step = "Mastery Plan", title = "How to Master 1,000 Bilingual Words", color = VdaaAccent)
    StructuredParagraphs(
        "Active recall builds stronger memory than passive reading. For every word card, read the English word and say its Hindi meaning aloud before tapping Reveal Hindi.\n\nWork through the 100 structured 10-question vocabulary tests below in order. Each test blends meaning matching, Hindi-to-English recall, word-to-Hindi checks, and real-sentence usage so you can speak confidently in daily life, interviews, and exams.",
        lineHeightSp = 21
    )
    GuidePairCard(
        title = "Daily 10-Word Formula",
        accent = VdaaTeal,
        bullets = listOf(
            "1. Recall first — keep Hindi hidden for 3 seconds before revealing.",
            "2. Speak 1 original sentence using the word aloud.",
            "3. Complete one 10-question Vocab Test every day (100 tests total).",
            "4. Review wrong answers immediately using the explanation notes."
        )
    )
}

@Composable
private fun SynonymsTrackGuideBody() {
    TeacherStepBadge(step = "Word Power", title = "How to Choose True Synonyms", color = VdaaTeal)
    StructuredParagraphs(
        "A true synonym shares the same core meaning AND the same part of speech (verb with verb, adjective with adjective, noun with noun). Two words may sit in the same topic without being interchangeable in a sentence.\n\nAlways check tone (formal vs casual), intensity (big vs enormous), and collocation (we say 'make a mistake', not 'create a mistake'). Use the 35 tests (350 MCQs) below to sharpen precision.",
        lineHeightSp = 21
    )
    GuidePairCard(
        title = "Quick Synonym Pairs",
        accent = VdaaTeal,
        bullets = listOf(
            "Abundant ≈ Plentiful (adjective — more than enough)",
            "Commence ≈ Begin / Start (verb — formal vs everyday)",
            "Candid ≈ Frank / Honest (adjective — open & direct)",
            "Resilient ≈ Tough / Adaptable (adjective — bounces back)"
        )
    )
}

@Composable
private fun AntonymsTrackGuideBody() {
    TeacherStepBadge(step = "Contrast Drill", title = "Spotting Exact Antonyms & Prefixes", color = VdaaGold)
    StructuredParagraphs(
        "Antonyms sharpen vocabulary fast because learning one word teaches its mirror opposite at the same time. Watch negative English prefixes closely — they flip meaning predictably when attached to the right root.\n\nAlways verify that the opposite matches the exact part of speech and context. Practice all 35 Antonym tests (350 MCQs) below to lock in contrast pairs.",
        lineHeightSp = 21
    )
    GuidePairCard(
        title = "Common Negative Prefixes",
        accent = VdaaGold,
        bullets = listOf(
            "un- : happy → unhappy, certain → uncertain, fair → unfair",
            "in- / im- : visible → invisible, possible → impossible, polite → impolite",
            "il- / ir- : legal → illegal, regular → irregular, rational → irrational",
            "dis- : agree → disagree, honest → dishonest, appear → disappear"
        )
    )
}

@Composable
private fun TeacherStepBadge(step: String, title: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BadgePill(step, color)
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun GuidePairCard(title: String, accent: Color, bullets: List<String>) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VdaaMidnightDeep,
        border = BorderStroke(0.6.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionBlockHeader(title, accent)
            bullets.forEach { item ->
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

internal fun detailHeaderMeta(target: LearnDetailTarget): QuadMeta = when (target) {
    is LearnDetailTarget.VocabWord -> QuadMeta(
        category = "vocab",
        title = target.word.word,
        subtitle = "Vocabulary · ${target.word.level.replaceFirstChar { it.uppercase() }}",
        eyebrow = "WORD LESSON & ACTIVE RECALL",
        heading = "Meaning, Hindi Reveal, Examples & Quiz",
        summaryHint = "Tap arrow to open pronunciation, examples & Reveal Hindi",
        accent = VdaaAccent,
        icon = Icons.Rounded.Translate
    )
    LearnDetailTarget.VocabTrack -> QuadMeta(
        category = "vocab",
        title = "Vocabulary Mastery (1,000 Words)",
        subtitle = "100 Tests · 10 Qs each · Bilingual",
        eyebrow = "STRUCTURED VOCABULARY GUIDE",
        heading = "Active Recall Method for 1,000 Words",
        summaryHint = "Tap arrow to read the step-by-step study method",
        accent = VdaaAccent,
        icon = Icons.Rounded.Translate
    )
    is LearnDetailTarget.GrammarChapter -> QuadMeta(
        category = "grammar",
        title = target.lesson.topic,
        subtitle = "Grammar Ch.${target.lesson.chapterOrder} · ${target.lesson.level.replaceFirstChar { it.uppercase() }}",
        eyebrow = "ENGLISH TEACHER LESSON GUIDE",
        heading = "Rules, Hindi Explanation, Examples & Drill",
        summaryHint = "Tap arrow to read full teacher explanation & formulas",
        accent = VdaaAccent,
        icon = Icons.Rounded.MenuBook
    )
    is LearnDetailTarget.IntellectualEssay -> QuadMeta(
        category = "gk",
        title = target.topic.title,
        subtitle = "Intellectual · ${target.topic.topicCategory}",
        eyebrow = "RESEARCHED DEEP ESSAY",
        heading = "Full Article, Verified Facts & Playbook",
        summaryHint = "Tap arrow to expand complete essay & sources",
        accent = VdaaTeal,
        icon = Icons.Rounded.Psychology
    )
    is LearnDetailTarget.SanatanStudy -> QuadMeta(
        category = "sanatan",
        title = target.lesson.title,
        subtitle = "${target.lesson.sourceScripture} · ${target.lesson.reference}",
        eyebrow = "VERIFIED SCRIPTURE STUDY",
        heading = "मूल श्लोक, हिन्दी भावार्थ & Commentary",
        summaryHint = "Tap arrow to expand verse, Hindi meaning & takeaways",
        accent = VdaaGold,
        icon = Icons.Rounded.AutoStories
    )
    LearnDetailTarget.SynonymsTrack -> QuadMeta(
        category = "synonyms",
        title = "Synonyms Practice (350+ Q&As)",
        subtitle = "35 Tests · 10 Qs each · Same POS",
        eyebrow = "SYNONYMS MASTERY GUIDE",
        heading = "Tone, Context & Exact Word Matching",
        summaryHint = "Tap arrow to read how to spot true synonyms",
        accent = VdaaTeal,
        icon = Icons.Rounded.CompareArrows
    )
    LearnDetailTarget.AntonymsTrack -> QuadMeta(
        category = "antonyms",
        title = "Antonyms Practice (350+ Q&As)",
        subtitle = "35 Tests · 10 Qs each · Opposite Pairs",
        eyebrow = "ANTONYMS MASTERY GUIDE",
        heading = "Negative Prefixes & Contrast Pairs",
        summaryHint = "Tap arrow to read prefix rules & opposite strategies",
        accent = VdaaGold,
        icon = Icons.Rounded.CompareArrows
    )
}

internal data class QuadMeta(
    val category: String,
    val title: String,
    val subtitle: String,
    val eyebrow: String,
    val heading: String,
    val summaryHint: String,
    val accent: Color,
    val icon: ImageVector
)
