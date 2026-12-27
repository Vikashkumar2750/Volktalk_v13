package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.learn.LearnDetailTarget
import com.example.data.learn.LearnDistributionEngine
import com.example.data.learn.LearnLevel
import com.example.data.learn.LearnQuestionTiming
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.viewmodel.LearnUiState
import com.example.ui.viewmodel.LearnViewModel

@Composable
internal fun VocabLibrarySection(
    viewModel: LearnViewModel,
    state: LearnUiState
) {
    var searchQuery by remember { mutableStateOf("") }
    var levelFilter by remember { mutableStateOf<String?>(null) }
    var visibleCount by remember { mutableIntStateOf(40) }

    val filtered = remember(state.library.vocabWords, searchQuery, levelFilter) {
        val q = searchQuery.trim().lowercase()
        state.library.vocabWords.filter { w ->
            val matchLevel = levelFilter == null || w.level.equals(levelFilter, ignoreCase = true)
            val matchQuery = q.isEmpty() ||
                w.word.lowercase().contains(q) ||
                w.englishMeaning.lowercase().contains(q)
            matchLevel && matchQuery
        }
    }
    val vocabTests = remember(state.library.questions) {
        LearnDistributionEngine.buildCategoryTests("vocab", state.library.questions)
    }
    val completedVocabTests = remember(vocabTests, state.profile.completedTestIds) {
        val done = state.profile.completedTestIds.toSet()
        vocabTests.count { it.id in done }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = VdaaCorners.large,
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(VdaaAccent.copy(alpha = 0.16f), VdaaTeal.copy(alpha = 0.08f))
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = VdaaAccent)
                        Text(
                            text = "${state.library.vocabWords.size} Bilingual Words · ${vocabTests.size} Tests",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Hindi meanings stay hidden behind Reveal Hindi for active recall. Open the full 100-test bank (10 words per test) or tap Learn on any word.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextMuted
                    )
                    Button(
                        onClick = { viewModel.openLearnDetail(LearnDetailTarget.VocabTrack) },
                        colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("learn_open_vocab_track_btn")
                    ) {
                        Text("Learn & Open ${vocabTests.size} Vocab Tests ($completedVocabTests/${vocabTests.size} Done)")
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    visibleCount = 40
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search 1,000 English words or meanings...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("learn_vocab_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = levelFilter == null,
                        onClick = { levelFilter = null; visibleCount = 40 },
                        label = { Text("All (${state.library.vocabWords.size})") }
                    )
                }
                items(LearnLevel.entries) { lvl ->
                    val count = state.library.vocabWords.count { it.level.equals(lvl.wire, ignoreCase = true) }
                    FilterChip(
                        selected = levelFilter == lvl.wire,
                        onClick = { levelFilter = lvl.wire; visibleCount = 40 },
                        label = { Text("${lvl.label} ($count)") }
                    )
                }
            }
        }

        val shown = filtered.take(visibleCount)
        items(shown, key = { it.id }) { word ->
            VocabWordCard(
                word = word,
                isLearned = word.id in state.profile.learnedWordIds,
                isBookmarked = word.id in state.profile.bookmarkedIds,
                onLearn = { viewModel.openLearnDetail(LearnDetailTarget.VocabWord(word)) },
                onToggleBookmark = { viewModel.toggleBookmark(word.id) }
            )
        }

        if (visibleCount < filtered.size) {
            item {
                val left = filtered.size - visibleCount
                OutlinedButton(
                    onClick = { visibleCount += 40 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("learn_vocab_load_more_btn")
                ) {
                    Text("Load 40 More Words ($left remaining)")
                }
            }
        }
    }
}

