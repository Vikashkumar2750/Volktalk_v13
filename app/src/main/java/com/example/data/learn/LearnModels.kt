package com.example.data.learn

import com.google.firebase.Timestamp

enum class LearnLevel(val wire: String, val label: String) {
    BEGINNER("beginner", "Beginner"),
    INTERMEDIATE("intermediate", "Intermediate"),
    ADVANCED("advanced", "Advanced");

    companion object {
        fun fromWire(value: String?): LearnLevel =
            entries.firstOrNull { it.wire.equals(value?.trim(), ignoreCase = true) } ?: BEGINNER
    }
}

enum class LearnContentStatus(val wire: String, val label: String) {
    DRAFT("draft", "Draft"),
    APPROVED("approved", "Approved"),
    SCHEDULED("scheduled", "Scheduled"),
    ARCHIVED("archived", "Archived");

    companion object {
        fun fromWire(value: String?): LearnContentStatus =
            entries.firstOrNull { it.wire.equals(value?.trim(), ignoreCase = true) } ?: DRAFT
    }
}

enum class LearnCategoryKey(val wire: String, val label: String) {
    VOCAB("vocab", "Vocabulary"),
    GRAMMAR("grammar", "Grammar"),
    INTELLECTUAL("intellectual", "Intellectual"),
    SANATAN("sanatan", "Sanatan Wisdom");

    companion object {
        fun fromWire(value: String?): LearnCategoryKey =
            entries.firstOrNull { it.wire.equals(value?.trim(), ignoreCase = true) } ?: VOCAB
    }
}

data class LearnEmbeddedQuestion(
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val explanation: String = ""
)

data class LearnVocabWord(
    val id: String = "",
    val word: String = "",
    val pronunciation: String = "",
    val englishMeaning: String = "",
    val hindiMeaning: String = "",
    val partOfSpeech: String = "verb",
    val level: String = LearnLevel.BEGINNER.wire,
    val examples: List<String> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val commonMistake: String = "",
    val practiceQuestion: String = "",
    val practiceOptions: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val practiceExplanation: String = "",
    val status: String = LearnContentStatus.APPROVED.wire,
    val publishDate: String = "2026-01-01",
    val version: Int = 1,
    val updatedAt: Timestamp? = null
)

data class LearnGrammarLesson(
    val id: String = "",
    val chapterOrder: Int = 1,
    val topic: String = "",
    val level: String = LearnLevel.BEGINNER.wire,
    val englishExplanation: String = "",
    val hindiExplanation: String = "",
    val rules: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val commonMistakes: List<String> = emptyList(),
    val dailyApplications: List<String> = emptyList(),
    val exercisePrompt: String = "",
    val exerciseAnswer: String = "",
    val status: String = LearnContentStatus.APPROVED.wire,
    val publishDate: String = "2026-01-01",
    val version: Int = 1,
    val updatedAt: Timestamp? = null
)

data class LearnIntellectualTopic(
    val id: String = "",
    val title: String = "",
    val topicCategory: String = "General Knowledge",
    val level: String = LearnLevel.BEGINNER.wire,
    val explanation: String = "",
    val facts: List<String> = emptyList(),
    val practicalApplication: String = "",
    val questions: List<LearnEmbeddedQuestion> = emptyList(),
    val sourceReference: String = "",
    val status: String = LearnContentStatus.APPROVED.wire,
    val publishDate: String = "2026-01-01",
    val version: Int = 1,
    val updatedAt: Timestamp? = null
)

data class LearnSanatanLesson(
    val id: String = "",
    val title: String = "",
    val sourceScripture: String = "",
    val reference: String = "",
    val originalSanskrit: String = "",
    val hindiMeaning: String = "",
    val englishExplanation: String = "",
    val commentaryNote: String = "",
    val practicalApplication: String = "",
    val takeaways: List<String> = emptyList(),
    val questions: List<LearnEmbeddedQuestion> = emptyList(),
    val sourceEdition: String = "",
    val verified: Boolean = true,
    val level: String = LearnLevel.BEGINNER.wire,
    val status: String = LearnContentStatus.APPROVED.wire,
    val publishDate: String = "2026-01-01",
    val version: Int = 1,
    val updatedAt: Timestamp? = null
)

data class LearnQuestion(
    val id: String = "",
    val category: String = "vocab",
    val questionType: String = "meaning",
    val linkedItemId: String = "",
    val level: String = LearnLevel.BEGINNER.wire,
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val explanation: String = "",
    val status: String = LearnContentStatus.APPROVED.wire,
    val publishDate: String = "2026-01-01",
    val version: Int = 1,
    val updatedAt: Timestamp? = null
)

