package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.learn.LearnCategoryKey
import com.example.data.learn.LearnGrammarLesson
import com.example.data.learn.LearnIntellectualTopic
import com.example.data.learn.LearnLevel
import com.example.data.learn.LearnSanatanLesson
import com.example.data.learn.LearnVocabWord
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
import com.example.ui.viewmodel.LearnViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnAndGrowScreen(
    viewModel: LearnViewModel,
    isAdmin: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedSection by remember { mutableIntStateOf(0) } // 0=Today, 1=Grammar, 2=Wisdom, 3=Tests & Progress
    var wisdomSubTab by remember { mutableIntStateOf(0) } // 0=Intellectual, 1=Sanatan
    var showAdminCms by remember { mutableStateOf(false) }

    BackHandler {
        when {
            state.activeTest != null -> viewModel.closeActiveTest()
            showAdminCms -> showAdminCms = false
            else -> onClose()
        }
    }

    LaunchedEffect(state.feedbackMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    if (showAdminCms && isAdmin) {
        LearnAdminCmsScreen(
            viewModel = viewModel,
            onBack = { showAdminCms = false },
            modifier = modifier
        )
        return
    }

    state.activeTest?.let { activeTest ->
        LearnActiveTestScreen(
            test = activeTest,
            allQuestionsAnswered = activeTest.selectedAnswers.size == activeTest.questions.size,
            onSelectOption = { qId, idx -> viewModel.selectTestAnswer(qId, idx) },
            onSubmit = viewModel::submitActiveTest,
            onClose = viewModel::closeActiveTest,
            modifier = modifier
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VdaaMidnight,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VdaaMidnightDeep,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("learn_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Learn & Grow",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Verified database library · Daily practice",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = { showAdminCms = true },
                            modifier = Modifier.testTag("learn_open_admin_cms_btn")
                        ) {
                            Icon(
                                Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Open Learn Admin CMS",
                                tint = VdaaGold
                            )
                        }
                    }
                    IconButton(
                        onClick = viewModel::refreshAll,
                        modifier = Modifier.testTag("learn_refresh_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh library")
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "Today", Icons.Rounded.Today),
                    Triple(1, "Grammar", Icons.Rounded.MenuBook),
                    Triple(2, "Wisdom", Icons.Rounded.SelfImprovement),
                    Triple(3, "Tests", Icons.Rounded.Quiz)
                )
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaMidnightDeep)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(tabs) { (idx, label, icon) ->
                        FilterChip(
                            selected = selectedSection == idx,
                            onClick = { selectedSection = idx },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text(label, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("learn_tab_${label.lowercase()}")
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = VdaaOutline.copy(alpha = 0.35f))

                when {
                    state.isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = VdaaAccent)
                        }
                    }
                    state.library.isEmpty -> {
                        EmptyLearnLibraryState(
                            isAdmin = isAdmin,
                            isBusy = state.isAdminBusy,
                            onSeedStarter = viewModel::seedStarterLibrary,
                            onOpenAdmin = { showAdminCms = true }
                        )
                    }
                    else -> {
                        when (selectedSection) {
                            0 -> TodaySection(
                                viewModel = viewModel,
                                state = state,
                                onOpenWisdom = { sub ->
                                    wisdomSubTab = sub
                                    selectedSection = 2
                                },
                                onOpenTests = { selectedSection = 3 }
                            )
                            1 -> GrammarSection(viewModel = viewModel, state = state)
                            2 -> WisdomSection(
                                viewModel = viewModel,
                                state = state,
                                subTab = wisdomSubTab,
                                onSelectSubTab = { wisdomSubTab = it }
                            )
                            else -> TestsAndProgressSection(viewModel = viewModel, state = state)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLearnLibraryState(
    isAdmin: Boolean,
    isBusy: Boolean,
    onSeedStarter: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = VdaaAccent.copy(alpha = 0.14f),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.School,
                    contentDescription = null,
                    tint = VdaaAccent,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Database Library Not Seeded Yet",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isAdmin) {
                "Tap below to load the verified starter batch (21 vocabulary words, 6 grammar lessons, 6 intellectual topics, 6 Sanatan lessons, and approved quiz questions) into Firestore. You can bulk-upload more anytime in Admin CMS."
            } else {
                "Your administrator is preparing today's verified learning library. Please check back shortly."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = VdaaTextMuted
        )
        if (isAdmin) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onSeedStarter,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                modifier = Modifier.testTag("learn_seed_starter_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Seed Verified Starter Library")
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenAdmin,
                modifier = Modifier.testTag("learn_empty_open_cms_btn")
            ) {
                Text("Open Admin CMS")
            }
        }
    }
}

