package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.learn.LearnDetailTarget
import com.example.data.learn.LearnDistributionEngine
import com.example.data.learn.LearnQuestion
import com.example.data.learn.LearnTestDefinition
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.viewmodel.LearnUiState
import com.example.ui.viewmodel.LearnViewModel

/**
 * Full-screen Learn destination opened whenever a user taps the "Learn" button on any card.
 * Layout:
 * 1) Collapsed-by-default visually rich Accordion Description Card with arrow toggle.
 * 2) Section progress bar + segmented toggle between:
 *      - Tests (10 Qs each, marks Completed when all 10 answered & submitted)
 *      - All Q&As (350+ paginated MCQs with instant answer checking & explanations)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnTopicDetailScreen(
    target: LearnDetailTarget,
    state: LearnUiState,
    viewModel: LearnViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meta = remember(target) { detailHeaderMeta(target) }
    val categoryQuestions = remember(meta.category, state.library.questions) {
        LearnDistributionEngine.questionsForCategory(meta.category, state.library.questions)
    }
    val fixedTests = remember(meta.category, state.library.questions) {
        LearnDistributionEngine.buildCategoryTests(meta.category, state.library.questions)
    }
    val completedSet = state.profile.completedTestIds.toSet()
    val completedTestCount = remember(fixedTests, completedSet) {
        fixedTests.count { it.id in completedSet }
    }

    var modeTab by remember(target) { mutableIntStateOf(0) } // 0 = Tests (10 Qs), 1 = All Q&As
    var visibleQCount by remember(target) { mutableIntStateOf(25) }
    var visibleTestCount by remember(target) { mutableIntStateOf(20) }
    val pickedAnswers = remember(target) { mutableStateMapOf<String, Int>() }

    val isTopicMarkedDone = when (target) {
        is LearnDetailTarget.VocabWord -> target.word.id in state.profile.learnedWordIds
        is LearnDetailTarget.GrammarChapter -> target.lesson.id in state.profile.completedGrammarIds
        is LearnDetailTarget.IntellectualEssay -> target.topic.id in state.profile.completedIntellectualIds
        is LearnDetailTarget.SanatanStudy -> target.lesson.id in state.profile.completedSanatanIds
        else -> false
    }

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VdaaMidnight,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VdaaMidnightDeep,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("learn_detail_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = meta.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = meta.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (target is LearnDetailTarget.VocabWord) {
                        val bookmarked = target.word.id in state.profile.bookmarkedIds
                        IconButton(
                            onClick = { viewModel.toggleBookmark(target.word.id) },
                            modifier = Modifier.testTag("learn_detail_bookmark_btn")
                        ) {
                            Icon(
                                imageVector = if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (bookmarked) "Remove bookmark" else "Bookmark word",
                                tint = if (bookmarked) VdaaGold else VdaaTextMuted
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Collapsed-by-default rich description accordion card
            item {
                CollapsibleDescriptionCard(
                    target = target,
                    accentColor = meta.accent,
                    icon = meta.icon,
                    eyebrow = meta.eyebrow,
                    heading = meta.heading,
                    summaryHint = meta.summaryHint
                )
            }

            // 2. Progress & Topic status summary card
            item {
                val progress = if (fixedTests.isNotEmpty()) {
                    completedTestCount.toFloat() / fixedTests.size.toFloat()
                } else 0f
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VdaaSurface,
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$completedTestCount / ${fixedTests.size} Tests Completed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${categoryQuestions.size} verified option-type Q&As in this section",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextMuted
                                )
                            }
                            if (isTopicMarkedDone) {
                                BadgePill("Completed ✓", VdaaTeal)
                            } else if (target is LearnDetailTarget.VocabWord ||
                                target is LearnDetailTarget.GrammarChapter ||
                                target is LearnDetailTarget.IntellectualEssay ||
                                target is LearnDetailTarget.SanatanStudy
                            ) {
                                TextButton(
                                    onClick = {
                                        when (target) {
                                            is LearnDetailTarget.VocabWord -> viewModel.markWordLearned(target.word.id)
                                            is LearnDetailTarget.GrammarChapter -> viewModel.completeGrammarLesson(target.lesson.id)
                                            is LearnDetailTarget.IntellectualEssay -> viewModel.completeIntellectualTopic(target.topic.id)
                                            is LearnDetailTarget.SanatanStudy -> viewModel.completeSanatanLesson(target.lesson.id)
                                            else -> Unit
                                        }
                                    },
                                    modifier = Modifier.testTag("learn_detail_save_progress_btn")
                                ) {
                                    Text("Mark Studied")
                                }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = meta.accent,
                            trackColor = VdaaSurfaceElevated
                        )
                    }
                }
            }

            // 3. Segmented toggle: Tests (10 Qs each) | All Q&As (350+)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = modeTab == 0,
                        onClick = { modeTab = 0 },
                        leadingIcon = {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        label = {
                            Text(
                                "Tests (${fixedTests.size} × 10 Qs)",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("learn_detail_mode_tests")
                    )
                    FilterChip(
                        selected = modeTab == 1,
                        onClick = { modeTab = 1 },
                        leadingIcon = {
                            Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        label = {
                            Text(
                                "All Q&As (${categoryQuestions.size})",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("learn_detail_mode_all_q")
                    )
                }
            }

            if (modeTab == 0) {
                val shownTests = fixedTests.take(visibleTestCount)
                items(shownTests, key = { it.id }) { testDef ->
                    FixedTestRowCard(
                        testDef = testDef,
                        isCompleted = testDef.id in completedSet,
                        lastScore = state.profile.testScores[testDef.id],
                        accentColor = meta.accent,
                        onStart = { viewModel.startFixedTest(testDef) }
                    )
                }
                if (visibleTestCount < fixedTests.size) {
                    item {
                        val remaining = fixedTests.size - visibleTestCount
                        OutlinedButton(
                            onClick = { visibleTestCount += 25 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("learn_detail_load_more_tests_btn")
                        ) {
                            Text("Show More Tests ($remaining remaining)")
                        }
                    }
                }
            } else {
                val shownQuestions = categoryQuestions.take(visibleQCount)
                item {
                    Text(
                        text = "Showing ${shownQuestions.size} of ${categoryQuestions.size} option-type questions",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextMuted
                    )
                }
                items(shownQuestions, key = { it.id }) { question ->
                    InteractiveMcqCard(
                        question = question,
                        selectedIndex = pickedAnswers[question.id] ?: -1,
                        onPick = { idx -> pickedAnswers[question.id] = idx },
                        onReset = { pickedAnswers.remove(question.id) }
                    )
                }
                if (visibleQCount < categoryQuestions.size) {
                    item {
                        val remaining = categoryQuestions.size - visibleQCount
                        Button(
                            onClick = { visibleQCount += 25 },
                            colors = ButtonDefaults.buttonColors(containerColor = meta.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("learn_detail_load_more_q_btn")
                        ) {
                            Text("+ Show 25 More Q&As ($remaining left)")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun FixedTestRowCard(
    testDef: LearnTestDefinition,
    isCompleted: Boolean,
    lastScore: Int?,
    accentColor: Color,
    onStart: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCompleted) VdaaTeal.copy(alpha = 0.55f) else VdaaOutline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onStart)
            .testTag("learn_fixed_test_${testDef.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isCompleted) VdaaTeal.copy(alpha = 0.16f) else accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Completed",
                            tint = VdaaTeal,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = testDef.testNumber.toString().padStart(2, '0'),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = testDef.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isCompleted && lastScore != null) {
                        "Completed · Score $lastScore/${testDef.questions.size}"
                    } else {
                        testDef.subtitle
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCompleted) VdaaTeal else VdaaTextMuted
                )
            }
            if (isCompleted) {
                BadgePill("Completed ✓", VdaaTeal)
            } else {
                Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("learn_start_fixed_${testDef.id}")
                ) {
                    Text("Start")
                }
            }
        }
    }
}

@Composable
private fun InteractiveMcqCard(
    question: LearnQuestion,
    selectedIndex: Int,
    onPick: (Int) -> Unit,
    onReset: () -> Unit
) {
    val answered = selectedIndex >= 0
    val isCorrect = selectedIndex == question.correctOptionIndex

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !answered -> VdaaOutline.copy(alpha = 0.35f)
                isCorrect -> VdaaTeal.copy(alpha = 0.65f)
                else -> VdaaError.copy(alpha = 0.6f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("learn_mcq_${question.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BadgePill(question.level.replaceFirstChar { it.uppercase() }, VdaaAccent)
                Text(
                    text = question.questionType.replace("_", " "),
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaTextMuted
                )
            }
            Text(
                text = question.prompt,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                fontWeight = FontWeight.SemiBold
            )
            question.options.forEachIndexed { idx, optText ->
                val isPicked = selectedIndex == idx
                val isRight = answered && idx == question.correctOptionIndex
                val isWrong = answered && isPicked && idx != question.correctOptionIndex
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
                    shape = RoundedCornerShape(12.dp),
                    color = bg,
                    border = BorderStroke(1.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !answered) { onPick(idx) }
                        .testTag("learn_mcq_${question.id}_opt_$idx")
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCorrect) "Correct! ✓" else "Answer: ${('A' + question.correctOptionIndex)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isCorrect) VdaaTeal else VdaaGold
                    )
                    TextButton(onClick = onReset) {
                        Text("Try again")
                    }
                }
                if (question.explanation.isNotBlank()) {
                    Text(
                        text = question.explanation,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
