package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Translate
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.learn.LearnCategoryKey
import com.example.data.learn.LearnDetailTarget
import com.example.data.learn.LearnDistributionEngine
import com.example.data.learn.LearnLevel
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
import com.example.ui.viewmodel.LearnUiState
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
    var selectedSection by remember { mutableIntStateOf(0) } // 0=Today, 1=Vocab, 2=Grammar, 3=Wisdom, 4=Syn&Ant, 5=Tests
    var wisdomSubTab by remember { mutableIntStateOf(0) } // 0=Intellectual, 1=Sanatan
    var showAdminCms by remember { mutableStateOf(false) }

    BackHandler {
        when {
            state.activeTest != null -> viewModel.closeActiveTest()
            state.activeDetail != null -> viewModel.closeLearnDetail()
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

    state.activeDetail?.let { detailTarget ->
        LearnTopicDetailScreen(
            target = detailTarget,
            state = state,
            viewModel = viewModel,
            onBack = viewModel::closeLearnDetail,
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
                            text = "1,000 words · 70 grammar tests · 3,120+ MCQs",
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
                    .widthIn(max = 720.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "Today", Icons.Rounded.Today),
                    Triple(1, "Vocab", Icons.Rounded.Translate),
                    Triple(2, "Grammar", Icons.Rounded.MenuBook),
                    Triple(3, "Wisdom", Icons.Rounded.SelfImprovement),
                    Triple(4, "Syn & Ant", Icons.Rounded.CompareArrows),
                    Triple(5, "Tests", Icons.Rounded.Quiz)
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
                            modifier = Modifier.testTag("learn_tab_${label.lowercase().replace(" ", "_").replace("&", "and")}")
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
                                onOpenVocab = { selectedSection = 1 },
                                onOpenGrammar = { selectedSection = 2 },
                                onOpenSynAnt = { selectedSection = 4 },
                                onOpenTests = { selectedSection = 5 }
                            )
                            1 -> VocabLibrarySection(viewModel = viewModel, state = state)
                            2 -> GrammarSection(viewModel = viewModel, state = state)
                            3 -> WisdomSection(
                                viewModel = viewModel,
                                state = state,
                                subTab = wisdomSubTab,
                                onSelectSubTab = { wisdomSubTab = it }
                            )
                            4 -> SynAntSection(viewModel = viewModel, state = state)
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
                Icon(Icons.Rounded.School, contentDescription = null, tint = VdaaAccent, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Database Library Not Seeded Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isAdmin) {
                "Tap below to upload the deep v3 verified bilingual Master Pack (1,000 vocabulary words, 24 English-teacher grammar chapters, 24 researched intellectual essays, 24 verified Sanatan lessons, 3,120 balanced MCQs, and 12 verified sources — 4,204 records) into Firestore."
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
                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                else Text("Seed Master Pack (4,204)")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenAdmin, modifier = Modifier.testTag("learn_empty_open_cms_btn")) {
                Text("Open Admin CMS")
            }
        }
    }
}

