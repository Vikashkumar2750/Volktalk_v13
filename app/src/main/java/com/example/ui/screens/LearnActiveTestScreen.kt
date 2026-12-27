package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.learn.LearnQuestion
import com.example.data.learn.LearnQuestionTiming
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
import com.example.ui.viewmodel.ActiveLearnTestState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnActiveTestScreen(
    test: ActiveLearnTestState,
    onSelectOption: (String, Int) -> Unit,
    onTickTimer: () -> Unit,
    onTimeoutQuestion: () -> Unit,
    onNextQuestion: () -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val currentQ = test.currentQuestion
    val currentPicked = currentQ?.let { test.selectedAnswers[it.id] }
    val isCurrentTimedOut = currentQ?.let { it.id in test.timedOutQuestionIds } ?: false
    val isCurrentLocked = currentPicked != null || isCurrentTimedOut

    // 1-second timer tick for the active test
    LaunchedEffect(test.submitted, test.questions.size) {
        if (!test.submitted && test.questions.isNotEmpty()) {
            while (true) {
                delay(1_000L)
                onTickTimer()
            }
        }
    }

    // Mark current question timed out when countdown hits 0
    LaunchedEffect(test.currentIndex, test.remainingQuestionSec, isCurrentLocked, test.submitted) {
        if (!test.submitted && currentQ != null && !isCurrentLocked && test.remainingQuestionSec <= 0) {
            onTimeoutQuestion()
        }
    }

    // Keep "Time's Up!" visible briefly, then advance cleanly without cancellation
    LaunchedEffect(test.currentIndex, isCurrentTimedOut, test.submitted) {
        if (!test.submitted && isCurrentTimedOut) {
            delay(1_200L)
            onNextQuestion()
        }
    }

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
                        onClick = onClose,
                        modifier = Modifier.testTag("learn_test_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close test")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = test.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (test.submitted) {
                                "Result Summary • Pass: ${test.passingPercent}%"
                            } else {
                                "Pass: ${test.passingPercent}% • 1 Question at a time"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VdaaSurfaceElevated,
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Elapsed test time",
                                tint = VdaaAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${LearnQuestionTiming.formatClock(test.totalElapsedSec)} / ${LearnQuestionTiming.formatClock(test.totalTimeLimitSec)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (test.questions.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = test.shortageNote.ifBlank { "No questions available for this test." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaGold
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onClose,
                        modifier = Modifier.testTag("learn_test_done_btn")
                    ) {
                        Text("Back to Tests")
                    }
                }
            } else if (test.submitted) {
                TestResultView(
                    test = test,
                    onRetry = onRetry,
                    onClose = onClose
                )
            } else if (currentQ != null) {
                SingleQuestionTestView(
                    test = test,
                    question = currentQ,
                    pickedIndex = currentPicked,
                    isTimedOut = isCurrentTimedOut,
                    isLocked = isCurrentLocked,
                    onSelectOption = onSelectOption,
                    onNextQuestion = onNextQuestion,
                    onSubmit = onSubmit
                )
            }
        }
    }
}