@Composable
internal fun SynAntSection(
    viewModel: LearnViewModel,
    state: LearnUiState
) {
    val doneSet = state.profile.completedTestIds.toSet()
    val synTests = remember(state.library.questions) {
        LearnDistributionEngine.buildCategoryTests("synonyms", state.library.questions)
    }
    val antTests = remember(state.library.questions) {
        LearnDistributionEngine.buildCategoryTests("antonyms", state.library.questions)
    }
    val synDone = remember(synTests, doneSet) { synTests.count { it.id in doneSet } }
    val antDone = remember(antTests, doneSet) { antTests.count { it.id in doneSet } }
    val synQCount = remember(state.library.questions) {
        LearnDistributionEngine.questionsForCategory("synonyms", state.library.questions).size
    }
    val antQCount = remember(state.library.questions) {
        LearnDistributionEngine.questionsForCategory("antonyms", state.library.questions).size
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TrackHeroCard(
                badge = "SYNONYMS BANK · $synQCount MCQs",
                title = "Synonyms Mastery (${synTests.size} Tests × 10 Qs)",
                description = "Open the collapsed teacher guide on tone, context, and part-of-speech matching, then practice $synQCount option-type synonym questions.",
                completed = synDone,
                total = synTests.size,
                accent = VdaaTeal,
                testTag = "learn_open_synonyms_track_btn",
                onLearn = { viewModel.openLearnDetail(LearnDetailTarget.SynonymsTrack) }
            )
        }
        item {
            TrackHeroCard(
                badge = "ANTONYMS BANK · $antQCount MCQs",
                title = "Antonyms Mastery (${antTests.size} Tests × 10 Qs)",
                description = "Learn negative prefix rules (un-, in-, im-, il-, ir-, dis-) inside the collapsible lesson, then complete all ${antTests.size} contrast tests.",
                completed = antDone,
                total = antTests.size,
                accent = VdaaGold,
                testTag = "learn_open_antonyms_track_btn",
                onLearn = { viewModel.openLearnDetail(LearnDetailTarget.AntonymsTrack) }
            )
        }
    }
}