@Composable
private fun TodaySection(
    viewModel: LearnViewModel,
    state: LearnUiState,
    onOpenVocab: () -> Unit,
    onOpenGrammar: () -> Unit,
    onOpenSynAnt: () -> Unit,
    onOpenTests: () -> Unit
) {
    val assignment = state.todayAssignment
    val vocabMap = remember(state.library.vocabWords) { state.library.vocabWords.associateBy { it.id } }
    val todayWords = remember(assignment, vocabMap) { assignment?.vocabWordIds?.mapNotNull { vocabMap[it] }.orEmpty() }
    val revisionWords = remember(assignment, vocabMap) { assignment?.revisionWordIds?.mapNotNull { vocabMap[it] }.orEmpty() }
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
                        .background(Brush.horizontalGradient(listOf(VdaaAccent.copy(alpha = 0.14f), VdaaTeal.copy(alpha = 0.08f))))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your Daily Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                assignment?.dateIso?.let { "Fixed assignment for $it" } ?: "Daily assignment",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted
                            )
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = VdaaGold.copy(alpha = 0.18f)) {
                            Text(
                                text = "🔥 ${state.profile.dailyStreak}d streak",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VdaaGold
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LearnMetricPill("Learned", "${state.profile.learnedWordIds.size}", VdaaAccent, Modifier.weight(1f))
                        LearnMetricPill("Today", "$completedToday/${todayWords.size}", VdaaTeal, Modifier.weight(1f))
                        LearnMetricPill("Tests Done", "${state.profile.completedTestIds.size}", VdaaGold, Modifier.weight(1f))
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
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = VdaaGold)
                        Text(
                            text = "Only ${todayWords.size} new ${state.profile.levelFor(LearnCategoryKey.VOCAB).label} words remain unlearned. Browse all 1,000 words in the Vocab tab or switch level.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Daily 5 Words (Hindi Hidden)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onOpenVocab, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("All 1,000", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        items(todayWords, key = { it.id }) { word ->
            VocabWordCard(
                word = word,
                isLearned = word.id in state.profile.learnedWordIds,
                isBookmarked = word.id in state.profile.bookmarkedIds,
                onLearn = { viewModel.openLearnDetail(LearnDetailTarget.VocabWord(word)) },
                onToggleBookmark = { viewModel.toggleBookmark(word.id) }
            )
        }

        if (revisionWords.isNotEmpty()) {
            item {
                Text("Revision Queue", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = VdaaGold)
            }
            items(revisionWords, key = { "rev_${it.id}" }) { word ->
                VocabWordCard(
                    word = word,
                    isLearned = true,
                    isBookmarked = word.id in state.profile.bookmarkedIds,
                    onLearn = { viewModel.openLearnDetail(LearnDetailTarget.VocabWord(word)) },
                    onToggleBookmark = { viewModel.toggleBookmark(word.id) },
                    isRevisionBadge = true
                )
            }
        }

        if (todayIntel != null) {
            item {
                PreviewHighlightCard(
                    badge = "Intellectual Learning · 360 MCQs",
                    title = todayIntel.title,
                    subtitle = todayIntel.explanation,
                    accentColor = VdaaTeal,
                    onLearn = { viewModel.openLearnDetail(LearnDetailTarget.IntellectualEssay(todayIntel)) }
                )
            }
        }

        if (todaySanatan != null) {
            item {
                PreviewHighlightCard(
                    badge = "Sanatan Wisdom · 360 MCQs",
                    title = todaySanatan.title,
                    subtitle = todaySanatan.hindiMeaning,
                    accentColor = VdaaGold,
                    onLearn = { viewModel.openLearnDetail(LearnDetailTarget.SanatanStudy(todaySanatan)) }
                )
            }
        }

        item {
            PreviewHighlightCard(
                badge = "Synonyms & Antonyms · 700 MCQs",
                title = "Practice 35 Synonym + 35 Antonym Tests",
                subtitle = "10 questions per test with collapsed prefix & context guides.",
                accentColor = VdaaAccent,
                onLearn = onOpenSynAnt
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenGrammar,
                    modifier = Modifier.weight(1f).testTag("learn_today_grammar_shortcut")
                ) { Text("70 Grammar Tests") }
                Button(
                    onClick = onOpenTests,
                    modifier = Modifier.weight(1f).testTag("learn_open_weekly_test_shortcut")
                ) { Text("All Test Banks") }
            }
        }
    }
}