data class LearnSourceRef(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val authorOrEdition: String = "",
    val notes: String = ""
)

data class LearnUserProfile(
    val userId: String = "",
    val categoryLevels: Map<String, String> = mapOf(
        LearnCategoryKey.VOCAB.wire to LearnLevel.BEGINNER.wire,
        LearnCategoryKey.GRAMMAR.wire to LearnLevel.BEGINNER.wire,
        LearnCategoryKey.INTELLECTUAL.wire to LearnLevel.BEGINNER.wire,
        LearnCategoryKey.SANATAN.wire to LearnLevel.BEGINNER.wire
    ),
    val dailyStreak: Int = 0,
    val lastStudyDate: String = "",
    val learnedWordIds: List<String> = emptyList(),
    val completedGrammarIds: List<String> = emptyList(),
    val completedIntellectualIds: List<String> = emptyList(),
    val completedSanatanIds: List<String> = emptyList(),
    val completedTestIds: List<String> = emptyList(),
    val testScores: Map<String, Int> = emptyMap(),
    val bookmarkedIds: List<String> = emptyList(),
    val weakWordIds: List<String> = emptyList(),
    val revisionQueueIds: List<String> = emptyList(),
    val totalTestsAttempted: Int = 0,
    val totalScorePercentSum: Int = 0,
    val totalStudySeconds: Long = 0L,
    val todayStudyDate: String = "",
    val todayStudySeconds: Int = 0,
    val totalQuestionsAnswered: Int = 0,
    val totalQuestionsCorrect: Int = 0,
    val todayQuestionsAnswered: Int = 0,
    val categoryAttempted: Map<String, Int> = emptyMap(),
    val categoryCorrect: Map<String, Int> = emptyMap(),
    val lastOpenedCategory: String = "",
    val lastOpenedTopicId: String = "",
    val lastOpenedTitle: String = "",
    val failedTestIds: List<String> = emptyList(),
    val updatedAt: Timestamp? = null
) {
    fun levelFor(category: LearnCategoryKey): LearnLevel =
        LearnLevel.fromWire(categoryLevels[category.wire])

    val averageScorePercent: Int
        get() = if (totalTestsAttempted <= 0) 0 else totalScorePercentSum / totalTestsAttempted

    val overallAccuracyPercent: Int
        get() = if (totalQuestionsAnswered <= 0) 0 else (totalQuestionsCorrect * 100) / totalQuestionsAnswered

    fun accuracyFor(categoryKey: String): Int {
        val total = categoryAttempted[categoryKey] ?: 0
        if (total <= 0) return 0
        val ok = categoryCorrect[categoryKey] ?: 0
        return (ok * 100) / total
    }

    fun suggestedLevelUpgrade(category: LearnCategoryKey): LearnLevel? {
        val current = levelFor(category)
        val statKeys = when (category) {
            LearnCategoryKey.VOCAB -> listOf("vocab", "synonyms", "antonyms")
            LearnCategoryKey.GRAMMAR -> listOf("grammar")
            LearnCategoryKey.INTELLECTUAL -> listOf("gk")
            LearnCategoryKey.SANATAN -> listOf("sanatan")
        }
        val attempted = statKeys.sumOf { categoryAttempted[it] ?: 0 }
        val correct = statKeys.sumOf { categoryCorrect[it] ?: 0 }
        val pct = if (attempted <= 0) 0 else (correct * 100) / attempted
        return when {
            current == LearnLevel.BEGINNER && attempted >= 20 && pct >= 85 -> LearnLevel.INTERMEDIATE
            current == LearnLevel.INTERMEDIATE && attempted >= 30 && pct >= 85 -> LearnLevel.ADVANCED
            else -> null
        }
    }

    fun effectiveTodayStudySeconds(todayIso: String): Int =
        if (todayStudyDate == todayIso) todayStudySeconds else 0

    fun effectiveTodayQuestionsAnswered(todayIso: String): Int =
        if (todayStudyDate == todayIso) todayQuestionsAnswered else 0
}

object LearnQuestionTiming {
    const val PASSING_PERCENT = 60
    const val WORD_AUTO_COMPLETE_SEC = 15
    const val LESSON_AUTO_COMPLETE_SEC = 25

