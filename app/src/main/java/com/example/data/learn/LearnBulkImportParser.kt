package com.example.data.learn

import org.json.JSONArray
import org.json.JSONObject

/**
 * Strict CSV & JSON bulk import parser/validator for Admin CMS.
 * - Validates mandatory fields, detects duplicates against existing IDs and within the upload.
 * - Produces a full preview with per-row errors (never silently skips failed rows).
 */
object LearnBulkImportParser {

    val VOCAB_CSV_TEMPLATE = """
        id,word,pronunciation,englishMeaning,hindiMeaning,partOfSpeech,level,example1,example2,example3,synonyms,antonyms,commonMistake,status,publishDate
        v_reluctant,Reluctant,ri-LUK-tuhnt,Unwilling and hesitant to do something,अनिच्छुक / हिचकिचाता हुआ,adjective,intermediate,He was reluctant to speak in front of the office team.,She felt reluctant to borrow money from her neighbour.,Many students are reluctant to ask doubts in class.,hesitant|unwilling,eager|willing,Do not write 'reluctant for going'; use 'reluctant to go'.,approved,2026-01-01
    """.trimIndent()

    val VOCAB_JSON_TEMPLATE = """
        [
          {
            "id": "v_pragmatic",
            "word": "Pragmatic",
            "pronunciation": "prag-MAT-ik",
            "englishMeaning": "Dealing with things sensibly and realistically",
            "hindiMeaning": "व्यावहारिक",
            "partOfSpeech": "adjective",
            "level": "advanced",
            "examples": [
              "We need a pragmatic budget before planning the family wedding.",
              "The manager gave a pragmatic deadline for the release.",
              "A pragmatic traveller keeps buffer time before catching a train."
            ],
            "synonyms": ["practical", "realistic"],
            "antonyms": ["impractical", "idealistic"],
            "commonMistake": "Pragmatic focuses on workable solutions, not stubbornness.",
            "status": "approved",
            "publishDate": "2026-01-01"
          }
        ]
    """.trimIndent()