@Composable
private fun TodaySection(
    viewModel: LearnViewModel,
    state: com.example.ui.viewmodel.LearnUiState,
    onOpenWisdom: (Int) -> Unit,
    onOpenTests: () -> Unit
) {
    val assignment = state.todayAssignment
    val vocabMap = remember(state.library.vocabWords) { state.library.vocabWords.associateBy { it.id } }
    val todayWords = remember(assignment, vocabMap) {
        assignment?.vocabWordIds?.mapNotNull { vocabMap[it] }.orEmpty()
    }
    val revisionWords = remember(assignment, vocabMap) {
        assignment?.revisionWordIds?.mapNotNull { vocabMap[it] }.orEmpty()
    }
    val todayIntel = remember(assignment, state.library.intellectualTopics) {
        state.library.intellectualTopics.firstOrNull { it.id == assignment?.intellectualTopicId }
    }
    val todaySanatan = remember(assignment, state.library.sanatanLessons) {
        state.library.sanatanLessons.firstOrNull { it.id == assignment?.sanatanLessonId }
    }
    val completedToday = assignment?.completedWordIds?.size ?: 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(VdaaAccent.copy(alpha = 0.14f), VdaaTeal.copy(alpha = 0.08f))
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your Daily Progress",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = assignment?.dateIso?.let { "Fixed assignment for $it" } ?: "Daily assignment",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VdaaGold.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "🔥 ${state.profile.dailyStreak}d streak",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VdaaGold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LearnMetricPill("Learned", "${state.profile.learnedWordIds.size}", VdaaAccent, Modifier.weight(1f))
                        LearnMetricPill("Today", "$completedToday/${todayWords.size}", VdaaTeal, Modifier.weight(1f))
                        LearnMetricPill("Avg Test", "${state.profile.averageScorePercent}%", VdaaGold, Modifier.weight(1f))
                    }

                    LevelSelectorRow(
                        label = "Vocabulary Level",
                        selected = state.profile.levelFor(LearnCategoryKey.VOCAB),
                        onSelect = { viewModel.setCategoryLevel(LearnCategoryKey.VOCAB, it) }
                    )
                }
            }
        }

        if ((assignment?.vocabShortageCount ?: 0) > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VdaaGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = VdaaGold)
                        Text(
                            text = "Only ${todayWords.size} new ${state.profile.levelFor(LearnCategoryKey.VOCAB).label} words remain unlearned. We never silently repeat words — ask Admin to upload the next batch or switch level.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Daily 5 Words",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(todayWords, key = { it.id }) { word ->
            VocabWordCard(
                word = word,
                isLearned = word.id in state.profile.learnedWordIds,
                isBookmarked = word.id in state.profile.bookmarkedIds,
                onMarkLearned = { viewModel.markWordLearned(word.id) },
                onToggleBookmark = { viewModel.toggleBookmark(word.id) }
            )
        }

        if (revisionWords.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Revision Queue (Separate from new words)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = VdaaGold
                )
            }
            items(revisionWords, key = { "rev_${it.id}" }) { word ->
                VocabWordCard(
                    word = word,
                    isLearned = true,
                    isBookmarked = word.id in state.profile.bookmarkedIds,
                    onMarkLearned = { viewModel.markWordLearned(word.id) },
                    onToggleBookmark = { viewModel.toggleBookmark(word.id) },
                    isRevisionBadge = true
                )
            }
        }

        if (todayIntel != null) {
            item {
                PreviewHighlightCard(
                    badge = "Intellectual Learning · ${todayIntel.topicCategory}",
                    title = todayIntel.title,
                    subtitle = todayIntel.explanation,
                    accentColor = VdaaTeal,
                    onClick = { onOpenWisdom(0) }
                )
            }
        }

        if (todaySanatan != null) {
            item {
                PreviewHighlightCard(
                    badge = "Sanatan Wisdom · ${todaySanatan.sourceScripture} ${todaySanatan.reference}",
                    title = todaySanatan.title,
                    subtitle = todaySanatan.hindiMeaning,
                    accentColor = VdaaGold,
                    onClick = { onOpenWisdom(1) }
                )
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenTests,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("learn_open_weekly_test_shortcut")
            ) {
                Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Take Weekly Vocabulary Test")
            }
        }
    }
}

