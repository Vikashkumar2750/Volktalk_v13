package com.example.data.learn

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * Loads the pre-bundled, verified Learn & Grow master content pack from app/src/main/assets/learn/.
 * Zero runtime AI calls; uses Android's built-in org.json parser (no extra dependencies).
 */
object LearnContentPackLoader {
    private const val TAG = "LearnContentPackLoader"
    private const val ASSET_DIR = "learn"

    data class LearnContentPack(
        val vocabWords: List<LearnVocabWord>,
        val grammarLessons: List<LearnGrammarLesson>,
        val intellectualTopics: List<LearnIntellectualTopic>,
        val sanatanLessons: List<LearnSanatanLesson>,
        val questions: List<LearnQuestion>,
        val sources: List<LearnSourceRef>
    ) {
        val totalCount: Int
            get() = vocabWords.size + grammarLessons.size + intellectualTopics.size +
                sanatanLessons.size + questions.size + sources.size
    }

    fun loadMerged(context: Context?): LearnContentPack {
        if (context == null) return starterPack()
        return try {
            val pack = loadFromAssets(context)
            if (pack.totalCount > 0) pack else starterPack()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load master asset pack; falling back to starter library.", e)
            starterPack()
        }
    }

    fun loadFromAssets(context: Context): LearnContentPack {
        val vocab = readJsonArray(context, "vocab.json").toVocabList()
        val grammar = readJsonArray(context, "grammar.json").toGrammarList()
        val intellectual = readJsonArray(context, "intellectual.json").toIntellectualList()
        val sanatan = readJsonArray(context, "sanatan.json").toSanatanList()
        val questions = readJsonArray(context, "questions.json").toQuestionList()
        val sources = readJsonArray(context, "sources.json").toSourceList()
        return LearnContentPack(
            vocabWords = vocab,
            grammarLessons = grammar,
            intellectualTopics = intellectual,
            sanatanLessons = sanatan,
            questions = questions,
            sources = sources
        )
    }

    fun starterPack(): LearnContentPack = LearnContentPack(
        vocabWords = LearnStarterLibrary.vocabWords,
        grammarLessons = LearnStarterLibrary.grammarLessons,
        intellectualTopics = LearnStarterLibrary.intellectualTopics,
        sanatanLessons = LearnStarterLibrary.sanatanLessons,
        questions = LearnStarterLibrary.questionBank,
        sources = LearnStarterLibrary.sources
    )

    private fun readJsonArray(context: Context, fileName: String): JSONArray {
        val text = context.assets.open("$ASSET_DIR/$fileName").bufferedReader(Charsets.UTF_8).use { it.readText() }
        return JSONArray(text)
    }

