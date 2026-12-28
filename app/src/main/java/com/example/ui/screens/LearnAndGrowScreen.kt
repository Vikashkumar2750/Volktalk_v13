package com.example.ui.screens

import com.example.ui.components.vdaaChipColors
import androidx.compose.material3.FilledTonalButton
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.learn.LearnCategoryKey
import com.example.data.learn.LearnDetailTarget
import com.example.data.learn.LearnDistributionEngine
import com.example.data.learn.LearnLevel
import com.example.data.learn.LearnQuestionTiming
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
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
            onSelectOption = { qId, idx -> viewModel.selectTestAnswer(qId, idx) },
            onTickTimer = viewModel::tickTestTimer,
            onTimeoutQuestion = viewModel::timeoutCurrentQuestion,
            onNextQuestion = viewModel::advanceTestQuestion,
            onSubmit = viewModel::submitActiveTest,
            onRetry = {
                val fixedId = activeTest.fixedTestId
                when {
                    fixedId != null -> {
                        val cat = activeTest.testType.removePrefix("fixed_")
                        val def = LearnDistributionEngine
                            .buildCategoryTests(cat, state.library.questions)
                            .firstOrNull { it.id == fixedId }
                        if (def != null) viewModel.startFixedTest(def)
                        else viewModel.closeActiveTest()
                    }
                    activeTest.testType == "grammar_assessment" -> viewModel.startGrammarAssessment()
                    else -> viewModel.startWeeklyVocabTest()
                }
            },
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
                            text = "Learn and grow",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "A few minutes of English every day",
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
                                contentDescription = "Manage lessons",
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
                    Triple(4, "Synonyms", Icons.Rounded.CompareArrows),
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
                            shape = VdaaCorners.pill,
                            border = null,
                            colors = vdaaChipColors(),
                            selected = selectedSection == idx,
                            onClick = { selectedSection = idx },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text(label, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag(if (idx == 4) "learn_tab_syn_and_ant" else "learn_tab_${label.lowercase()}")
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
        Text("Lessons are not ready yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isAdmin) {
                "Tap below to upload the deep v4 verified bilingual Master Pack (1,000 vocabulary words, 24 English-teacher grammar chapters, 24 researched intellectual essays, 24 verified Sanatan lessons, 3,120 balanced Hindi/English MCQs, and 12 verified sources — 4,204 records) into Firestore."
            } else {
                "We are preparing the lessons. Please come back soon."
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
                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = VdaaOnAccent)
                else Text("Add starter lessons")
            }
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = onOpenAdmin, modifier = Modifier.testTag("learn_empty_open_cms_btn")) {
                Text("Manage lessons")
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
    val upgradeSuggestion = remember(state.profile) {
        LearnCategoryKey.entries.firstNotNullOfOrNull { key ->
            state.profile.suggestedLevelUpgrade(key)?.let { nextLvl -> key to nextLvl }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = VdaaCorners.extraLarge,
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                assignment?.dateIso?.let { "Lessons for $it" } ?: "Today's lessons",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted
                            )
                        }
                        Surface(shape = VdaaCorners.medium, color = VdaaGold.copy(alpha = 0.18f)) {
                            Text(
                                text = "${state.profile.dailyStreak}-day streak",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VdaaGold
                            )
                        }
                    }

                    val todayIso = remember { LearnDistributionEngine.todayIso() }
                    val todayStudySec = state.profile.effectiveTodayStudySeconds(todayIso)
                    val todayQs = state.profile.effectiveTodayQuestionsAnswered(todayIso)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LearnMetricPill("Learned", "${state.profile.learnedWordIds.size}", VdaaTextPrimary, Modifier.weight(1f))
                        LearnMetricPill("Today", "$completedToday/${todayWords.size}", VdaaTextPrimary, Modifier.weight(1f))
                        LearnMetricPill("Tests", "${state.profile.completedTestIds.size}", VdaaTextPrimary, Modifier.weight(1f))
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LearnMetricPill(
                            "Time today",
                            LearnQuestionTiming.formatDuration(todayStudySec),
                            VdaaTextPrimary,
                            Modifier.weight(1f)
                        )
                        LearnMetricPill(
                            "Questions",
                            "$todayQs",
                            VdaaTextPrimary,
                            Modifier.weight(1f)
                        )
                        LearnMetricPill(
                            "Accuracy",
                            "${state.profile.overallAccuracyPercent}%",
                            VdaaTextPrimary,
                            Modifier.weight(1f)
                        )
                    }

                    LevelSelectorRow(
                        label = "Your word level",
                        selected = state.profile.levelFor(LearnCategoryKey.VOCAB),
                        onSelect = { viewModel.setCategoryLevel(LearnCategoryKey.VOCAB, it) }
                    )
                }
            }
        }

        if (upgradeSuggestion != null) {
            val (catKey, nextLvl) = upgradeSuggestion
            item {
                Surface(
                    shape = VdaaCorners.large,
                    color = VdaaAccent.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = VdaaAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ready for a harder level in ${catKey.label}?",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = VdaaAccent
                            )
                            Text(
                                text = "You answer most questions right. Try ${nextLvl.label}.",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted
                            )
                        }
                        Button(
                            onClick = { viewModel.setCategoryLevel(catKey, nextLvl) },
                            colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("learn_accept_level_upgrade_${catKey.wire}")
                        ) {
                            Text("Switch", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (state.profile.lastOpenedTitle.isNotBlank()) {
            item {
                val resumeTarget = remember(state.profile.lastOpenedCategory, state.profile.lastOpenedTopicId, state.library) {
                    val cat = state.profile.lastOpenedCategory.lowercase()
                    val id = state.profile.lastOpenedTopicId
                    when (cat) {
                        "vocabulary", "vocab" -> state.library.vocabWords.firstOrNull { it.id == id }
                            ?.let { LearnDetailTarget.VocabWord(it) } ?: LearnDetailTarget.VocabTrack
                        "grammar" -> state.library.grammarLessons.firstOrNull { it.id == id }
                            ?.let { LearnDetailTarget.GrammarChapter(it) }
                        "intellectual", "gk" -> state.library.intellectualTopics.firstOrNull { it.id == id }
                            ?.let { LearnDetailTarget.IntellectualEssay(it) }
                        "sanatan", "sanatan wisdom" -> state.library.sanatanLessons.firstOrNull { it.id == id }
                            ?.let { LearnDetailTarget.SanatanStudy(it) }
                        "synonyms" -> LearnDetailTarget.SynonymsTrack
                        "antonyms" -> LearnDetailTarget.AntonymsTrack
                        else -> null
                    }
                }
                if (resumeTarget != null) {
                    Surface(
                        shape = VdaaCorners.large,
                        color = VdaaSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.openLearnDetail(resumeTarget) }
                            .testTag("learn_continue_learning_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = VdaaAccent.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Continue learning", tint = VdaaAccent)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Continue",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = state.profile.lastOpenedTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = state.profile.lastOpenedCategory,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextMuted,
                                    maxLines = 1
                                )
                            }
                            BadgePill("Resume", VdaaAccent)
                        }
                    }
                }
            }
        }

        if ((assignment?.vocabShortageCount ?: 0) > 0) {
            item {
                Surface(
                    shape = VdaaCorners.medium,
                    color = VdaaGold.copy(alpha = 0.14f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = VdaaGold)
                        Text(
                            text = "Only ${todayWords.size} new ${state.profile.levelFor(LearnCategoryKey.VOCAB).label} words are left. Try another level or see all words.",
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
                Text("Five words for today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = onOpenVocab, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("All words", style = MaterialTheme.typography.labelSmall)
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
                Text("Words to revise", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = VdaaGold)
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
                    badge = "Ideas",
                    title = todayIntel.title,
                    subtitle = todayIntel.explanation,
                    accentColor = VdaaAccent,
                    onLearn = { viewModel.openLearnDetail(LearnDetailTarget.IntellectualEssay(todayIntel)) }
                )
            }
        }

        if (todaySanatan != null) {
            item {
                PreviewHighlightCard(
                    badge = "Sanatan wisdom",
                    title = todaySanatan.title,
                    subtitle = todaySanatan.hindiMeaning,
                    accentColor = VdaaGold,
                    onLearn = { viewModel.openLearnDetail(LearnDetailTarget.SanatanStudy(todaySanatan)) }
                )
            }
        }

        item {
            PreviewHighlightCard(
                badge = "Synonyms and antonyms",
                title = "Practise words that match and words that differ",
                subtitle = "Short tests with 10 questions each.",
                accentColor = VdaaAccent,
                onLearn = onOpenSynAnt
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = onOpenGrammar,
                    modifier = Modifier.weight(1f).testTag("learn_today_grammar_shortcut")
                ) { Text("Grammar") }
                Button(
                    onClick = onOpenTests,
                    modifier = Modifier.weight(1f).testTag("learn_open_weekly_test_shortcut")
                ) { Text("All tests") }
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
                shape = VdaaCorners.large,
                color = VdaaSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("English grammar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        BadgePill("$doneCount/${grammarTests.size} tests", VdaaTeal)
                    }
                    Text(
                        "Open a chapter to read the lesson, then take its short tests.",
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
                label = "Your grammar level",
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
                shape = VdaaCorners.pill,
                border = null,
                colors = vdaaChipColors(),
                selected = subTab == 0,
                onClick = { onSelectSubTab(0) },
                leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("Ideas") },
                modifier = Modifier.testTag("learn_wisdom_intellectual_chip")
            )
            FilterChip(
                shape = VdaaCorners.pill,
                border = null,
                colors = vdaaChipColors(),
                selected = subTab == 1,
                onClick = { onSelectSubTab(1) },
                leadingIcon = { Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("Sanatan wisdom") },
                modifier = Modifier.testTag("learn_wisdom_sanatan_chip")
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    shape = VdaaCorners.pill,
                    border = null,
                    colors = vdaaChipColors(),
                    selected = levelFilter == null,
                    onClick = { levelFilter = null },
                    label = { Text("All levels", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("learn_wisdom_level_all")
                )
            }
            items(LearnLevel.entries) { lvl ->
                FilterChip(
                    shape = VdaaCorners.pill,
                    border = null,
                    colors = vdaaChipColors(),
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
                    shape = VdaaCorners.pill,
                    border = null,
                    colors = vdaaChipColors(),
                    selected = selected == lvl,
                    onClick = { onSelect(lvl) },
                    label = { Text(lvl.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}