@Composable
private fun VocabWordCard(
    word: LearnVocabWord,
    isLearned: Boolean,
    isBookmarked: Boolean,
    onMarkLearned: () -> Unit,
    onToggleBookmark: () -> Unit,
    isRevisionBadge: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, if (isLearned) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("learn_vocab_card_${word.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                    if (word.pronunciation.isNotBlank()) {
                        Text(
                            text = "/${word.pronunciation}/ · ${word.level.replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextMuted
                        )
                    }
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

            Text(text = word.englishMeaning, style = MaterialTheme.typography.bodyMedium)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = VdaaSurfaceElevated
            ) {
                Text(
                    text = "हिन्दी: ${word.hindiMeaning}",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = VdaaTeal
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))
                    Text("Real-life examples:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    word.examples.forEachIndexed { idx, ex ->
                        Text("${idx + 1}. $ex", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (word.synonyms.isNotEmpty() || word.antonyms.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (word.synonyms.isNotEmpty()) {
                                Text(
                                    text = "Synonyms: ${word.synonyms.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTeal,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (word.antonyms.isNotEmpty()) {
                                Text(
                                    text = "Antonyms: ${word.antonyms.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaError,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (word.commonMistake.isNotBlank()) {
                        Text(
                            text = "Common mistake: ${word.commonMistake}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaGold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide examples" else "See ${word.examples.size} examples")
                }
                if (isLearned) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = VdaaTeal, modifier = Modifier.size(18.dp))
                        Text("Learned", style = MaterialTheme.typography.labelMedium, color = VdaaTeal, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onMarkLearned,
                        colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                        modifier = Modifier.testTag("learn_mark_learned_${word.id}")
                    ) {
                        Text("Mark Learned")
                    }
                }
            }
        }
    }
}

@Composable
private fun GrammarSection(
    viewModel: LearnViewModel,
    state: com.example.ui.viewmodel.LearnUiState
) {
    val selectedLevel = state.profile.levelFor(LearnCategoryKey.GRAMMAR)
    val lessons = remember(state.library.grammarLessons, selectedLevel) {
        val byLevel = state.library.grammarLessons.filter { it.level == selectedLevel.wire }
        if (byLevel.isNotEmpty()) byLevel else state.library.grammarLessons
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LevelSelectorRow(
                label = "Grammar Academy Level",
                selected = selectedLevel,
                onSelect = { viewModel.setCategoryLevel(LearnCategoryKey.GRAMMAR, it) }
            )
        }
        items(lessons, key = { it.id }) { lesson ->
            GrammarLessonCard(
                lesson = lesson,
                isCompleted = lesson.id in state.profile.completedGrammarIds,
                onComplete = { viewModel.completeGrammarLesson(lesson.id) }
            )
        }
    }
}

@Composable
private fun GrammarLessonCard(
    lesson: LearnGrammarLesson,
    isCompleted: Boolean,
    onComplete: () -> Unit
) {
    var showAnswer by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, if (isCompleted) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                BadgePill("Chapter ${lesson.chapterOrder} · ${lesson.level.replaceFirstChar { it.uppercase() }}", VdaaAccent)
                if (isCompleted) BadgePill("Completed", VdaaTeal)
            }
            Text(lesson.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(lesson.englishExplanation, style = MaterialTheme.typography.bodyMedium)
            Surface(shape = RoundedCornerShape(10.dp), color = VdaaSurfaceElevated) {
                Text(
                    text = lesson.hindiExplanation,
                    modifier = Modifier.padding(10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTeal
                )
            }
            if (lesson.rules.isNotEmpty()) {
                Text("Rules", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                lesson.rules.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            if (lesson.examples.isNotEmpty()) {
                Text("Examples", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                lesson.examples.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (lesson.commonMistakes.isNotEmpty()) {
                Text("Common Mistakes", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VdaaGold)
                lesson.commonMistakes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = VdaaGold) }
            }
            if (lesson.exercisePrompt.isNotBlank()) {
                Surface(shape = RoundedCornerShape(12.dp), color = VdaaMidnightDeep) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Practice: ${lesson.exercisePrompt}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        if (showAnswer) {
                            Text("Answer: ${lesson.exerciseAnswer}", style = MaterialTheme.typography.bodySmall, color = VdaaTeal)
                        }
                        TextButton(onClick = { showAnswer = !showAnswer }) {
                            Text(if (showAnswer) "Hide Answer" else "Reveal Answer")
                        }
                    }
                }
            }
            if (!isCompleted) {
                Button(
                    onClick = onComplete,
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("learn_complete_grammar_${lesson.id}")
                ) {
                    Text("Mark Chapter Complete")
                }
            }
        }
    }
}