    fun secondsFor(category: String, level: String): Int {
        val lvl = LearnLevel.fromWire(level)
        return when (category.lowercase()) {
            "vocab" -> when (lvl) {
                LearnLevel.BEGINNER -> 20
                LearnLevel.INTERMEDIATE -> 22
                LearnLevel.ADVANCED -> 26
            }
            "synonyms", "antonyms" -> when (lvl) {
                LearnLevel.BEGINNER -> 18
                LearnLevel.INTERMEDIATE -> 20
                LearnLevel.ADVANCED -> 24
            }
            "grammar" -> when (lvl) {
                LearnLevel.BEGINNER -> 24
                LearnLevel.INTERMEDIATE -> 28
                LearnLevel.ADVANCED -> 32
            }
            "gk" -> when (lvl) {
                LearnLevel.BEGINNER -> 26
                LearnLevel.INTERMEDIATE -> 30
                LearnLevel.ADVANCED -> 35
            }
            "sanatan" -> when (lvl) {
                LearnLevel.BEGINNER -> 28
                LearnLevel.INTERMEDIATE -> 32
                LearnLevel.ADVANCED -> 38
            }
            else -> 25
        }
    }

    fun totalSecondsFor(questions: List<LearnQuestion>): Int =
        questions.sumOf { secondsFor(it.category, it.level) }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return if (m > 0) "${m}m ${s.toString().padStart(2, '0')}s" else "${s}s"
    }

    fun formatClock(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }
}

data class LearnTestDefinition(
    val id: String,
    val category: String,
    val testNumber: Int,
    val title: String,
    val subtitle: String,
    val questions: List<LearnQuestion>,
    val passingPercent: Int = LearnQuestionTiming.PASSING_PERCENT,
    val estimatedSeconds: Int = LearnQuestionTiming.totalSecondsFor(questions)
)

sealed interface LearnDetailTarget {
    data class VocabWord(val word: LearnVocabWord) : LearnDetailTarget
    data object VocabTrack : LearnDetailTarget
    data class GrammarChapter(val lesson: LearnGrammarLesson) : LearnDetailTarget
    data class IntellectualEssay(val topic: LearnIntellectualTopic) : LearnDetailTarget
    data class SanatanStudy(val lesson: LearnSanatanLesson) : LearnDetailTarget
    data object SynonymsTrack : LearnDetailTarget
    data object AntonymsTrack : LearnDetailTarget
}

data class LearnDailyAssignment(
    val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val vocabWordIds: List<String> = emptyList(),
    val completedWordIds: List<String> = emptyList(),
    val revisionWordIds: List<String> = emptyList(),
    val intellectualTopicId: String = "",
    val sanatanLessonId: String = "",
    val vocabShortageCount: Int = 0,
    val updatedAt: Timestamp? = null
)

data class LearnWeeklyTestAttempt(
    val id: String = "",
    val userId: String = "",
    val testType: String = "weekly_vocab",
    val weekKey: String = "",
    val questionIds: List<String> = emptyList(),
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val score: Int = 0,
    val totalQuestions: Int = 0,
    val percentage: Int = 0,
    val incorrectQuestionIds: List<String> = emptyList(),
    val shortageNote: String = "",
    val completedAtIso: String = "",
    val updatedAt: Timestamp? = null
)

data class LearnContentVersion(
    val id: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val versionNumber: Int = 1,
    val summary: String = "",
    val snapshotJson: String = "",
    val editedByEmail: String = "",
    val createdAt: Timestamp? = null
)

data class ContentShortageAlert(
    val categoryLabel: String,
    val approvedCount: Int,
    val targetCount: Int,
    val isLow: Boolean,
    val note: String
)

data class BulkImportRowError(
    val rowNumber: Int,
    val identifier: String,
    val message: String
)

data class BulkImportPreview<T>(
    val entityType: String,
    val totalRows: Int,
    val validItems: List<T>,
    val duplicateCount: Int,
    val errors: List<BulkImportRowError>
)

data class BulkImportResult(
    val entityType: String,
    val totalRecords: Int,
    val successfulRecords: Int,
    val duplicateRecords: Int,
    val failedRecords: Int,
    val errors: List<BulkImportRowError>
)

object LearnContentTargets {
    const val VOCAB_WORDS = 1_000
    const val GRAMMAR_LESSONS = 24
    const val INTELLECTUAL_TOPICS = 24
    const val SANATAN_LESSONS = 24
    const val VOCAB_QUESTIONS = 1_000
    const val GRAMMAR_QUESTIONS = 700
    const val GK_QUESTIONS = 360
    const val SANATAN_QUESTIONS = 360
    const val SYNONYMS_QUESTIONS = 350
    const val ANTONYMS_QUESTIONS = 350
    const val GRAMMAR_TEST_COUNT = 70
    const val VOCAB_TEST_COUNT = 100
    const val FIXED_TEST_SIZE = 10
}
