package com.example

import com.example.data.learn.LearnBulkImportParser
import com.example.data.learn.LearnCategoryKey
import com.example.data.learn.LearnContentPackLoader
import com.example.data.learn.LearnDistributionEngine
import com.example.data.learn.LearnLevel
import com.example.data.learn.LearnStarterLibrary
import com.example.data.learn.LearnUserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LearnAndGrowTest {

    @Test
    fun starterLibrary_hasVerifiedWordsWithThreeExamplesAndHindiMeanings() {
        assertTrue(LearnStarterLibrary.vocabWords.size >= 21)
        LearnStarterLibrary.vocabWords.forEach { w ->
            assertTrue("Word blank: ${w.id}", w.word.isNotBlank())
            assertTrue("Hindi meaning missing: ${w.id}", w.hindiMeaning.isNotBlank())
            assertTrue("Needs >=3 examples: ${w.id}", w.examples.size >= 3)
        }
        LearnStarterLibrary.sanatanLessons.forEach { s ->
            assertTrue("Scripture source required: ${s.id}", s.sourceScripture.isNotBlank() && s.reference.isNotBlank())
            assertTrue("Lesson must be verified: ${s.id}", s.verified)
            assertTrue("Needs 3 takeaways: ${s.id}", s.takeaways.size >= 3)
        }
    }

    @Test
    fun distributionEngine_selectsFiveUniqueWordsAndDetectsShortage() {
        val profile = LearnUserProfile(
            userId = "user_1",
            categoryLevels = mapOf(LearnCategoryKey.VOCAB.wire to LearnLevel.BEGINNER.wire)
        )
        val day1 = LearnDistributionEngine.selectDailyContent(
            userId = "user_1",
            dateIso = "2026-12-22",
            profile = profile,
            allVocab = LearnStarterLibrary.vocabWords,
            allIntellectual = LearnStarterLibrary.intellectualTopics,
            allSanatan = LearnStarterLibrary.sanatanLessons,
            recentAssignedWordIds = emptySet()
        )
        assertEquals(5, day1.vocabWords.size)
        assertEquals(0, day1.shortageCount)
        assertEquals(5, day1.vocabWords.map { it.id }.distinct().size)
        assertTrue(day1.vocabWords.all { it.level == LearnLevel.BEGINNER.wire })

        // Same user + same date yields deterministic fixed assignment
        val day1Repeat = LearnDistributionEngine.selectDailyContent(
            userId = "user_1",
            dateIso = "2026-12-22",
            profile = profile,
            allVocab = LearnStarterLibrary.vocabWords,
            allIntellectual = LearnStarterLibrary.intellectualTopics,
            allSanatan = LearnStarterLibrary.sanatanLessons,
            recentAssignedWordIds = emptySet()
        )
        assertEquals(day1.vocabWords.map { it.id }, day1Repeat.vocabWords.map { it.id })

        // Excluding learned words triggers shortage alert rather than repeating silently
        val exhaustedProfile = profile.copy(
            learnedWordIds = LearnStarterLibrary.vocabWords.map { it.id }
        )
        val dayExhausted = LearnDistributionEngine.selectDailyContent(
            userId = "user_1",
            dateIso = "2026-12-23",
            profile = exhaustedProfile,
            allVocab = LearnStarterLibrary.vocabWords,
            allIntellectual = LearnStarterLibrary.intellectualTopics,
            allSanatan = LearnStarterLibrary.sanatanLessons,
            recentAssignedWordIds = emptySet()
        )
        assertEquals(0, dayExhausted.vocabWords.size)
        assertEquals(5, dayExhausted.shortageCount)
    }

    @Test
    fun grammarAssessment_onlyServesCompletedChapters() {
        val noChapters = LearnDistributionEngine.buildGrammarAssessment(
            completedGrammarIds = emptySet(),
            allQuestions = LearnStarterLibrary.questionBank,
            dateIso = "2026-12-22"
        )
        assertTrue(noChapters.questions.isEmpty())

        val ch1Only = LearnDistributionEngine.buildGrammarAssessment(
            completedGrammarIds = setOf("g_b01_present_simple"),
            allQuestions = LearnStarterLibrary.questionBank,
            dateIso = "2026-12-22"
        )
        assertTrue(ch1Only.questions.isNotEmpty())
        assertTrue(ch1Only.questions.all { it.linkedItemId == "g_b01_present_simple" })
    }

    @Test
    fun bulkImportParser_validatesCsvAndJsonAndFlagsDuplicates() {
        val csvPreview = LearnBulkImportParser.parseVocabImport(
            rawText = LearnBulkImportParser.VOCAB_CSV_TEMPLATE,
            existingWordIds = emptySet()
        )
        assertEquals(1, csvPreview.validItems.size)
        assertEquals(0, csvPreview.duplicateCount)
        assertTrue(csvPreview.errors.isEmpty())

        val dupPreview = LearnBulkImportParser.parseVocabImport(
            rawText = LearnBulkImportParser.VOCAB_CSV_TEMPLATE,
            existingWordIds = setOf("v_reluctant")
        )
        assertEquals(0, dupPreview.validItems.size)
        assertEquals(1, dupPreview.duplicateCount)

        val jsonPreview = LearnBulkImportParser.parseVocabImport(
            rawText = LearnBulkImportParser.VOCAB_JSON_TEMPLATE,
            existingWordIds = emptySet()
        )
        assertEquals(1, jsonPreview.validItems.size)
        assertEquals("Pragmatic", jsonPreview.validItems.first().word)
    }

    @Test
    fun masterAssetPack_loads4204DeepV3RecordsAndBalancedMcqs() {
        val context = RuntimeEnvironment.getApplication()
        val pack = LearnContentPackLoader.loadFromAssets(context)

        assertEquals(1000, pack.vocabWords.size)
        assertEquals(24, pack.grammarLessons.size)
        assertEquals(24, pack.intellectualTopics.size)
        assertEquals(24, pack.sanatanLessons.size)
        assertEquals(3120, pack.questions.size)
        assertEquals(12, pack.sources.size)
        assertEquals(4204, pack.totalCount)

        // All 1,000 vocab words are unique and carry Devanagari Hindi meanings
        assertEquals(1000, pack.vocabWords.map { it.id }.distinct().size)
        assertEquals(1000, pack.vocabWords.map { it.word.lowercase() }.distinct().size)
        val devanagari = Regex("[\\u0900-\\u097F]")
        pack.vocabWords.forEach { w ->
            assertTrue("Missing Hindi meaning: ${w.id}", w.hindiMeaning.isNotBlank())
            assertTrue("Hindi meaning must use Devanagari: ${w.id} -> ${w.hindiMeaning}", devanagari.containsMatchIn(w.hindiMeaning))
            assertTrue("Needs >=1 example: ${w.id}", w.examples.isNotEmpty())
            assertTrue("Invalid practice MCQ index: ${w.id}", w.correctOptionIndex in w.practiceOptions.indices)
        }

        // Deep v2 grammar / intellectual / sanatan chapters intact
        pack.grammarLessons.forEach { g ->
            assertTrue("Grammar English too short: ${g.id}", g.englishExplanation.length >= 250)
            assertTrue("Grammar Hindi too short: ${g.id}", g.hindiExplanation.length >= 120)
            assertTrue("Needs >=5 rules: ${g.id}", g.rules.size >= 5)
            assertTrue("Needs >=6 examples: ${g.id}", g.examples.size >= 6)
            assertTrue("Needs >=4 mistakes: ${g.id}", g.commonMistakes.size >= 4)
            assertTrue("Needs >=3 daily applications: ${g.id}", g.dailyApplications.size >= 3)
        }
        pack.intellectualTopics.forEach { t ->
            assertTrue("Intel essay too short: ${t.id}", t.explanation.length >= 450)
            assertTrue("Needs >=6 facts: ${t.id}", t.facts.size >= 6)
            assertTrue("Needs >=2 embedded questions: ${t.id}", t.questions.size >= 2)
        }
        pack.sanatanLessons.forEach { s ->
            assertTrue("Scripture source required: ${s.id}", s.sourceScripture.isNotBlank() && s.reference.isNotBlank())
            assertTrue("Must be verified: ${s.id}", s.verified)
            assertTrue("Needs >=4 takeaways: ${s.id}", s.takeaways.size >= 4)
            assertTrue("Needs commentaryNote: ${s.id}", s.commentaryNote.isNotBlank())
            assertTrue("Needs >=2 embedded questions: ${s.id}", s.questions.size >= 2)
        }

        // 3,120 unique balanced MCQs across all 6 tracks
        assertEquals(3120, pack.questions.map { it.id }.distinct().size)
        assertEquals(3120, pack.questions.map { it.prompt.trim().lowercase() }.distinct().size)
        val byCat = pack.questions.groupingBy { it.category }.eachCount()
        assertEquals(1000, byCat["vocab"])
        assertEquals(700, byCat["grammar"])
        assertEquals(360, byCat["gk"])
        assertEquals(360, byCat["sanatan"])
        assertEquals(350, byCat["synonyms"])
        assertEquals(350, byCat["antonyms"])

        pack.questions.forEach { q ->
            assertEquals("Question needs 4 options: ${q.id}", 4, q.options.size)
            assertTrue("Invalid correctOptionIndex: ${q.id}", q.correctOptionIndex in q.options.indices)
        }
        val spread = pack.questions.groupingBy { it.correctOptionIndex }.eachCount()
        assertEquals(780, spread[0])
        assertEquals(780, spread[1])
        assertEquals(780, spread[2])
        assertEquals(780, spread[3])

        // Fixed 10-question test builder verification
        val grammarTests = LearnDistributionEngine.buildCategoryTests("grammar", pack.questions)
        assertEquals(70, grammarTests.size)
        assertTrue(grammarTests.all { it.questions.size == 10 })
        assertEquals(100, LearnDistributionEngine.buildCategoryTests("vocab", pack.questions).size)
        assertEquals(36, LearnDistributionEngine.buildCategoryTests("gk", pack.questions).size)
        assertEquals(36, LearnDistributionEngine.buildCategoryTests("sanatan", pack.questions).size)
        assertEquals(35, LearnDistributionEngine.buildCategoryTests("synonyms", pack.questions).size)
        assertEquals(35, LearnDistributionEngine.buildCategoryTests("antonyms", pack.questions).size)
    }
}