@Composable
internal fun TestsAndProgressSection(
    viewModel: LearnViewModel,
    state: LearnUiState
) {
    val doneSet = state.profile.completedTestIds.toSet()
    val tracks = remember(state.library.questions, doneSet) {
        listOf(
            Triple("grammar", "Grammar Tests", VdaaAccent to LearnDetailTarget.GrammarChapter(
                state.library.grammarLessons.firstOrNull() ?: com.example.data.learn.LearnGrammarLesson(topic = "Grammar Academy")
            )),
            Triple("vocab", "Vocabulary Tests", VdaaAccent to LearnDetailTarget.VocabTrack),
            Triple("gk", "Intellectual Tests", VdaaTeal to LearnDetailTarget.IntellectualEssay(
                state.library.intellectualTopics.firstOrNull() ?: com.example.data.learn.LearnIntellectualTopic(title = "Intellectual Wisdom")
            )),
            Triple("sanatan", "Sanatan Wisdom Tests", VdaaGold to LearnDetailTarget.SanatanStudy(
                state.library.sanatanLessons.firstOrNull() ?: com.example.data.learn.LearnSanatanLesson(title = "Sanatan Wisdom")
            )),
            Triple("synonyms", "Synonyms Tests", VdaaTeal to LearnDetailTarget.SynonymsTrack),
            Triple("antonyms", "Antonyms Tests", VdaaGold to LearnDetailTarget.AntonymsTrack)
        ).map { (cat, label, pair) ->
            val defs = LearnDistributionEngine.buildCategoryTests(cat, state.library.questions)
            val qCount = defs.sumOf { it.questions.size }
            val completed = defs.count { it.id in doneSet }
            TrackSummary(cat, label, completed, defs.size, qCount, pair.first, pair.second)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = VdaaCorners.large,
                colors = CardDefaults.cardColors(containerColor = VdaaSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Auto-Tracked Learning Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnMetricPill("Words", "${state.profile.learnedWordIds.size}", VdaaAccent, Modifier.weight(1f))
                        LearnMetricPill("Grammar", "${state.profile.completedGrammarIds.size}", VdaaTeal, Modifier.weight(1f))
                        LearnMetricPill("Tests Done", "${state.profile.completedTestIds.size}", VdaaGold, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnMetricPill(
                            "Study Time",
                            LearnQuestionTiming.formatDuration(state.profile.totalStudySeconds.toInt()),
                            VdaaTeal,
                            Modifier.weight(1f)
                        )
                        LearnMetricPill("Accuracy", "${state.profile.overallAccuracyPercent}%", VdaaGold, Modifier.weight(1f))
                        LearnMetricPill("Qs Answered", "${state.profile.totalQuestionsAnswered}", VdaaAccent, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnMetricPill("Intellectual", "${state.profile.completedIntellectualIds.size}", VdaaTeal, Modifier.weight(1f))
                        LearnMetricPill("Sanatan", "${state.profile.completedSanatanIds.size}", VdaaGold, Modifier.weight(1f))
                        LearnMetricPill("Avg Score", "${state.profile.averageScorePercent}%", VdaaAccent, Modifier.weight(1f))
                    }

                    val catRows = listOf(
                        Triple("vocab", "Vocabulary", VdaaAccent),
                        Triple("grammar", "Grammar", VdaaAccent),
                        Triple("gk", "Intellectual (हिन्दी)", VdaaTeal),
                        Triple("sanatan", "Sanatan (हिन्दी)", VdaaGold),
                        Triple("synonyms", "Synonyms (हिन्दी)", VdaaTeal),
                        Triple("antonyms", "Antonyms (हिन्दी)", VdaaGold)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        catRows.forEach { (key, label, color) ->
                            val attempted = state.profile.categoryAttempted[key] ?: 0
                            val acc = state.profile.accuracyFor(key)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                                    Text(
                                        text = if (attempted > 0) "$acc% ($attempted Qs)" else "Not started",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (attempted > 0) color else VdaaTextMuted
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { if (attempted > 0) acc / 100f else 0f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = color,
                                    trackColor = VdaaSurfaceElevated
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Structured 10-Question Test Banks",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        items(tracks, key = { it.category }) { t ->
            TrackHeroCard(
                badge = "${t.qCount} MCQs · ${t.total} TESTS",
                title = "${t.label} (${t.completed}/${t.total} Completed)",
                description = "Tap Learn to open the collapsible guide, browse all ${t.qCount} Q&As, or take 10-question tests.",
                completed = t.completed,
                total = t.total,
                accent = t.color,
                testTag = "learn_tests_track_${t.category}",
                onLearn = { viewModel.openLearnDetail(t.target) }
            )
        }

        item {
            Card(
                shape = VdaaCorners.large,
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, tint = VdaaAccent)
                        Text("Weekly Vocabulary Test", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Built from approved database questions matching your assigned words.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextMuted
                    )
                    Button(
                        onClick = viewModel::startWeeklyVocabTest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("learn_start_vocab_test_btn")
                    ) {
                        Text("Start Weekly Vocabulary Test")
                    }
                }
            }
        }

        if (state.testHistory.isNotEmpty()) {
            item {
                Text("Recent Test History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(state.testHistory.take(10), key = { it.id }) { attempt ->
                Surface(shape = VdaaCorners.medium, color = VdaaSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attempt.testType.replace("_", " ").replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${attempt.completedAtIso} · ${attempt.weekKey}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted
                            )
                        }
                        Text(
                            text = "${attempt.score}/${attempt.totalQuestions} (${attempt.percentage}%)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (attempt.percentage >= LearnQuestionTiming.PASSING_PERCENT) VdaaTeal else VdaaGold
                        )
                    }
                }
            }
        }
    }
}

private data class TrackSummary(
    val category: String,
    val label: String,
    val completed: Int,
    val total: Int,
    val qCount: Int,
    val color: Color,
    val target: LearnDetailTarget
)

@Composable
private fun TrackHeroCard(
    badge: String,
    title: String,
    description: String,
    completed: Int,
    total: Int,
    accent: Color,
    testTag: String,
    onLearn: () -> Unit
) {
    val progress = if (total > 0) completed.toFloat() / total.toFloat() else 0f
    Card(
        shape = VdaaCorners.large,
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLearn)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BadgePill(badge, accent)
                Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = VdaaTextMuted)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = VdaaSurfaceElevated
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$completed / $total tests completed",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                Button(
                    onClick = onLearn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = if (accent == VdaaAccent) VdaaOnAccent else VdaaMidnightDeep
                    )
                ) {
                    Text("Learn", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun LearnMetricPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = VdaaCorners.medium,
        color = color.copy(alpha = 0.14f)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted, maxLines = 1)
        }
    }
}
