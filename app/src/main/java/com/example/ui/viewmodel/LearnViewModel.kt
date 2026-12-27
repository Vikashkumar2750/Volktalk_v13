package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.learn.BulkImportPreview
import com.example.data.learn.BulkImportResult
import com.example.data.learn.ContentShortageAlert
import com.example.data.learn.LearnBulkImportParser
import com.example.data.learn.LearnCategoryKey
import com.example.data.learn.LearnContentStatus
import com.example.data.learn.LearnContentVersion
import com.example.data.learn.LearnDailyAssignment
import com.example.data.learn.LearnDistributionEngine
import com.example.data.learn.LearnGrammarLesson
import com.example.data.learn.LearnIntellectualTopic
import com.example.data.learn.LearnLevel
import com.example.data.learn.LearnQuestion
import com.example.data.learn.LearnRepository
import com.example.data.learn.LearnSanatanLesson
import com.example.data.learn.LearnDetailTarget
import com.example.data.learn.LearnQuestionTiming
import com.example.data.learn.LearnTestDefinition
import com.example.data.learn.LearnUserProfile
import com.example.data.learn.LearnVocabWord
import com.example.data.learn.LearnWeeklyTestAttempt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ActiveLearnTestState(
    val testType: String,
    val title: String,
    val questions: List<LearnQuestion>,
    val shortageNote: String,
    val fixedTestId: String? = null,
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val currentIndex: Int = 0,
    val questionTimeLimitSec: Int = 25,
    val remainingQuestionSec: Int = 25,
    val totalTimeLimitSec: Int = 250,
    val totalElapsedSec: Int = 0,
    val timedOutQuestionIds: Set<String> = emptySet(),
    val submitted: Boolean = false,
    val score: Int = 0,
    val percentage: Int = 0,
    val passed: Boolean = false,
    val passingPercent: Int = LearnQuestionTiming.PASSING_PERCENT,
    val incorrectQuestionIds: List<String> = emptyList()
) {
    val currentQuestion: LearnQuestion?
        get() = questions.getOrNull(currentIndex)
}

data class LearnUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val library: LearnRepository.LearnLibrarySnapshot = LearnRepository.LearnLibrarySnapshot(),
    val profile: LearnUserProfile = LearnUserProfile(),
    val todayAssignment: LearnDailyAssignment? = null,
    val recentAssignments: List<LearnDailyAssignment> = emptyList(),
    val testHistory: List<LearnWeeklyTestAttempt> = emptyList(),
    val activeDetail: LearnDetailTarget? = null,
    val activeTest: ActiveLearnTestState? = null,
    val shortageAlerts: List<ContentShortageAlert> = emptyList(),
    val versionHistory: List<LearnContentVersion> = emptyList(),
    val bulkPreview: BulkImportPreview<LearnVocabWord>? = null,
    val lastBulkResult: BulkImportResult? = null,
    val isAdminBusy: Boolean = false
)