@Composable
private fun WisdomSection(
    viewModel: LearnViewModel,
    state: com.example.ui.viewmodel.LearnUiState,
    subTab: Int,
    onSelectSubTab: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = subTab == 0,
                onClick = { onSelectSubTab(0) },
                leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("Intellectual") },
                modifier = Modifier.testTag("learn_wisdom_intellectual_chip")
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { onSelectSubTab(1) },
                leadingIcon = { Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("Sanatan Wisdom") },
                modifier = Modifier.testTag("learn_wisdom_sanatan_chip")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (subTab == 0) {
                items(state.library.intellectualTopics, key = { it.id }) { topic ->
                    IntellectualTopicCard(
                        topic = topic,
                        isCompleted = topic.id in state.profile.completedIntellectualIds,
                        onComplete = { viewModel.completeIntellectualTopic(topic.id) }
                    )
                }
            } else {
                items(state.library.sanatanLessons, key = { it.id }) { lesson ->
                    SanatanLessonCard(
                        lesson = lesson,
                        isCompleted = lesson.id in state.profile.completedSanatanIds,
                        onComplete = { viewModel.completeSanatanLesson(lesson.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun IntellectualTopicCard(
    topic: LearnIntellectualTopic,
    isCompleted: Boolean,
    onComplete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, if (isCompleted) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                BadgePill(topic.topicCategory, VdaaTeal)
                if (isCompleted) BadgePill("Completed", VdaaTeal)
            }
            Text(topic.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(topic.explanation, style = MaterialTheme.typography.bodyMedium)
            if (topic.facts.isNotEmpty()) {
                Text("Key Facts", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                topic.facts.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            if (topic.practicalApplication.isNotBlank()) {
                Surface(shape = RoundedCornerShape(10.dp), color = VdaaSurfaceElevated) {
                    Text(
                        text = "Practical Application: ${topic.practicalApplication}",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (topic.sourceReference.isNotBlank()) {
                Text(
                    text = "Source: ${topic.sourceReference}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaTextMuted,
                    fontStyle = FontStyle.Italic
                )
            }
            if (!isCompleted) {
                Button(onClick = onComplete, modifier = Modifier.align(Alignment.End)) {
                    Text("Mark Completed")
                }
            }
        }
    }
}

@Composable
private fun SanatanLessonCard(
    lesson: LearnSanatanLesson,
    isCompleted: Boolean,
    onComplete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.38f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                BadgePill("${lesson.sourceScripture} · ${lesson.reference}", VdaaGold)
                if (lesson.verified) BadgePill("Verified Source", VdaaTeal)
            }
            Text(lesson.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (lesson.originalSanskrit.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VdaaGold.copy(alpha = 0.12f),
                    border = BorderStroke(0.5.dp, VdaaGold.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Original Text", style = MaterialTheme.typography.labelSmall, color = VdaaGold, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(lesson.originalSanskrit, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Text("हिन्दी अर्थ: ${lesson.hindiMeaning}", style = MaterialTheme.typography.bodySmall, color = VdaaTeal)
            Text(lesson.englishExplanation, style = MaterialTheme.typography.bodyMedium)
            if (lesson.takeaways.isNotEmpty()) {
                Text("Key Takeaways", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                lesson.takeaways.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            Surface(shape = RoundedCornerShape(10.dp), color = VdaaSurfaceElevated) {
                Text(
                    text = "Modern Application: ${lesson.practicalApplication}",
                    modifier = Modifier.padding(10.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = "Edition: ${lesson.sourceEdition}",
                style = MaterialTheme.typography.labelSmall,
                color = VdaaTextMuted,
                fontStyle = FontStyle.Italic
            )
            if (!isCompleted) {
                Button(
                    onClick = onComplete,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaGold, contentColor = VdaaMidnightDeep),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Mark Lesson Read", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TestsAndProgressSection(
    viewModel: LearnViewModel,
    state: com.example.ui.viewmodel.LearnUiState
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("My Learning Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnMetricPill("Words", "${state.profile.learnedWordIds.size}", VdaaAccent, Modifier.weight(1f))
                        LearnMetricPill("Grammar", "${state.profile.completedGrammarIds.size}", VdaaTeal, Modifier.weight(1f))
                        LearnMetricPill("Tests", "${state.profile.totalTestsAttempted}", VdaaGold, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnMetricPill("Intellectual", "${state.profile.completedIntellectualIds.size}", VdaaTeal, Modifier.weight(1f))
                        LearnMetricPill("Sanatan", "${state.profile.completedSanatanIds.size}", VdaaGold, Modifier.weight(1f))
                        LearnMetricPill("Bookmarks", "${state.profile.bookmarkedIds.size}", VdaaAccent, Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Weekly Vocabulary Test", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Built from approved database questions matching your assigned words (blueprint: 10 meaning, 5 fill-blank, 5 synonym/antonym, 5 usage, 5 Hindi-to-English).",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextMuted
                    )
                    Button(
                        onClick = viewModel::startWeeklyVocabTest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("learn_start_vocab_test_btn")
                    ) {
                        Text("Start Vocabulary Test")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Grammar Assessment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Tests only the chapters you have completed (${state.profile.completedGrammarIds.size} completed). Never leaks uncompleted advanced chapters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextMuted
                    )
                    OutlinedButton(
                        onClick = viewModel::startGrammarAssessment,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("learn_start_grammar_test_btn")
                    ) {
                        Text("Start Grammar Assessment")
                    }
                }
            }
        }

        if (state.testHistory.isNotEmpty()) {
            item {
                Text("Recent Test History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(state.testHistory.take(10), key = { it.id }) { attempt ->
                Surface(shape = RoundedCornerShape(12.dp), color = VdaaSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (attempt.testType == "weekly_vocab") "Weekly Vocab Test" else "Grammar Assessment",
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
                            color = if (attempt.percentage >= 70) VdaaTeal else VdaaGold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LearnActiveTestScreen(
    test: ActiveLearnTestState,
    allQuestionsAnswered: Boolean,
    onSelectOption: (String, Int) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VdaaMidnight,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VdaaMidnightDeep),
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close test")
                    }
                },
                title = { Text(test.title, fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (test.shortageNote.isNotBlank()) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = VdaaGold.copy(alpha = 0.14f)) {
                        Text(test.shortageNote, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = VdaaGold)
                    }
                }
            }
            if (test.submitted) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = VdaaTeal.copy(alpha = 0.15f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Result: ${test.score}/${test.questions.size} (${test.percentage}%)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Incorrect items were added to your Revision Queue automatically.", style = MaterialTheme.typography.bodySmall, color = VdaaTextMuted)
                        }
                    }
                }
            }
            if (test.questions.isNotEmpty()) {
                item {
                    val progress = test.selectedAnswers.size.toFloat() / test.questions.size.toFloat()
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = VdaaAccent
                    )
                }
            }
            items(test.questions, key = { it.id }) { q ->
                val picked = test.selectedAnswers[q.id]
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = VdaaSurface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(q.prompt, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        q.options.forEachIndexed { optIdx, optText ->
                            val isSelected = picked == optIdx
                            val isCorrect = test.submitted && optIdx == q.correctOptionIndex
                            val isWrongPick = test.submitted && isSelected && optIdx != q.correctOptionIndex
                            val borderColor = when {
                                isCorrect -> VdaaTeal
                                isWrongPick -> VdaaError
                                isSelected -> VdaaAccent
                                else -> VdaaOutline.copy(alpha = 0.35f)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) borderColor.copy(alpha = 0.14f) else VdaaSurfaceElevated,
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !test.submitted) { onSelectOption(q.id, optIdx) }
                            ) {
                                Text(
                                    text = optText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        if (test.submitted && q.explanation.isNotBlank()) {
                            Text(q.explanation, style = MaterialTheme.typography.labelSmall, color = VdaaTeal)
                        }
                    }
                }
            }
            if (test.questions.isNotEmpty() && !test.submitted) {
                item {
                    Button(
                        onClick = onSubmit,
                        enabled = allQuestionsAnswered,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("learn_submit_test_btn")
                    ) {
                        Text(if (allQuestionsAnswered) "Submit Test" else "Answer all questions (${test.selectedAnswers.size}/${test.questions.size})")
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelSelectorRow(
    label: String,
    selected: LearnLevel,
    onSelect: (LearnLevel) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LearnLevel.entries.forEach { lvl ->
                FilterChip(
                    selected = selected == lvl,
                    onClick = { onSelect(lvl) },
                    label = { Text(lvl.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

@Composable
private fun LearnMetricPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted, maxLines = 1)
        }
    }
}

@Composable
private fun BadgePill(text: String, color: Color) {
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
private fun PreviewHighlightCard(
    badge: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BadgePill(badge, accentColor)
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VdaaTextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
