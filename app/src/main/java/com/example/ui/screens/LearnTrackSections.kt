package com.example.ui.screens

import com.example.ui.components.vdaaFieldColors
import com.example.ui.components.vdaaChipColors
import androidx.compose.material3.FilledTonalButton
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
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = VdaaAccent)
                        Text(
                            text = "${state.library.vocabWords.size} words · ${vocabTests.size} tests",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Try to remember the Hindi meaning first, then tap to check it.",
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
                        Text("Open word tests ($completedVocabTests of ${vocabTests.size} done)")
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                colors = vdaaFieldColors(),
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    visibleCount = 40
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search words or meanings") },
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
                        shape = VdaaCorners.pill,
                        border = null,
                        colors = vdaaChipColors(),
                        selected = levelFilter == null,
                        onClick = { levelFilter = null; visibleCount = 40 },
                        label = { Text("All (${state.library.vocabWords.size})") }
                    )
                }
                items(LearnLevel.entries) { lvl ->
                    val count = state.library.vocabWords.count { it.level.equals(lvl.wire, ignoreCase = true) }
                    FilterChip(
                        shape = VdaaCorners.pill,
                        border = null,
                        colors = vdaaChipColors(),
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
                FilledTonalButton(
                    onClick = { visibleCount += 40 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("learn_vocab_load_more_btn")
                ) {
                    Text("Show 40 more ($left left)")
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
                badge = "$synQCount questions",
                title = "Synonyms",
                description = "Words with the same meaning. Read the guide, then take ${synTests.size} short tests.",
                completed = synDone,
                total = synTests.size,
                accent = VdaaAccent,
                testTag = "learn_open_synonyms_track_btn",
                onLearn = { viewModel.openLearnDetail(LearnDetailTarget.SynonymsTrack) }
            )
        }
        item {
            TrackHeroCard(
                badge = "$antQCount questions",
                title = "Antonyms",
                description = "Words with the opposite meaning. Read the guide, then take ${antTests.size} short tests.",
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
            Triple("grammar", "Grammar tests", VdaaAccent to LearnDetailTarget.GrammarChapter(
                state.library.grammarLessons.firstOrNull() ?: com.example.data.learn.LearnGrammarLesson(topic = "Grammar")
            )),
            Triple("vocab", "Word tests", VdaaAccent to LearnDetailTarget.VocabTrack),
            Triple("gk", "Ideas tests", VdaaAccent to LearnDetailTarget.IntellectualEssay(
                state.library.intellectualTopics.firstOrNull() ?: com.example.data.learn.LearnIntellectualTopic(title = "Ideas")
            )),
            Triple("sanatan", "Sanatan wisdom tests", VdaaGold to LearnDetailTarget.SanatanStudy(
                state.library.sanatanLessons.firstOrNull() ?: com.example.data.learn.LearnSanatanLesson(title = "Sanatan wisdom")
            )),
            Triple("synonyms", "Synonym tests", VdaaAccent to LearnDetailTarget.SynonymsTrack),
            Triple("antonyms", "Antonym tests", VdaaGold to LearnDetailTarget.AntonymsTrack)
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
                    Text("Your progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnMetricPill("Words", "${state.profile.learnedWordIds.size}", VdaaAccent, Modifier.weight(1f))
                        LearnMetricPill("Grammar", "${state.profile.completedGrammarIds.size}", VdaaAccent, Modifier.weight(1f))
                        LearnMetricPill("Tests", "${state.profile.completedTestIds.size}", VdaaGold, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnMetricPill(
                            "Time",
                            LearnQuestionTiming.formatDuration(state.profile.totalStudySeconds.toInt()),
                            VdaaAccent,
                            Modifier.weight(1f)
                        )
                        LearnMetricPill("Accuracy", "${state.profile.overallAccuracyPercent}%", VdaaGold, Modifier.weight(1f))
                        LearnMetricPill("Questions", "${state.profile.totalQuestionsAnswered}", VdaaAccent, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnMetricPill("Intellectual", "${state.profile.completedIntellectualIds.size}", VdaaAccent, Modifier.weight(1f))
                        LearnMetricPill("Sanatan", "${state.profile.completedSanatanIds.size}", VdaaGold, Modifier.weight(1f))
                        LearnMetricPill("Average", "${state.profile.averageScorePercent}%", VdaaAccent, Modifier.weight(1f))
                    }

                    val catRows = listOf(
                        Triple("vocab", "Vocabulary", VdaaAccent),
                        Triple("grammar", "Grammar", VdaaAccent),
                        Triple("gk", "Ideas (हिन्दी)", VdaaAccent),
                        Triple("sanatan", "Sanatan (हिन्दी)", VdaaGold),
                        Triple("synonyms", "Synonyms (हिन्दी)", VdaaAccent),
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
                                        text = if (attempted > 0) "$acc% ($attempted)" else "Not started",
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
                text = "Tests by subject",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        items(tracks, key = { it.category }) { t ->
            TrackHeroCard(
                badge = "${t.completed} of ${t.total} done",
                title = t.label,
                description = "${t.qCount} questions in short tests of 10.",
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
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, tint = VdaaAccent)
                        Text("Weekly word test", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Questions about the words you learned this week.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextMuted
                    )
                    Button(
                        onClick = viewModel::startWeeklyVocabTest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("learn_start_vocab_test_btn")
                    ) {
                        Text("Start weekly test")
                    }
                }
            }
        }

        if (state.testHistory.isNotEmpty()) {
            item {
                Text("Recent tests", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
        color = VdaaSurfaceElevated
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted, maxLines = 1)
        }
    }
}