class LearnViewModel(
    private val repository: LearnRepository,
    private val currentUserId: String,
    private val isAdmin: Boolean,
    private val adminEmail: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(LearnUiState())
    val uiState: StateFlow<LearnUiState> = _uiState.asStateFlow()
    private var autoSeedAttempted = false
    private var lastHeartbeatSaveMs = 0L
    private val trackedPracticeQuestionIds = mutableSetOf<String>()

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val libRes = repository.loadLibrary(isAdmin = isAdmin)
            val profRes = repository.loadUserProfile(currentUserId)
            val historyRes = repository.loadTestHistory(currentUserId)
            val assignListRes = repository.loadRecentAssignments(currentUserId)

            val lib = libRes.getOrElse {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = it.message ?: "Failed to load Learn & Grow library."
                )
                return@launch
            }
            val profile = profRes.getOrDefault(LearnUserProfile(userId = currentUserId))
            val recentAssigns = assignListRes.getOrDefault(emptyList())
            val todayIso = LearnDistributionEngine.todayIso()
            val recentWordIds = recentAssigns
                .filter { it.dateIso != todayIso }
                .take(7)
                .flatMap { it.vocabWordIds }
                .toSet()

            val todayAssign = if (lib.isEmpty) {
                null
            } else {
                repository.loadOrCreateDailyAssignment(
                    uid = currentUserId,
                    dateIso = todayIso,
                    profile = profile,
                    library = lib,
                    recentAssignedWordIds = recentWordIds
                ).getOrNull() ?: LearnDistributionEngine.selectDailyContent(
                    userId = currentUserId,
                    dateIso = todayIso,
                    profile = profile,
                    allVocab = lib.vocabWords,
                    allIntellectual = lib.intellectualTopics,
                    allSanatan = lib.sanatanLessons,
                    recentAssignedWordIds = recentWordIds
                ).let { pick ->
                    LearnDailyAssignment(
                        id = "${currentUserId}_$todayIso",
                        userId = currentUserId,
                        dateIso = todayIso,
                        vocabWordIds = pick.vocabWords.map { it.id },
                        completedWordIds = emptyList(),
                        revisionWordIds = pick.revisionWordIds,
                        intellectualTopicId = pick.intellectualTopic?.id.orEmpty(),
                        sanatanLessonId = pick.sanatanLesson?.id.orEmpty(),
                        vocabShortageCount = pick.shortageCount
                    )
                }
            }

            val alerts = LearnDistributionEngine.computeShortageAlerts(
                vocab = lib.vocabWords,
                grammar = lib.grammarLessons,
                intellectual = lib.intellectualTopics,
                sanatan = lib.sanatanLessons,
                questions = lib.questions
            )
            val versions = if (isAdmin) repository.loadVersionHistory().getOrDefault(emptyList()) else emptyList()

            _uiState.value = _uiState.value.copy(
                isLoading = false,
                library = lib,
                profile = profile,
                todayAssignment = todayAssign,
                recentAssignments = recentAssigns,
                testHistory = historyRes.getOrDefault(emptyList()),
                shortageAlerts = alerts,
                versionHistory = versions
            )

            // Only auto-seed if Firestore is completely empty for an authorized admin.
            // Bundled v4 content merges immediately under Firestore overrides so Super Admin edits
            // always win without spamming 4,200 writes silently on every app open.
            if (isAdmin && !autoSeedAttempted && lib.isBundledFallback) {
                autoSeedAttempted = true
                seedStarterLibrary()
            }
        }
    }

    fun clearFeedback() {
        _uiState.value = _uiState.value.copy(feedbackMessage = null, errorMessage = null)
    }

    fun setCategoryLevel(category: LearnCategoryKey, level: LearnLevel) {
        val current = _uiState.value.profile
        val updatedLevels = current.categoryLevels.toMutableMap().apply {
            put(category.wire, level.wire)
        }
        val updated = current.copy(categoryLevels = updatedLevels)
        _uiState.value = _uiState.value.copy(profile = updated, feedbackMessage = "${category.label} level set to ${level.label}.")
        viewModelScope.launch { repository.saveUserProfile(updated) }
    }

    fun markWordLearned(wordId: String) {
        val state = _uiState.value
        val todayIso = LearnDistributionEngine.todayIso()
        val updatedProfile = touchStreak(state.profile, todayIso).let { p ->
            p.copy(learnedWordIds = (p.learnedWordIds + wordId).distinct())
        }
        val updatedAssign = state.todayAssignment?.let { a ->
            a.copy(completedWordIds = (a.completedWordIds + wordId).distinct())
        }
        _uiState.value = state.copy(
            profile = updatedProfile,
            todayAssignment = updatedAssign,
            feedbackMessage = "Word marked as learned."
        )
        viewModelScope.launch {
            repository.saveUserProfile(updatedProfile)
            if (updatedAssign != null) repository.saveDailyAssignmentProgress(updatedAssign)
        }
    }

    fun toggleBookmark(itemId: String) {
        val current = _uiState.value.profile
        val nextList = if (itemId in current.bookmarkedIds) {
            current.bookmarkedIds - itemId
        } else {
            current.bookmarkedIds + itemId
        }
        val updated = current.copy(bookmarkedIds = nextList)
        _uiState.value = _uiState.value.copy(profile = updated)
        viewModelScope.launch { repository.saveUserProfile(updated) }
    }

    fun completeGrammarLesson(lessonId: String) {
        val current = _uiState.value.profile
        val updated = touchStreak(current, LearnDistributionEngine.todayIso()).let {
            it.copy(completedGrammarIds = (it.completedGrammarIds + lessonId).distinct())
        }
        _uiState.value = _uiState.value.copy(profile = updated, feedbackMessage = "Grammar lesson completed.")
        viewModelScope.launch { repository.saveUserProfile(updated) }
    }

    fun completeIntellectualTopic(topicId: String) {
        val current = _uiState.value.profile
        val updated = touchStreak(current, LearnDistributionEngine.todayIso()).let {
            it.copy(completedIntellectualIds = (it.completedIntellectualIds + topicId).distinct())
        }
        _uiState.value = _uiState.value.copy(profile = updated, feedbackMessage = "Topic completed.")
        viewModelScope.launch { repository.saveUserProfile(updated) }
    }

    fun completeSanatanLesson(lessonId: String) {
        val current = _uiState.value.profile
        val updated = touchStreak(current, LearnDistributionEngine.todayIso()).let {
            it.copy(completedSanatanIds = (it.completedSanatanIds + lessonId).distinct())
        }
        _uiState.value = _uiState.value.copy(profile = updated, feedbackMessage = "Lesson marked as read.")
        viewModelScope.launch { repository.saveUserProfile(updated) }
    }

    /**
     * Auto-tracks passive study reading time, remembers Continue Learning target,
     * and automatically marks lessons/words learned once threshold is reached.
     */
    fun recordStudyHeartbeat(
        itemType: String,
        itemId: String,
        title: String,
        categoryLabel: String,
        deltaSeconds: Int,
        autoComplete: Boolean = false,
        forcePersist: Boolean = false
    ) {
        if (deltaSeconds <= 0 && !autoComplete && !forcePersist) return
        val state = _uiState.value
        val todayIso = LearnDistributionEngine.todayIso()
        val prev = state.profile
        val baseTodaySec = if (prev.todayStudyDate == todayIso) prev.todayStudySeconds else 0
        val baseTodayQs = if (prev.todayStudyDate == todayIso) prev.todayQuestionsAnswered else 0

        var newlyAutoCompleted = false
        var nextLearned = prev.learnedWordIds
        var nextGrammar = prev.completedGrammarIds
        var nextIntel = prev.completedIntellectualIds
        var nextSanatan = prev.completedSanatanIds
        var nextAssign = state.todayAssignment

        if (autoComplete && itemId.isNotBlank()) {
            when (itemType) {
                "vocab" -> if (itemId !in nextLearned) {
                    nextLearned = (nextLearned + itemId).distinct()
                    nextAssign = nextAssign?.let { a ->
                        a.copy(completedWordIds = (a.completedWordIds + itemId).distinct())
                    }
                    newlyAutoCompleted = true
                }
                "grammar" -> if (itemId !in nextGrammar) {
                    nextGrammar = (nextGrammar + itemId).distinct()
                    newlyAutoCompleted = true
                }
                "intellectual" -> if (itemId !in nextIntel) {
                    nextIntel = (nextIntel + itemId).distinct()
                    newlyAutoCompleted = true
                }
                "sanatan" -> if (itemId !in nextSanatan) {
                    nextSanatan = (nextSanatan + itemId).distinct()
                    newlyAutoCompleted = true
                }
            }
        }

        val updatedProfile = (if (deltaSeconds > 0 || newlyAutoCompleted) touchStreak(prev, todayIso) else prev).copy(
            totalStudySeconds = prev.totalStudySeconds + deltaSeconds.coerceAtLeast(0),
            todayStudyDate = todayIso,
            todayStudySeconds = baseTodaySec + deltaSeconds.coerceAtLeast(0),
            todayQuestionsAnswered = baseTodayQs,
            learnedWordIds = nextLearned,
            completedGrammarIds = nextGrammar,
            completedIntellectualIds = nextIntel,
            completedSanatanIds = nextSanatan,
            lastOpenedCategory = categoryLabel.ifBlank { prev.lastOpenedCategory },
            lastOpenedTopicId = itemId.ifBlank { prev.lastOpenedTopicId },
            lastOpenedTitle = title.ifBlank { prev.lastOpenedTitle }
        )

        _uiState.value = state.copy(
            profile = updatedProfile,
            todayAssignment = nextAssign
        )

        val now = System.currentTimeMillis()
        if (newlyAutoCompleted || forcePersist || now - lastHeartbeatSaveMs >= 15_000L) {
            lastHeartbeatSaveMs = now
            viewModelScope.launch {
                repository.saveUserProfile(updatedProfile)
                if (newlyAutoCompleted && nextAssign != null && itemType == "vocab") {
                    repository.saveDailyAssignmentProgress(nextAssign)
                }
            }
        }
    }

    /**
     * Auto-tracks every individual practice MCQ attempt from topic detail pages:
     * accuracy, daily answered count, streak, and adaptive weak/revision queue.
     */
    fun recordPracticeAnswer(question: LearnQuestion, selectedIndex: Int) {
        if (question.id.isNotBlank() && !trackedPracticeQuestionIds.add(question.id)) {
            return
        }
        val state = _uiState.value
        val todayIso = LearnDistributionEngine.todayIso()
        val prev = state.profile
        val isCorrect = selectedIndex == question.correctOptionIndex
        val catKey = question.category.lowercase()
        val nextCatAttempted = prev.categoryAttempted.toMutableMap().apply {
            put(catKey, (get(catKey) ?: 0) + 1)
        }
        val nextCatCorrect = prev.categoryCorrect.toMutableMap().apply {
            if (isCorrect) put(catKey, (get(catKey) ?: 0) + 1)
        }
        val baseTodayQs = if (prev.todayStudyDate == todayIso) prev.todayQuestionsAnswered else 0
        val baseTodaySec = if (prev.todayStudyDate == todayIso) prev.todayStudySeconds else 0

        val linked = question.linkedItemId
        val nextWeak = when {
            linked.isBlank() -> prev.weakWordIds
            isCorrect -> prev.weakWordIds - linked
            else -> (prev.weakWordIds + linked).distinct()
        }
        val nextRevision = when {
            linked.isBlank() -> prev.revisionQueueIds
            isCorrect -> prev.revisionQueueIds - linked
            else -> (prev.revisionQueueIds + linked).distinct()
        }

        val updatedProfile = touchStreak(prev, todayIso).copy(
            todayStudyDate = todayIso,
            todayStudySeconds = baseTodaySec,
            totalQuestionsAnswered = prev.totalQuestionsAnswered + 1,
            totalQuestionsCorrect = prev.totalQuestionsCorrect + if (isCorrect) 1 else 0,
            todayQuestionsAnswered = baseTodayQs + 1,
            categoryAttempted = nextCatAttempted,
            categoryCorrect = nextCatCorrect,
            weakWordIds = nextWeak,
            revisionQueueIds = nextRevision
        )
        _uiState.value = state.copy(profile = updatedProfile)
        viewModelScope.launch { repository.saveUserProfile(updatedProfile) }
    }

    private fun buildActiveTestState(
        testType: String,
        title: String,
        questions: List<LearnQuestion>,
        shortageNote: String,
        fixedTestId: String? = null
    ): ActiveLearnTestState {
        val firstLimit = questions.firstOrNull()?.let {
            LearnQuestionTiming.secondsFor(it.category, it.level)
        } ?: 25
        val totalLimit = LearnQuestionTiming.totalSecondsFor(questions).coerceAtLeast(firstLimit)
        return ActiveLearnTestState(
            testType = testType,
            title = title,
            questions = questions,
            shortageNote = shortageNote,
            fixedTestId = fixedTestId,
            currentIndex = 0,
            questionTimeLimitSec = firstLimit,
            remainingQuestionSec = firstLimit,
            totalTimeLimitSec = totalLimit,
            totalElapsedSec = 0,
            passingPercent = LearnQuestionTiming.PASSING_PERCENT
        )
    }

    fun startWeeklyVocabTest() {
        val state = _uiState.value
        val weekWordIds = state.recentAssignments.take(7).flatMap { it.vocabWordIds }.toSet() +
            (state.todayAssignment?.vocabWordIds ?: emptyList())
        val generated = LearnDistributionEngine.buildWeeklyVocabTest(
            assignedWordIds = weekWordIds,
            allQuestions = state.library.questions,
            dateIso = LearnDistributionEngine.todayIso()
        )
        _uiState.value = state.copy(
            activeTest = buildActiveTestState(
                testType = generated.testType,
                title = "Weekly Vocabulary Test",
                questions = generated.questions,
                shortageNote = generated.shortageNote
            )
        )
    }

    fun openLearnDetail(target: LearnDetailTarget) {
        _uiState.value = _uiState.value.copy(activeDetail = target)
    }

    fun closeLearnDetail() {
        _uiState.value = _uiState.value.copy(activeDetail = null)
    }

    fun startFixedTest(testDef: LearnTestDefinition) {
        _uiState.value = _uiState.value.copy(
            activeTest = buildActiveTestState(
                testType = "fixed_${testDef.category}",
                title = testDef.title,
                questions = testDef.questions,
                shortageNote = "",
                fixedTestId = testDef.id
            )
        )
    }

    fun startGrammarAssessment() {
        val state = _uiState.value
        val generated = LearnDistributionEngine.buildGrammarAssessment(
            completedGrammarIds = state.profile.completedGrammarIds.toSet(),
            allQuestions = state.library.questions,
            dateIso = LearnDistributionEngine.todayIso()
        )
        _uiState.value = state.copy(
            activeTest = buildActiveTestState(
                testType = generated.testType,
                title = "Grammar Assessment",
                questions = generated.questions,
                shortageNote = generated.shortageNote
            )
        )
    }

    fun selectTestAnswer(questionId: String, optionIndex: Int) {
        val test = _uiState.value.activeTest ?: return
        if (test.submitted) return
        if (questionId in test.selectedAnswers || questionId in test.timedOutQuestionIds) return
        _uiState.value = _uiState.value.copy(
            activeTest = test.copy(selectedAnswers = test.selectedAnswers + (questionId to optionIndex))
        )
    }

    fun tickTestTimer() {
        val test = _uiState.value.activeTest ?: return
        if (test.submitted) return
        val currentQ = test.currentQuestion ?: return
        val alreadyAnswered = currentQ.id in test.selectedAnswers || currentQ.id in test.timedOutQuestionIds
        val nextQSec = if (alreadyAnswered) test.remainingQuestionSec else (test.remainingQuestionSec - 1).coerceAtLeast(0)
        val nextTotalElapsed = test.totalElapsedSec + 1
        _uiState.value = _uiState.value.copy(
            activeTest = test.copy(
                remainingQuestionSec = nextQSec,
                totalElapsedSec = nextTotalElapsed
            )
        )
    }

    fun timeoutCurrentQuestion() {
        val test = _uiState.value.activeTest ?: return
        if (test.submitted) return
        val currentQ = test.currentQuestion ?: return
        if (currentQ.id in test.selectedAnswers || currentQ.id in test.timedOutQuestionIds) return
        _uiState.value = _uiState.value.copy(
            activeTest = test.copy(
                remainingQuestionSec = 0,
                timedOutQuestionIds = test.timedOutQuestionIds + currentQ.id
            )
        )
    }

    fun advanceTestQuestion() {
        val test = _uiState.value.activeTest ?: return
        if (test.submitted) return
        val nextIdx = test.currentIndex + 1
        if (nextIdx >= test.questions.size) {
            submitActiveTest()
            return
        }
        val nextQ = test.questions[nextIdx]
        val nextLimit = LearnQuestionTiming.secondsFor(nextQ.category, nextQ.level)
        _uiState.value = _uiState.value.copy(
            activeTest = test.copy(
                currentIndex = nextIdx,
                questionTimeLimitSec = nextLimit,
                remainingQuestionSec = nextLimit
            )
        )
    }

    fun submitActiveTest() {
        val state = _uiState.value
        val test = state.activeTest ?: return
        if (test.submitted || test.questions.isEmpty()) return

        val (correct, pct, incorrectIds) = LearnDistributionEngine.evaluateTest(test.questions, test.selectedAnswers)
        val passed = pct >= test.passingPercent
        val completedTest = test.copy(
            submitted = true,
            score = correct,
            percentage = pct,
            passed = passed,
            incorrectQuestionIds = incorrectIds
        )
        val wrongLinks = test.questions
            .filter { it.id in incorrectIds && it.linkedItemId.isNotBlank() }
            .map { it.linkedItemId }
            .toSet()
        val rightLinks = test.questions
            .filter { it.id !in incorrectIds && it.linkedItemId.isNotBlank() }
            .map { it.linkedItemId }
            .toSet()

        val todayIso = LearnDistributionEngine.todayIso()
        val prev = state.profile
        val nextCatAttempted = prev.categoryAttempted.toMutableMap()
        val nextCatCorrect = prev.categoryCorrect.toMutableMap()
        test.questions.forEach { q ->
            val key = q.category.lowercase()
            nextCatAttempted[key] = (nextCatAttempted[key] ?: 0) + 1
            if (q.id !in incorrectIds) {
                nextCatCorrect[key] = (nextCatCorrect[key] ?: 0) + 1
            }
        }
        val baseTodaySec = if (prev.todayStudyDate == todayIso) prev.todayStudySeconds else 0
        val baseTodayQs = if (prev.todayStudyDate == todayIso) prev.todayQuestionsAnswered else 0

        val nextCompletedTests = if (test.fixedTestId != null && passed) {
            (prev.completedTestIds + test.fixedTestId).distinct()
        } else {
            prev.completedTestIds
        }
        val nextFailedTests = when {
            test.fixedTestId == null -> prev.failedTestIds
            passed -> prev.failedTestIds - test.fixedTestId
            test.fixedTestId in prev.completedTestIds -> prev.failedTestIds
            else -> (prev.failedTestIds + test.fixedTestId).distinct()
        }
        val prevBestScore = test.fixedTestId?.let { prev.testScores[it] } ?: -1
        val nextScores = if (test.fixedTestId != null && correct >= prevBestScore) {
            prev.testScores + (test.fixedTestId to correct)
        } else {
            prev.testScores
        }

        val updatedProfile = touchStreak(prev, todayIso).copy(
            completedTestIds = nextCompletedTests,
            failedTestIds = nextFailedTests,
            testScores = nextScores,
            weakWordIds = ((prev.weakWordIds - rightLinks) + wrongLinks).distinct(),
            revisionQueueIds = ((prev.revisionQueueIds - rightLinks) + wrongLinks).distinct(),
            totalTestsAttempted = prev.totalTestsAttempted + 1,
            totalScorePercentSum = prev.totalScorePercentSum + pct,
            totalStudySeconds = prev.totalStudySeconds + test.totalElapsedSec.coerceAtLeast(0),
            todayStudyDate = todayIso,
            todayStudySeconds = baseTodaySec + test.totalElapsedSec.coerceAtLeast(0),
            totalQuestionsAnswered = prev.totalQuestionsAnswered + test.questions.size,
            totalQuestionsCorrect = prev.totalQuestionsCorrect + correct,
            todayQuestionsAnswered = baseTodayQs + test.questions.size,
            categoryAttempted = nextCatAttempted,
            categoryCorrect = nextCatCorrect
        )
        val attempt = LearnWeeklyTestAttempt(
            id = "${test.testType}_${currentUserId}_${System.currentTimeMillis()}",
            userId = currentUserId,
            testType = test.testType,
            weekKey = LearnDistributionEngine.currentWeekKey(),
            questionIds = test.questions.map { it.id },
            selectedAnswers = test.selectedAnswers,
            score = correct,
            totalQuestions = test.questions.size,
            percentage = pct,
            incorrectQuestionIds = incorrectIds,
            shortageNote = test.shortageNote,
            completedAtIso = todayIso
        )
        val statusNote = when {
            passed -> " • Passed ✓"
            else -> " • Need ${test.passingPercent}% to pass"
        }
        _uiState.value = state.copy(
            activeTest = completedTest,
            profile = updatedProfile,
            testHistory = listOf(attempt) + state.testHistory,
            feedbackMessage = "Score: $correct/${test.questions.size} ($pct%)$statusNote"
        )
        viewModelScope.launch {
            repository.saveTestAttempt(attempt)
            repository.saveUserProfile(updatedProfile)
        }
    }

    fun closeActiveTest() {
        _uiState.value = _uiState.value.copy(activeTest = null)
    }

    // --- ADMIN ACTIONS ---

    fun seedStarterLibrary() {
        if (!isAdmin) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAdminBusy = true, errorMessage = null)
            val res = repository.seedStarterLibrary(adminEmail)
            res.onSuccess { count ->
                _uiState.value = _uiState.value.copy(
                    isAdminBusy = false,
                    feedbackMessage = "Synced $count verified v4 items into Firestore. Editable anytime in Super Admin."
                )
                refreshAll()
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAdminBusy = false,
                    errorMessage = err.message ?: "Failed to sync Master Pack to Firestore."
                )
            }
        }
    }

    private fun upgradeOutdatedMasterDocs(existingLibrary: LearnRepository.LearnLibrarySnapshot) {
        if (!isAdmin) return
        viewModelScope.launch {
            val res = repository.upgradeOutdatedMasterDocs(adminEmail, existingLibrary)
            res.onSuccess { upgradedCount ->
                if (upgradedCount > 0) {
                    _uiState.value = _uiState.value.copy(
                        feedbackMessage = "Upgraded $upgradedCount lessons/MCQs to deep v4 (manual edits preserved)."
                    )
                    refreshAll()
                }
            }
        }
    }

    fun saveManualVocabWord(word: LearnVocabWord) {
        if (!isAdmin) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAdminBusy = true, errorMessage = null)
            val res = repository.upsertVocabWord(word, adminEmail, "Added/edited via Admin CMS")
            res.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isAdminBusy = false,
                    feedbackMessage = "Saved '${word.word}' to Firestore."
                )
                refreshAll()
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAdminBusy = false,
                    errorMessage = err.message ?: "Could not save vocabulary word."
                )
            }
        }
    }

    fun updateItemStatus(entityType: String, itemId: String, status: LearnContentStatus, publishDate: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAdminBusy = true)
            val res = repository.updateItemStatus(entityType, itemId, status, publishDate, adminEmail)
            res.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isAdminBusy = false,
                    feedbackMessage = "Updated status to ${status.label}."
                )
                refreshAll()
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAdminBusy = false,
                    errorMessage = err.message ?: "Could not update status."
                )
            }
        }
    }

    fun previewBulkVocab(rawText: String) {
        val existingIds = _uiState.value.library.vocabWords.map { it.id }.toSet()
        val preview = LearnBulkImportParser.parseVocabImport(rawText, existingIds)
        _uiState.value = _uiState.value.copy(bulkPreview = preview, lastBulkResult = null)
    }

    fun commitBulkVocabImport() {
        val preview = _uiState.value.bulkPreview ?: return
        if (!isAdmin || preview.validItems.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAdminBusy = true)
            val res = repository.bulkImportVocab(preview.validItems, adminEmail)
            res.onSuccess { written ->
                val report = BulkImportResult(
                    entityType = "vocab",
                    totalRecords = preview.totalRows,
                    successfulRecords = written,
                    duplicateRecords = preview.duplicateCount,
                    failedRecords = (preview.errors.size - preview.duplicateCount).coerceAtLeast(0),
                    errors = preview.errors
                )
                _uiState.value = _uiState.value.copy(
                    isAdminBusy = false,
                    bulkPreview = null,
                    lastBulkResult = report,
                    feedbackMessage = "Imported $written words (${preview.duplicateCount} duplicates skipped)."
                )
                refreshAll()
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAdminBusy = false,
                    errorMessage = err.message ?: "Bulk import failed."
                )
            }
        }
    }

    private fun touchStreak(profile: LearnUserProfile, todayIso: String): LearnUserProfile {
        if (profile.lastStudyDate == todayIso) return profile
        return profile.copy(
            dailyStreak = profile.dailyStreak + 1,
            lastStudyDate = todayIso
        )
    }
}
