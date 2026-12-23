package com.example

import com.example.data.learn.LearnBulkImportParser
import com.example.data.learn.LearnCategoryKey
import com.example.data.learn.LearnDistributionEngine
import com.example.data.learn.LearnLevel
import com.example.data.learn.LearnStarterLibrary
import com.example.data.learn.LearnUserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
}