    private fun JSONObject.strList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val value = arr.optString(i, "").trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }

    private fun JSONObject.embeddedQuestions(): List<LearnEmbeddedQuestion> {
        val arr = optJSONArray("questions") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val q = arr.optJSONObject(i) ?: continue
                val opts = q.strList("options")
                if (q.optString("prompt").isBlank() || opts.size < 2) continue
                add(
                    LearnEmbeddedQuestion(
                        prompt = q.optString("prompt", "").trim(),
                        options = opts,
                        correctOptionIndex = q.optInt("correctOptionIndex", 0).coerceIn(0, opts.lastIndex),
                        explanation = q.optString("explanation", "").trim()
                    )
                )
            }
        }
    }

    private fun JSONArray.toVocabList(): List<LearnVocabWord> = buildList(length()) {
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            val pOpts = o.strList("practiceOptions")
            add(
                LearnVocabWord(
                    id = id,
                    word = o.optString("word", "").trim(),
                    pronunciation = o.optString("pronunciation", "").trim(),
                    englishMeaning = o.optString("englishMeaning", "").trim(),
                    hindiMeaning = o.optString("hindiMeaning", "").trim(),
                    partOfSpeech = o.optString("partOfSpeech", "noun").trim(),
                    level = LearnLevel.fromWire(o.optString("level", LearnLevel.BEGINNER.wire)).wire,
                    examples = o.strList("examples"),
                    synonyms = o.strList("synonyms"),
                    antonyms = o.strList("antonyms"),
                    commonMistake = o.optString("commonMistake", "").trim(),
                    practiceQuestion = o.optString("practiceQuestion", "").trim(),
                    practiceOptions = pOpts,
                    correctOptionIndex = if (pOpts.isEmpty()) 0 else o.optInt("correctOptionIndex", 0).coerceIn(0, pOpts.lastIndex),
                    practiceExplanation = o.optString("practiceExplanation", "").trim(),
                    status = LearnContentStatus.fromWire(o.optString("status", LearnContentStatus.APPROVED.wire)).wire,
                    publishDate = o.optString("publishDate", "2026-01-01").trim(),
                    version = o.optInt("version", 1).coerceAtLeast(1)
                )
            )
        }
    }

    private fun JSONArray.toGrammarList(): List<LearnGrammarLesson> = buildList(length()) {
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            add(
                LearnGrammarLesson(
                    id = id,
                    chapterOrder = o.optInt("chapterOrder", i + 1).coerceAtLeast(1),
                    topic = o.optString("topic", "").trim(),
                    level = LearnLevel.fromWire(o.optString("level", LearnLevel.BEGINNER.wire)).wire,
                    englishExplanation = o.optString("englishExplanation", "").trim(),
                    hindiExplanation = o.optString("hindiExplanation", "").trim(),
                    rules = o.strList("rules"),
                    examples = o.strList("examples"),
                    commonMistakes = o.strList("commonMistakes"),
                    dailyApplications = o.strList("dailyApplications"),
                    exercisePrompt = o.optString("exercisePrompt", "").trim(),
                    exerciseAnswer = o.optString("exerciseAnswer", "").trim(),
                    status = LearnContentStatus.fromWire(o.optString("status", LearnContentStatus.APPROVED.wire)).wire,
                    publishDate = o.optString("publishDate", "2026-01-01").trim(),
                    version = o.optInt("version", 1).coerceAtLeast(1)
                )
            )
        }
    }

    private fun JSONArray.toIntellectualList(): List<LearnIntellectualTopic> = buildList(length()) {
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            add(
                LearnIntellectualTopic(
                    id = id,
                    title = o.optString("title", "").trim(),
                    topicCategory = o.optString("topicCategory", "General Knowledge").trim(),
                    level = LearnLevel.fromWire(o.optString("level", LearnLevel.BEGINNER.wire)).wire,
                    explanation = o.optString("explanation", "").trim(),
                    facts = o.strList("facts"),
                    practicalApplication = o.optString("practicalApplication", "").trim(),
                    questions = o.embeddedQuestions(),
                    sourceReference = o.optString("sourceReference", "").trim(),
                    status = LearnContentStatus.fromWire(o.optString("status", LearnContentStatus.APPROVED.wire)).wire,
                    publishDate = o.optString("publishDate", "2026-01-01").trim(),
                    version = o.optInt("version", 1).coerceAtLeast(1)
                )
            )
        }
    }

    private fun JSONArray.toSanatanList(): List<LearnSanatanLesson> = buildList(length()) {
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            add(
                LearnSanatanLesson(
                    id = id,
                    title = o.optString("title", "").trim(),
                    sourceScripture = o.optString("sourceScripture", "").trim(),
                    reference = o.optString("reference", "").trim(),
                    originalSanskrit = o.optString("originalSanskrit", "").trim(),
                    hindiMeaning = o.optString("hindiMeaning", "").trim(),
                    englishExplanation = o.optString("englishExplanation", "").trim(),
                    commentaryNote = o.optString("commentaryNote", "").trim(),
                    practicalApplication = o.optString("practicalApplication", "").trim(),
                    takeaways = o.strList("takeaways"),
                    questions = o.embeddedQuestions(),
                    sourceEdition = o.optString("sourceEdition", "").trim(),
                    verified = o.optBoolean("verified", true),
                    level = LearnLevel.fromWire(o.optString("level", LearnLevel.BEGINNER.wire)).wire,
                    status = LearnContentStatus.fromWire(o.optString("status", LearnContentStatus.APPROVED.wire)).wire,
                    publishDate = o.optString("publishDate", "2026-01-01").trim(),
                    version = o.optInt("version", 1).coerceAtLeast(1)
                )
            )
        }
    }

    private fun JSONArray.toQuestionList(): List<LearnQuestion> = buildList(length()) {
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            val opts = o.strList("options")
            if (id.isEmpty() || opts.size < 2) continue
            add(
                LearnQuestion(
                    id = id,
                    category = o.optString("category", "vocab").trim().lowercase(),
                    questionType = o.optString("questionType", "meaning").trim(),
                    linkedItemId = o.optString("linkedItemId", "").trim(),
                    level = LearnLevel.fromWire(o.optString("level", LearnLevel.BEGINNER.wire)).wire,
                    prompt = o.optString("prompt", "").trim(),
                    options = opts,
                    correctOptionIndex = o.optInt("correctOptionIndex", 0).coerceIn(0, opts.lastIndex),
                    explanation = o.optString("explanation", "").trim(),
                    status = LearnContentStatus.fromWire(o.optString("status", LearnContentStatus.APPROVED.wire)).wire,
                    publishDate = o.optString("publishDate", "2026-01-01").trim(),
                    version = o.optInt("version", 1).coerceAtLeast(1)
                )
            )
        }
    }

    private fun JSONArray.toSourceList(): List<LearnSourceRef> = buildList(length()) {
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) continue
            add(
                LearnSourceRef(
                    id = id,
                    title = o.optString("title", "").trim(),
                    category = o.optString("category", "").trim(),
                    authorOrEdition = o.optString("authorOrEdition", "").trim(),
                    notes = o.optString("notes", "").trim()
                )
            )
        }
    }
}