@Composable
private fun GrammarSection(
    viewModel: LearnViewModel,
    state: LearnUiState
) {
    val selectedLevel = state.profile.levelFor(LearnCategoryKey.GRAMMAR)
    val lessons = remember(state.library.grammarLessons, selectedLevel) {
        val byLevel = state.library.grammarLessons.filter { it.level == selectedLevel.wire }
        if (byLevel.isNotEmpty()) byLevel else state.library.grammarLessons
    }
    val grammarTests = remember(state.library.questions) {
        LearnDistributionEngine.buildCategoryTests("grammar", state.library.questions)
    }
    val doneCount = remember(grammarTests, state.profile.completedTestIds) {
        val done = state.profile.completedTestIds.toSet()
        grammarTests.count { it.id in done }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VdaaSurface,
                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("English Grammar Academy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        BadgePill("$doneCount/${grammarTests.size} Tests Done", VdaaTeal)
                    }
                    Text(
                        "Tap Learn on any chapter for a teacher-structured collapsible lesson + 700 MCQs (70 tests × 10 Qs).",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextMuted
                    )
                    LinearProgressIndicator(
                        progress = { if (grammarTests.isNotEmpty()) doneCount.toFloat() / grammarTests.size else 0f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = VdaaAccent,
                        trackColor = VdaaSurfaceElevated
                    )
                }
            }
        }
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
                onLearn = { viewModel.openLearnDetail(LearnDetailTarget.GrammarChapter(lesson)) }
            )
        }
    }
}

@Composable
private fun WisdomSection(
    viewModel: LearnViewModel,
    state: LearnUiState,
    subTab: Int,
    onSelectSubTab: (Int) -> Unit
) {
    var levelFilter by remember { mutableStateOf<String?>(null) }
    val filteredIntel = remember(state.library.intellectualTopics, levelFilter) {
        if (levelFilter == null) state.library.intellectualTopics
        else state.library.intellectualTopics.filter { it.level == levelFilter }
    }
    val filteredSanatan = remember(state.library.sanatanLessons, levelFilter) {
        if (levelFilter == null) state.library.sanatanLessons
        else state.library.sanatanLessons.filter { it.level == levelFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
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

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = levelFilter == null,
                    onClick = { levelFilter = null },
                    label = { Text("All Levels", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("learn_wisdom_level_all")
                )
            }
            items(LearnLevel.entries) { lvl ->
                FilterChip(
                    selected = levelFilter == lvl.wire,
                    onClick = { levelFilter = lvl.wire },
                    label = { Text(lvl.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("learn_wisdom_level_${lvl.wire}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (subTab == 0) {
                items(filteredIntel, key = { it.id }) { topic ->
                    IntellectualTopicCard(
                        topic = topic,
                        isCompleted = topic.id in state.profile.completedIntellectualIds,
                        onLearn = { viewModel.openLearnDetail(LearnDetailTarget.IntellectualEssay(topic)) }
                    )
                }
            } else {
                items(filteredSanatan, key = { it.id }) { lesson ->
                    SanatanLessonCard(
                        lesson = lesson,
                        isCompleted = lesson.id in state.profile.completedSanatanIds,
                        onLearn = { viewModel.openLearnDetail(LearnDetailTarget.SanatanStudy(lesson)) }
                    )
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
                    IconButton(onClick = onClose, modifier = Modifier.testTag("learn_test_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close test")
                    }
                },
                title = { Text(test.title, fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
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
                        colors = CardDefaults.cardColors(containerColor = VdaaTeal.copy(alpha = 0.15f)),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Completed ✓  Result: ${test.score}/${test.questions.size} (${test.percentage}%)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VdaaTeal
                            )
                            Text(
                                text = if (test.fixedTestId != null) {
                                    "This test is now marked Completed. Incorrect items were added to your Revision Queue."
                                } else {
                                    "Incorrect items were added to your Revision Queue automatically."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextMuted
                            )
                        }
                    }
                }
            }
            if (test.questions.isNotEmpty()) {
                item {
                    val progress = test.selectedAnswers.size.toFloat() / test.questions.size.toFloat()
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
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
                                    .testTag("learn_active_test_${q.id}_opt_$optIdx")
                            ) {
                                Text(
                                    text = "${('A' + optIdx)}. $optText",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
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
                        modifier = Modifier.fillMaxWidth().testTag("learn_submit_test_btn")
                    ) {
                        Text(if (allQuestionsAnswered) "Submit Test" else "Answer all questions (${test.selectedAnswers.size}/${test.questions.size})")
                    }
                }
            } else if (test.submitted) {
                item {
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth().testTag("learn_test_done_btn")) {
                        Text("Back to Tests")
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
