package com.example.data.learn

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Pure, deterministic, ZERO-AI content distribution engine.
 * - Filters strictly by approved status, publishDate <= todayIso, and user's per-category level.
 * - Never repeats recently learned/assigned vocabulary words unless the pool is exhausted (in which
 *   case it explicitly reports a content shortage rather than silently duplicating).
 * - Builds weekly vocabulary tests and chapter-gated grammar tests strictly from approved DB items.
 */
object LearnDistributionEngine {

    const val DAILY_WORD_TARGET = 5
    const val DEFAULT_WEEKLY_TEST_SIZE = 30

    fun todayIso(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(nowMs))
    }

    fun currentWeekKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(Locale.US).apply { timeInMillis = nowMs }
        val year = cal.get(Calendar.YEAR)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%d-W%02d", year, week)
    }

    fun isPublishedOn(status: String, publishDate: String, dateIso: String): Boolean {
        if (!status.equals(LearnContentStatus.APPROVED.wire, ignoreCase = true)) return false
        val normalized = publishDate.trim()
        return normalized.isBlank() || normalized <= dateIso
    }

    data class DailySelectionResult(
        val vocabWords: List<LearnVocabWord>,
        val shortageCount: Int,
        val revisionWordIds: List<String>,
        val intellectualTopic: LearnIntellectualTopic?,
        val sanatanLesson: LearnSanatanLesson?
    )

    fun selectDailyContent(
        userId: String,
        dateIso: String,
        profile: LearnUserProfile,
        allVocab: List<LearnVocabWord>,
        allIntellectual: List<LearnIntellectualTopic>,
        allSanatan: List<LearnSanatanLesson>,
        recentAssignedWordIds: Set<String>
    ): DailySelectionResult {
        val vocabLevel = profile.levelFor(LearnCategoryKey.VOCAB).wire
        val excluded = profile.learnedWordIds.toSet() + recentAssignedWordIds

        val eligibleForLevel = allVocab.filter { word ->
            isPublishedOn(word.status, word.publishDate, dateIso) &&
                word.level.equals(vocabLevel, ignoreCase = true) &&
                word.id !in excluded
        }

        // deterministic rotation seed tied to user + date so refresh never reshuffles
        val seed = abs("$userId|$dateIso|vocab".hashCode())
        val rotatedVocab = deterministicRotate(eligibleForLevel.sortedBy { it.id }, seed)
        val chosenWords = rotatedVocab.take(DAILY_WORD_TARGET)
        val shortage = (DAILY_WORD_TARGET - chosenWords.size).coerceAtLeast(0)

        // Separate revision queue (weak words + previously learned words due for review)
        val revisionPool = (profile.weakWordIds + profile.revisionQueueIds)
            .distinct()
            .filter { id -> allVocab.any { it.id == id } }
            .take(5)

        val intellectualLevel = profile.levelFor(LearnCategoryKey.INTELLECTUAL).wire
        val eligibleIntellectual = allIntellectual.filter { topic ->
            isPublishedOn(topic.status, topic.publishDate, dateIso) &&
                topic.id !in profile.completedIntellectualIds.toSet()
        }.let { list ->
            val levelMatches = list.filter { it.level.equals(intellectualLevel, ignoreCase = true) }
            if (levelMatches.isNotEmpty()) levelMatches else list
        }
        val chosenIntellectual = eligibleIntellectual
            .sortedBy { it.id }
            .let { deterministicRotate(it, abs("$userId|$dateIso|intel".hashCode())) }
            .firstOrNull()

        val sanatanLevel = profile.levelFor(LearnCategoryKey.SANATAN).wire
        val eligibleSanatan = allSanatan.filter { lesson ->
            isPublishedOn(lesson.status, lesson.publishDate, dateIso) &&
                lesson.verified &&
                lesson.id !in profile.completedSanatanIds.toSet()
        }.let { list ->
            val levelMatches = list.filter { it.level.equals(sanatanLevel, ignoreCase = true) }
            if (levelMatches.isNotEmpty()) levelMatches else list
        }
        val chosenSanatan = eligibleSanatan
            .sortedBy { it.id }
            .let { deterministicRotate(it, abs("$userId|$dateIso|sanatan".hashCode())) }
            .firstOrNull()

        return DailySelectionResult(
            vocabWords = chosenWords,
            shortageCount = shortage,
            revisionWordIds = revisionPool,
            intellectualTopic = chosenIntellectual,
            sanatanLesson = chosenSanatan
        )
    }

    data class GeneratedTest(
        val testType: String,
        val questions: List<LearnQuestion>,
        val shortageNote: String
    )

    /**
     * Weekly Vocabulary Test distribution:
     * 10 meaning, 5 fill_blank, 5 synonym_antonym, 5 sentence_usage, 5 hindi_to_english (total 30).
     * Never invents questions — reports exact shortage if DB has fewer matching approved questions.
     */
    fun buildWeeklyVocabTest(
        assignedWordIds: Set<String>,
        allQuestions: List<LearnQuestion>,
        dateIso: String,
        targetSize: Int = DEFAULT_WEEKLY_TEST_SIZE
    ): GeneratedTest {
        val approvedVocabQs = allQuestions.filter { q ->
            q.category.equals("vocab", ignoreCase = true) &&
                q.options.size == 4 &&
                q.correctOptionIndex in 0..3 &&
                isPublishedOn(q.status, q.publishDate, dateIso)
        }
        val prioritized = approvedVocabQs.sortedByDescending { if (it.linkedItemId in assignedWordIds) 1 else 0 }

        val quotas = linkedMapOf(
            "meaning" to 10,
            "fill_blank" to 5,
            "synonym_antonym" to 5,
            "sentence_usage" to 5,
            "hindi_to_english" to 5
        )
        val picked = mutableListOf<LearnQuestion>()
        val pickedIds = mutableSetOf<String>()
        quotas.forEach { (type, count) ->
            val matching = prioritized.filter {
                it.id !in pickedIds && it.questionType.equals(type, ignoreCase = true)
            }.take(count)
            picked.addAll(matching)
            pickedIds.addAll(matching.map { it.id })
        }

        if (picked.size < targetSize) {
            val remainder = prioritized.filter { it.id !in pickedIds }.take(targetSize - picked.size)
            picked.addAll(remainder)
        }

        val shortageNote = if (picked.size < targetSize) {
            "Loaded ${picked.size}/$targetSize approved questions. Upload more in Admin CMS to fill the full 30-question weekly blueprint."
        } else {
            ""
        }

        return GeneratedTest(
            testType = "weekly_vocab",
            questions = picked,
            shortageNote = shortageNote
        )
    }

    /**
     * Grammar Assessment strictly respects completed grammar chapters (never leaks uncompleted chapters).
     */
    fun buildGrammarAssessment(
        completedGrammarIds: Set<String>,
        allQuestions: List<LearnQuestion>,
        dateIso: String,
        maxQuestions: Int = 15
    ): GeneratedTest {
        val eligible = allQuestions.filter { q ->
            q.category.equals("grammar", ignoreCase = true) &&
                q.options.size == 4 &&
                q.correctOptionIndex in 0..3 &&
                isPublishedOn(q.status, q.publishDate, dateIso) &&
                q.linkedItemId in completedGrammarIds
        }.take(maxQuestions)

        val shortageNote = if (eligible.isEmpty()) {
            "Complete at least one Grammar Academy chapter to unlock its assessment questions."
        } else if (eligible.size < 5) {
            "Showing ${eligible.size} approved questions linked to your completed chapters."
        } else {
            ""
        }

        return GeneratedTest(
            testType = "grammar_assessment",
            questions = eligible,
            shortageNote = shortageNote
        )
    }

    fun evaluateTest(
        questions: List<LearnQuestion>,
        selectedAnswers: Map<String, Int>
    ): Triple<Int, Int, List<String>> {
        if (questions.isEmpty()) return Triple(0, 0, emptyList())
        var correct = 0
        val incorrectIds = mutableListOf<String>()
        questions.forEach { q ->
            val picked = selectedAnswers[q.id]
            if (picked == q.correctOptionIndex) {
                correct++
            } else {
                incorrectIds.add(q.id)
            }
        }
        val pct = (correct * 100) / questions.size
        return Triple(correct, pct, incorrectIds)
    }

    /**
     * Returns all valid approved questions for a given category (vocab, grammar, gk, sanatan,
     * synonyms, antonyms) in stable order so test numbers never drift between sessions.
     */
    fun questionsForCategory(
        category: String,
        allQuestions: List<LearnQuestion>
    ): List<LearnQuestion> = allQuestions
        .filter { q ->
            q.category.equals(category, ignoreCase = true) &&
                q.options.size == 4 &&
                q.correctOptionIndex in 0..3 &&
                q.status.equals(LearnContentStatus.APPROVED.wire, ignoreCase = true)
        }
        .sortedBy { it.id }

    /**
     * Builds fixed 10-question test sets per category:
     * - grammar: 70 tests x 10 Qs
     * - vocab:   100 tests x 10 Qs
     * - gk:      36 tests x 10 Qs
     * - sanatan: 36 tests x 10 Qs
     * - synonyms:35 tests x 10 Qs
     * - antonyms:35 tests x 10 Qs
     */
    fun buildCategoryTests(
        category: String,
        allQuestions: List<LearnQuestion>,
        testSize: Int = LearnContentTargets.FIXED_TEST_SIZE
    ): List<LearnTestDefinition> {
        val cat = category.lowercase(Locale.US)
        val pool = questionsForCategory(cat, allQuestions)
        if (pool.isEmpty()) return emptyList()
        val label = when (cat) {
            "vocab" -> "Vocab Test"
            "grammar" -> "Grammar Test"
            "gk" -> "Intellectual Test"
            "sanatan" -> "Sanatan Test"
            "synonyms" -> "Synonyms Test"
            "antonyms" -> "Antonyms Test"
            else -> "Practice Test"
        }
        return pool.chunked(testSize).mapIndexed { index, chunk ->
            val num = index + 1
            val padded = num.toString().padStart(2, '0')
            val dominantLevel = chunk.groupingBy { it.level }.eachCount()
                .maxByOrNull { it.value }?.key ?: "mixed"
            val estimatedSec = LearnQuestionTiming.totalSecondsFor(chunk)
            val subtitle = when (cat) {
                "grammar" -> "${dominantLevel.replaceFirstChar { it.uppercase() }} • ${chunk.size} Qs • ${LearnQuestionTiming.formatDuration(estimatedSec)}"
                "vocab" -> "Bilingual Drill • ${chunk.size} Qs • ${LearnQuestionTiming.formatDuration(estimatedSec)}"
                "synonyms" -> "हिन्दी प्रश्न • ${chunk.size} Qs • ${LearnQuestionTiming.formatDuration(estimatedSec)}"
                "antonyms" -> "हिन्दी प्रश्न • ${chunk.size} Qs • ${LearnQuestionTiming.formatDuration(estimatedSec)}"
                "sanatan" -> "हिन्दी प्रश्न • ${chunk.size} Qs • ${LearnQuestionTiming.formatDuration(estimatedSec)}"
                else -> "हिन्दी प्रश्न • ${chunk.size} Qs • ${LearnQuestionTiming.formatDuration(estimatedSec)}"
            }
            LearnTestDefinition(
                id = "test_${cat}_$padded",
                category = cat,
                testNumber = num,
                title = "$label $padded",
                subtitle = subtitle,
                questions = chunk,
                passingPercent = LearnQuestionTiming.PASSING_PERCENT,
                estimatedSeconds = estimatedSec
            )
        }
    }

    fun computeShortageAlerts(
        vocab: List<LearnVocabWord>,
        grammar: List<LearnGrammarLesson>,
        intellectual: List<LearnIntellectualTopic>,
        sanatan: List<LearnSanatanLesson>,
        questions: List<LearnQuestion>
    ): List<ContentShortageAlert> {
        fun approvedCount(pred: (String) -> Boolean): Int =
            questions.count { it.status == LearnContentStatus.APPROVED.wire && pred(it.category) }

        val vocabApproved = vocab.count { it.status == LearnContentStatus.APPROVED.wire }
        val grammarApproved = grammar.count { it.status == LearnContentStatus.APPROVED.wire }
        val intelApproved = intellectual.count { it.status == LearnContentStatus.APPROVED.wire }
        val sanatanApproved = sanatan.count { it.status == LearnContentStatus.APPROVED.wire }
        val vq = approvedCount { it == "vocab" }
        val gq = approvedCount { it == "grammar" }
        val gkq = approvedCount { it == "gk" }
        val sq = approvedCount { it == "sanatan" }
        val synq = approvedCount { it == "synonyms" }
        val antq = approvedCount { it == "antonyms" }

        fun alert(label: String, count: Int, target: Int, lowThreshold: Int): ContentShortageAlert {
            val isLow = count < lowThreshold
            val note = when {
                count == 0 -> "Empty library — import approved batch."
                count < lowThreshold -> "Low supply ($count/$target). Bulk upload next batch soon."
                count < target -> "Healthy supply ($count/$target target)."
                else -> "Target reached!"
            }
            return ContentShortageAlert(label, count, target, isLow, note)
        }

        return listOf(
            alert("English Vocabulary", vocabApproved, LearnContentTargets.VOCAB_WORDS, 100),
            alert("Grammar Chapters", grammarApproved, LearnContentTargets.GRAMMAR_LESSONS, 12),
            alert("Intellectual Essays", intelApproved, LearnContentTargets.INTELLECTUAL_TOPICS, 12),
            alert("Sanatan Wisdom", sanatanApproved, LearnContentTargets.SANATAN_LESSONS, 12),
            alert("Vocabulary Test Qs", vq, LearnContentTargets.VOCAB_QUESTIONS, 350),
            alert("Grammar Test Qs", gq, LearnContentTargets.GRAMMAR_QUESTIONS, 700),
            alert("Intellectual Test Qs", gkq, LearnContentTargets.GK_QUESTIONS, 350),
            alert("Sanatan Test Qs", sq, LearnContentTargets.SANATAN_QUESTIONS, 350),
            alert("Synonyms Test Qs", synq, LearnContentTargets.SYNONYMS_QUESTIONS, 350),
            alert("Antonyms Test Qs", antq, LearnContentTargets.ANTONYMS_QUESTIONS, 350)
        )
    }

    private fun <T> deterministicRotate(items: List<T>, offsetSeed: Int): List<T> {
        if (items.size <= 1) return items
        val shift = offsetSeed % items.size
        return items.drop(shift) + items.take(shift)
    }
}