@Composable
private fun SingleQuestionTestView(
    test: ActiveLearnTestState,
    question: LearnQuestion,
    pickedIndex: Int?,
    isTimedOut: Boolean,
    isLocked: Boolean,
    onSelectOption: (String, Int) -> Unit,
    onNextQuestion: () -> Unit,
    onSubmit: () -> Unit
) {
    val isLastQuestion = test.currentIndex >= test.questions.lastIndex
    val rawFraction = test.remainingQuestionSec.toFloat() / test.questionTimeLimitSec.coerceAtLeast(1).toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350),
        label = "timer_bar_fraction"
    )
    val timerColor by animateColorAsState(
        targetValue = when {
            isTimedOut -> VdaaError
            rawFraction > 0.50f -> VdaaTeal
            rawFraction > 0.25f -> VdaaGold
            else -> VdaaError
        },
        animationSpec = tween(durationMillis = 300),
        label = "timer_bar_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (test.shortageNote.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VdaaGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.4f))
            ) {
                Text(
                    text = test.shortageNote,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaGold
                )
            }
        }

        // Progress dots row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Q ${test.currentIndex + 1} / ${test.questions.size}",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(test.questions, key = { _, q -> q.id }) { idx, q ->
                    val picked = test.selectedAnswers[q.id]
                    val timedOut = q.id in test.timedOutQuestionIds
                    val dotColor = when {
                        picked != null && picked == q.correctOptionIndex -> VdaaTeal
                        picked != null && picked != q.correctOptionIndex -> VdaaError
                        timedOut -> VdaaGold
                        idx == test.currentIndex -> VdaaAccent
                        else -> VdaaOutline.copy(alpha = 0.35f)
                    }
                    Box(
                        modifier = Modifier
                            .size(width = if (idx == test.currentIndex) 20.dp else 10.dp, height = 10.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }

        // Reducing visual timeline bar + live countdown badge
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VdaaSurface,
            border = BorderStroke(1.dp, timerColor.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                isTimedOut -> "Time's Up! • समय समाप्त"
                                pickedIndex != null -> "Answered • Timer Paused"
                                rawFraction <= 0.25f -> "Hurry up! • जल्दी चुनें"
                                else -> "Question Time Remaining"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = timerColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "/ ${test.questionTimeLimitSec}s",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = VdaaTextMuted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(VdaaSurfaceElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedFraction)
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(timerColor)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = timerColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, timerColor.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isTimedOut) Icons.Rounded.HourglassEmpty else Icons.Rounded.Timer,
                            contentDescription = "Seconds remaining",
                            tint = timerColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${test.remainingQuestionSec}s",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = timerColor
                        )
                    }
                }
            }
        }

        // Single Question Card with visual banner & Devanagari-friendly spacing
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = VdaaSurface),
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LearnQuestionVisualBanner(question = question)

                Text(
                    text = question.prompt,
                    style = mcqPromptStyle(question.prompt),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    question.options.forEachIndexed { optIdx, optText ->
                        val isSelected = pickedIndex == optIdx
                        val isCorrectOption = optIdx == question.correctOptionIndex
                        val showCorrect = isLocked && isCorrectOption
                        val showWrong = isLocked && isSelected && !isCorrectOption

                        val borderColor = when {
                            showCorrect -> VdaaTeal
                            showWrong -> VdaaError
                            isSelected -> VdaaAccent
                            else -> VdaaOutline.copy(alpha = 0.4f)
                        }
                        val bgColor = when {
                            showCorrect -> VdaaTeal.copy(alpha = 0.16f)
                            showWrong -> VdaaError.copy(alpha = 0.16f)
                            isSelected -> VdaaAccent.copy(alpha = 0.14f)
                            else -> VdaaSurfaceElevated
                        }
                        val badgeColor = when {
                            showCorrect -> VdaaTeal
                            showWrong -> VdaaError
                            isSelected -> VdaaAccent
                            else -> VdaaMidnightDeep
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bgColor,
                            border = BorderStroke(if (showCorrect || showWrong) 1.5.dp else 1.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable(enabled = !isLocked) { onSelectOption(question.id, optIdx) }
                                .testTag("learn_active_test_${question.id}_opt_$optIdx")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = badgeColor,
                                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = ('A' + optIdx).toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (showCorrect || showWrong || isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Text(
                                    text = optText,
                                    style = mcqOptionStyle(optText),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )

                                if (showCorrect) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Correct option",
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else if (showWrong) {
                                    Icon(
                                        Icons.Rounded.Cancel,
                                        contentDescription = "Incorrect option",
                                        tint = VdaaError,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (isLocked) {
                    val isRight = pickedIndex == question.correctOptionIndex
                    val statusColor = when {
                        isTimedOut -> VdaaGold
                        isRight -> VdaaTeal
                        else -> VdaaError
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = statusColor.copy(alpha = 0.13f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = when {
                                    isTimedOut -> "Time's Up! • सही उत्तर: ${('A' + question.correctOptionIndex)}"
                                    isRight -> "Correct! ✓"
                                    else -> "Incorrect • सही उत्तर: ${('A' + question.correctOptionIndex)}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                            if (question.explanation.isNotBlank()) {
                                Text(
                                    text = question.explanation,
                                    style = mcqExplanationStyle(question.explanation),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom CTA button
        Button(
            onClick = {
                if (isLastQuestion) onSubmit() else onNextQuestion()
            },
            enabled = isLocked,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isLastQuestion) VdaaTeal else VdaaAccent,
                contentColor = if (isLastQuestion) VdaaMidnightDeep else Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("learn_submit_test_btn")
        ) {
            Text(
                text = when {
                    !isLocked -> "Select an option to continue"
                    isLastQuestion -> "Submit & View Result"
                    else -> "Next Question (${test.currentIndex + 2}/${test.questions.size})"
                },
                fontWeight = FontWeight.Bold
            )
            if (isLocked && !isLastQuestion) {
                Spacer(Modifier.size(8.dp))
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TestResultView(
    test: ActiveLearnTestState,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val accent = if (test.passed) VdaaTeal else VdaaGold
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(accent.copy(alpha = 0.18f), Color.Transparent)
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.22f),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (test.passed) Icons.Rounded.EmojiEvents else Icons.Rounded.Refresh,
                                    contentDescription = if (test.passed) "Passed" else "Retry needed",
                                    tint = accent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (test.passed) "PASS ✓" else "KEEP PRACTICING",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent
                            )
                            Text(
                                text = if (test.passed) {
                                    "You met the ${test.passingPercent}% passing threshold!"
                                } else {
                                    "Need ${test.passingPercent}% to mark this test Completed."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextMuted
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LearnMetricPill("Score", "${test.score}/${test.questions.size}", accent, Modifier.weight(1f))
                        LearnMetricPill("Accuracy", "${test.percentage}%", VdaaAccent, Modifier.weight(1f))
                        LearnMetricPill("Time", LearnQuestionTiming.formatDuration(test.totalElapsedSec), VdaaTeal, Modifier.weight(1f))
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VdaaSurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = buildString {
                                append("Auto-tracked: Accuracy, daily study time, streak & Revision Queue updated automatically.")
                                if (test.timedOutQuestionIds.isNotEmpty()) {
                                    append(" (${test.timedOutQuestionIds.size} timed out)")
                                }
                            },
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 18.sp),
                            color = VdaaTextMuted
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!test.passed) {
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VdaaGold,
                                    contentColor = VdaaMidnightDeep
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("learn_test_retry_btn")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Retry Test", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onClose,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("learn_test_done_btn")
                        ) {
                            Text("Back to Tests", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Answer Review (${test.questions.size} Questions)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        itemsIndexed(test.questions, key = { _, q -> q.id }) { idx, q ->
            val picked = test.selectedAnswers[q.id]
            val timedOut = q.id in test.timedOutQuestionIds
            val isCorrect = picked == q.correctOptionIndex
            val cardColor = when {
                isCorrect -> VdaaTeal
                timedOut -> VdaaGold
                else -> VdaaError
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, cardColor.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LearnQuestionVisualBanner(question = q, compact = true)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BadgePill("Q${idx + 1}", cardColor)
                        Text(
                            text = when {
                                timedOut -> "Time's Up"
                                isCorrect -> "Correct ✓"
                                else -> "Incorrect"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cardColor
                        )
                    }

                    Text(
                        text = q.prompt,
                        style = mcqPromptStyle(q.prompt).copy(fontSize = 15.sp, lineHeight = 24.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val pickedText = picked?.let { "${('A' + it)}. ${q.options.getOrNull(it).orEmpty()}" } ?: "No answer (timed out)"
                    val correctText = "${('A' + q.correctOptionIndex)}. ${q.options.getOrNull(q.correctOptionIndex).orEmpty()}"

                    Text(
                        text = "Your pick: $pickedText",
                        style = mcqOptionStyle(pickedText).copy(fontSize = 13.5.sp),
                        color = if (isCorrect) VdaaTeal else cardColor
                    )
                    if (!isCorrect) {
                        Text(
                            text = "Correct: $correctText",
                            style = mcqOptionStyle(correctText).copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                            color = VdaaTeal
                        )
                    }
                    if (q.explanation.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VdaaSurfaceElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = q.explanation,
                                modifier = Modifier.padding(10.dp),
                                style = mcqExplanationStyle(q.explanation),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
