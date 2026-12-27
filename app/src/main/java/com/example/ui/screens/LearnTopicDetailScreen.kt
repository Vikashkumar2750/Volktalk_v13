package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.learn.LearnQuestionTiming
import com.example.data.learn.LearnTestDefinition
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.vdaaReadableOn
import com.example.ui.viewmodel.LearnUiState
import com.example.ui.viewmodel.LearnViewModel
import kotlinx.coroutines.delay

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
    val failedSet = state.profile.failedTestIds.toSet()
    val completedTestCount = remember(fixedTests, completedSet) {
        fixedTests.count { it.id in completedSet }
    }

    var modeTab by remember(target) { mutableIntStateOf(0) } // 0 = Tests (10 Qs), 1 = All Q&As
    var visibleQCount by remember(target) { mutableIntStateOf(25) }
    var visibleTestCount by remember(target) { mutableIntStateOf(20) }
    val pickedAnswers = remember(target) { mutableStateMapOf<String, Int>() }

    val trackIdentity = remember(target) {
        when (target) {
            is LearnDetailTarget.VocabWord -> Triple("vocab", target.word.id, LearnQuestionTiming.WORD_AUTO_COMPLETE_SEC)
            is LearnDetailTarget.GrammarChapter -> Triple("grammar", target.lesson.id, LearnQuestionTiming.LESSON_AUTO_COMPLETE_SEC)
            is LearnDetailTarget.IntellectualEssay -> Triple("intellectual", target.topic.id, LearnQuestionTiming.LESSON_AUTO_COMPLETE_SEC)
            is LearnDetailTarget.SanatanStudy -> Triple("sanatan", target.lesson.id, LearnQuestionTiming.LESSON_AUTO_COMPLETE_SEC)
            LearnDetailTarget.VocabTrack -> Triple("vocab", "", 0)
            LearnDetailTarget.SynonymsTrack -> Triple("synonyms", "", 0)
            LearnDetailTarget.AntonymsTrack -> Triple("antonyms", "", 0)
        }
    }
    var elapsedStudySec by remember(target) { mutableIntStateOf(0) }

    val isTopicMarkedDone = when (target) {
        is LearnDetailTarget.VocabWord -> target.word.id in state.profile.learnedWordIds
        is LearnDetailTarget.GrammarChapter -> target.lesson.id in state.profile.completedGrammarIds
        is LearnDetailTarget.IntellectualEssay -> target.topic.id in state.profile.completedIntellectualIds
        is LearnDetailTarget.SanatanStudy -> target.lesson.id in state.profile.completedSanatanIds
        else -> false
    }

    LaunchedEffect(target) {
        viewModel.recordStudyHeartbeat(
            itemType = trackIdentity.first,
            itemId = trackIdentity.second,
            title = meta.title,
            categoryLabel = meta.eyebrow,
            deltaSeconds = 0,
            autoComplete = false
        )
        while (true) {
            delay(1_000L)
            elapsedStudySec += 1
            val shouldAutoComplete = trackIdentity.third > 0 && elapsedStudySec >= trackIdentity.third
            viewModel.recordStudyHeartbeat(
                itemType = trackIdentity.first,
                itemId = trackIdentity.second,
                title = meta.title,
                categoryLabel = meta.eyebrow,
                deltaSeconds = 1,
                autoComplete = shouldAutoComplete
            )
        }
    }

    DisposableEffect(target) {
        onDispose {
            viewModel.recordStudyHeartbeat(
                itemType = trackIdentity.first,
                itemId = trackIdentity.second,
                title = meta.title,
                categoryLabel = meta.eyebrow,
                deltaSeconds = 0,
                autoComplete = false,
                forcePersist = true
            )
        }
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
                    shape = VdaaCorners.large,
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
                                BadgePill("Auto-saved ✓", VdaaTeal)
                            } else {
                                Surface(
                                    shape = VdaaCorners.pill,
                                    color = meta.accent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, meta.accent.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Timer,
                                            contentDescription = "Auto-tracking active",
                                            tint = meta.accent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (trackIdentity.third > 0) {
                                                "Auto-tracking • ${elapsedStudySec.coerceAtMost(trackIdentity.third)}/${trackIdentity.third}s"
                                            } else {
                                                "Auto-tracking • ${LearnQuestionTiming.formatDuration(elapsedStudySec)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            color = meta.accent
                                        )
                                    }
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
                        isFailed = testDef.id in failedSet,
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
                        onPick = { idx ->
                            pickedAnswers[question.id] = idx
                            viewModel.recordPracticeAnswer(question, idx)
                        },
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
    isFailed: Boolean,
    lastScore: Int?,
    accentColor: Color,
    onStart: () -> Unit
) {
    val badgeColor = when {
        isCompleted -> VdaaTeal
        isFailed -> VdaaGold
        else -> accentColor
    }
    Card(
        shape = VdaaCorners.large,
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isCompleted -> VdaaTeal.copy(alpha = 0.55f)
                isFailed -> VdaaGold.copy(alpha = 0.55f)
                else -> VdaaOutline.copy(alpha = 0.35f)
            }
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
                shape = VdaaCorners.medium,
                color = badgeColor.copy(alpha = 0.16f),
                modifier = Modifier.size(44.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    when {
                        isCompleted -> Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Passed",
                            tint = VdaaTeal,
                            modifier = Modifier.size(22.dp)
                        )
                        isFailed -> Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Retry test",
                            tint = VdaaGold,
                            modifier = Modifier.size(22.dp)
                        )
                        else -> Text(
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
                    text = when {
                        isCompleted && lastScore != null -> "Passed ✓ · $lastScore/${testDef.questions.size} · ~${LearnQuestionTiming.formatDuration(testDef.estimatedSeconds)}"
                        isFailed && lastScore != null -> "Retry · $lastScore/${testDef.questions.size} (Need ${testDef.passingPercent}%)"
                        else -> "~${LearnQuestionTiming.formatDuration(testDef.estimatedSeconds)} · Pass ${testDef.passingPercent}% · ${testDef.questions.size} Qs"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isCompleted -> VdaaTeal
                        isFailed -> VdaaGold
                        else -> VdaaTextMuted
                    }
                )
            }
            when {
                isCompleted -> BadgePill("Passed ✓", VdaaTeal)
                isFailed -> Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaGold, contentColor = VdaaMidnightDeep),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("learn_start_fixed_${testDef.id}")
                ) {
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
                else -> Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("learn_start_fixed_${testDef.id}")
                ) {
                    Text("Start", fontWeight = FontWeight.Bold)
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
        shape = VdaaCorners.large,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LearnQuestionVisualBanner(question = question, compact = true)

            Text(
                text = question.prompt,
                style = mcqPromptStyle(question.prompt),
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                question.options.forEachIndexed { idx, optText ->
                    val isPicked = selectedIndex == idx
                    val isRight = answered && idx == question.correctOptionIndex
                    val isWrong = answered && isPicked && idx != question.correctOptionIndex
                    val border = when {
                        isRight -> VdaaTeal
                        isWrong -> VdaaError
                        isPicked -> VdaaAccent
                        else -> VdaaOutline.copy(alpha = 0.38f)
                    }
                    val bg = when {
                        isRight -> VdaaTeal.copy(alpha = 0.16f)
                        isWrong -> VdaaError.copy(alpha = 0.16f)
                        else -> VdaaSurfaceElevated
                    }
                    val badgeBg = when {
                        isRight -> VdaaTeal
                        isWrong -> VdaaError
                        isPicked -> VdaaAccent
                        else -> VdaaMidnightDeep
                    }
                    Surface(
                        shape = VdaaCorners.medium,
                        color = bg,
                        border = BorderStroke(1.dp, border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clickable(enabled = !answered) { onPick(idx) }
                            .testTag("learn_mcq_${question.id}_opt_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = badgeBg,
                                border = BorderStroke(1.dp, border.copy(alpha = 0.7f)),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = ('A' + idx).toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRight || isWrong || isPicked) vdaaReadableOn(badgeBg) else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Text(
                                text = optText,
                                style = mcqOptionStyle(optText),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (isRight) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Correct option",
                                    tint = VdaaTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else if (isWrong) {
                                Icon(
                                    Icons.Rounded.Cancel,
                                    contentDescription = "Incorrect option",
                                    tint = VdaaError,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (answered) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCorrect) "Correct! ✓" else "सही उत्तर: ${('A' + question.correctOptionIndex)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isCorrect) VdaaTeal else VdaaGold
                    )
                    TextButton(onClick = onReset) {
                        Text("Try again")
                    }
                }
                if (question.explanation.isNotBlank()) {
                    Surface(
                        shape = VdaaCorners.medium,
                        color = VdaaSurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = question.explanation,
                            modifier = Modifier.padding(10.dp),
                            style = mcqExplanationStyle(question.explanation),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