    fun parseVocabImport(
        rawText: String,
        existingWordIds: Set<String>
    ): BulkImportPreview<LearnVocabWord> {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            return BulkImportPreview(
                entityType = "vocab",
                totalRows = 0,
                validItems = emptyList(),
                duplicateCount = 0,
                errors = listOf(BulkImportRowError(0, "", "Input is empty. Paste CSV or JSON rows."))
            )
        }
        return if (trimmed.startsWith("[")) {
            parseVocabJson(trimmed, existingWordIds)
        } else {
            parseVocabCsv(trimmed, existingWordIds)
        }
    }

    private fun parseVocabJson(
        rawJson: String,
        existingIds: Set<String>
    ): BulkImportPreview<LearnVocabWord> {
        val valid = mutableListOf<LearnVocabWord>()
        val errors = mutableListOf<BulkImportRowError>()
        val seenIds = mutableSetOf<String>()
        var duplicates = 0

        val array = try {
            JSONArray(rawJson)
        } catch (e: Exception) {
            return BulkImportPreview(
                entityType = "vocab",
                totalRows = 0,
                validItems = emptyList(),
                duplicateCount = 0,
                errors = listOf(BulkImportRowError(0, "", "Invalid JSON array: ${e.message}"))
            )
        }

        for (i in 0 until array.length()) {
            val rowNum = i + 1
            val obj = array.optJSONObject(i)
            if (obj == null) {
                errors.add(BulkImportRowError(rowNum, "", "Row is not a JSON object."))
                continue
            }
            val word = obj.optString("word").trim()
            val id = sanitizeId(obj.optString("id").ifBlank { "v_$word" })
            val meaning = obj.optString("englishMeaning").trim()
            val hindi = obj.optString("hindiMeaning").trim()
            val examples = parseJsonStringList(obj, "examples")
            when {
                word.isBlank() || meaning.isBlank() || hindi.isBlank() ->
                    errors.add(BulkImportRowError(rowNum, id, "Missing mandatory field: word, englishMeaning, or hindiMeaning."))
                examples.size < 3 ->
                    errors.add(BulkImportRowError(rowNum, id, "At least 3 real-life example sentences are required."))
                id in existingIds || !seenIds.add(id) -> {
                    duplicates++
                    errors.add(BulkImportRowError(rowNum, id, "Duplicate vocabulary ID skipped."))
                }
                else -> {
                    valid.add(
                        LearnVocabWord(
                            id = id,
                            word = word,
                            pronunciation = obj.optString("pronunciation").trim(),
                            englishMeaning = meaning,
                            hindiMeaning = hindi,
                            partOfSpeech = obj.optString("partOfSpeech", "noun").trim().ifBlank { "noun" },
                            level = LearnLevel.fromWire(obj.optString("level")).wire,
                            examples = examples,
                            synonyms = parseJsonStringList(obj, "synonyms"),
                            antonyms = parseJsonStringList(obj, "antonyms"),
                            commonMistake = obj.optString("commonMistake").trim(),
                            status = LearnContentStatus.fromWire(obj.optString("status", "approved")).wire,
                            publishDate = obj.optString("publishDate", LearnDistributionEngine.todayIso()).trim()
                        )
                    )
                }
            }
        }
        return BulkImportPreview("vocab", array.length(), valid, duplicates, errors)
    }

    private fun parseVocabCsv(
        rawCsv: String,
        existingIds: Set<String>
    ): BulkImportPreview<LearnVocabWord> {
        val lines = rawCsv.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size < 2) {
            return BulkImportPreview(
                entityType = "vocab",
                totalRows = 0,
                validItems = emptyList(),
                duplicateCount = 0,
                errors = listOf(BulkImportRowError(1, "", "CSV requires a header row and at least 1 data row."))
            )
        }
        val headers = splitCsvLine(lines.first()).map { it.lowercase() }
        val valid = mutableListOf<LearnVocabWord>()
        val errors = mutableListOf<BulkImportRowError>()
        val seenIds = mutableSetOf<String>()
        var duplicates = 0

        for (i in 1 until lines.size) {
            val cols = splitCsvLine(lines[i])
            fun col(name: String): String {
                val idx = headers.indexOf(name.lowercase())
                return if (idx in cols.indices) cols[idx].trim() else ""
            }
            val word = col("word")
            val id = sanitizeId(col("id").ifBlank { "v_$word" })
            val meaning = col("englishMeaning")
            val hindi = col("hindiMeaning")
            val examples = listOf(col("example1"), col("example2"), col("example3")).filter { it.isNotBlank() }
            when {
                word.isBlank() || meaning.isBlank() || hindi.isBlank() ->
                    errors.add(BulkImportRowError(i + 1, id, "Missing word, englishMeaning, or hindiMeaning."))
                examples.size < 3 ->
                    errors.add(BulkImportRowError(i + 1, id, "Needs example1, example2, and example3."))
                id in existingIds || !seenIds.add(id) -> {
                    duplicates++
                    errors.add(BulkImportRowError(i + 1, id, "Duplicate vocabulary ID skipped."))
                }
                else -> {
                    valid.add(
                        LearnVocabWord(
                            id = id,
                            word = word,
                            pronunciation = col("pronunciation"),
                            englishMeaning = meaning,
                            hindiMeaning = hindi,
                            partOfSpeech = col("partOfSpeech").ifBlank { "noun" },
                            level = LearnLevel.fromWire(col("level")).wire,
                            examples = examples,
                            synonyms = col("synonyms").split("|").map { it.trim() }.filter { it.isNotBlank() },
                            antonyms = col("antonyms").split("|").map { it.trim() }.filter { it.isNotBlank() },
                            commonMistake = col("commonMistake"),
                            status = LearnContentStatus.fromWire(col("status").ifBlank { "approved" }).wire,
                            publishDate = col("publishDate").ifBlank { LearnDistributionEngine.todayIso() }
                        )
                    )
                }
            }
        }
        return BulkImportPreview("vocab", lines.size - 1, valid, duplicates, errors)
    }

    private fun parseJsonStringList(obj: JSONObject, key: String): List<String> {
        val arr = obj.optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            arr.optString(idx).trim().takeIf { it.isNotBlank() }
        }
    }

    internal fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    fun sanitizeId(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(64)
            .ifBlank { "item_${System.currentTimeMillis()}" }
}
