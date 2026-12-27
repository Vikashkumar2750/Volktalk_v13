package com.example.data.learn

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Firestore-backed repository for the ZERO-AI Learn & Grow educational platform.
 * Uses the existing named Firestore database; never makes any external AI API call.
 */
class LearnRepository(
    private val firestore: FirebaseFirestore,
    private val appContext: Context? = null
) {
    private val vocabCol = firestore.collection("learn_vocab_words")
    private val grammarCol = firestore.collection("learn_grammar_lessons")
    private val intellectualCol = firestore.collection("learn_intellectual_topics")
    private val sanatanCol = firestore.collection("learn_sanatan_lessons")
    private val questionsCol = firestore.collection("learn_questions")
    private val sourcesCol = firestore.collection("learn_sources")
    private val versionsCol = firestore.collection("learn_content_versions")
    private val scheduleCol = firestore.collection("learn_publication_schedule")
    private val userProfilesCol = firestore.collection("learn_user_profiles")
    private val dailyCol = firestore.collection("learn_daily_assignments")
    private val testsCol = firestore.collection("learn_weekly_tests")

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in to save your learning progress.")

    data class LearnLibrarySnapshot(
        val vocabWords: List<LearnVocabWord> = emptyList(),
        val grammarLessons: List<LearnGrammarLesson> = emptyList(),
        val intellectualTopics: List<LearnIntellectualTopic> = emptyList(),
        val sanatanLessons: List<LearnSanatanLesson> = emptyList(),
        val questions: List<LearnQuestion> = emptyList(),
        val sources: List<LearnSourceRef> = emptyList(),
        val isBundledFallback: Boolean = false
    ) {
        val isEmpty: Boolean
            get() = vocabWords.isEmpty() && grammarLessons.isEmpty() &&
                intellectualTopics.isEmpty() && sanatanLessons.isEmpty()
    }

    fun loadBundledFallbackSnapshot(): LearnLibrarySnapshot {
        val pack = LearnContentPackLoader.loadMerged(appContext)
        return LearnLibrarySnapshot(
            vocabWords = pack.vocabWords,
            grammarLessons = pack.grammarLessons,
            intellectualTopics = pack.intellectualTopics,
            sanatanLessons = pack.sanatanLessons,
            questions = pack.questions,
            sources = pack.sources,
            isBundledFallback = true
        )
    }

    suspend fun loadLibrary(isAdmin: Boolean): Result<LearnLibrarySnapshot> = try {
        val basePack = withContext(Dispatchers.IO) { loadBundledFallbackSnapshot() }
        val remote = try {
            fetchLibrarySnapshot(includeUnapproved = isAdmin)
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            if (isAdmin && e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                fetchLibrarySnapshot(includeUnapproved = false)
            } else {
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
        val finalSnapshot = if (remote == null || remote.isEmpty) {
            basePack
        } else {
            mergeWithAdminOverrides(basePack, remote)
        }
        Result.success(finalSnapshot)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        val fallback = withContext(Dispatchers.IO) { loadBundledFallbackSnapshot() }
        if (!fallback.isEmpty) Result.success(fallback) else Result.failure(e)
    }

    /**
     * Ensures every user immediately gets the full v3 1,000-word / 3,120-MCQ catalog while
     * letting Super Admin edits (version >= bundled version or newly added IDs) always win.
     */
    private fun mergeWithAdminOverrides(
        base: LearnLibrarySnapshot,
        remote: LearnLibrarySnapshot
    ): LearnLibrarySnapshot {
        fun <T> mergeById(
            baseList: List<T>,
            remoteList: List<T>,
            idOf: (T) -> String,
            versionOf: (T) -> Int
        ): List<T> {
            val map = LinkedHashMap<String, T>(baseList.size + remoteList.size)
            baseList.forEach { map[idOf(it)] = it }
            remoteList.forEach { item ->
                val id = idOf(item)
                val existing = map[id]
                if (existing == null || versionOf(item) >= versionOf(existing)) {
                    map[id] = item
                }
            }
            return map.values.toList()
        }

        val mergedVocab = mergeById(base.vocabWords, remote.vocabWords, { it.id }, { it.version })
        val mergedGrammar = mergeById(base.grammarLessons, remote.grammarLessons, { it.id }, { it.version })
            .sortedBy { it.chapterOrder }
        val mergedIntel = mergeById(base.intellectualTopics, remote.intellectualTopics, { it.id }, { it.version })
        val mergedSanatan = mergeById(base.sanatanLessons, remote.sanatanLessons, { it.id }, { it.version })
        val mergedQuestions = mergeById(base.questions, remote.questions, { it.id }, { it.version })
        val srcMap = LinkedHashMap<String, LearnSourceRef>()
        base.sources.forEach { srcMap[it.id] = it }
        remote.sources.forEach { srcMap[it.id] = it }

        return LearnLibrarySnapshot(
            vocabWords = mergedVocab,
            grammarLessons = mergedGrammar,
            intellectualTopics = mergedIntel,
            sanatanLessons = mergedSanatan,
            questions = mergedQuestions,
            sources = srcMap.values.toList(),
            isBundledFallback = false
        )
    }

    private suspend fun fetchLibrarySnapshot(includeUnapproved: Boolean): LearnLibrarySnapshot {
        val vocabQuery = if (includeUnapproved) vocabCol.get() else vocabCol.whereEqualTo("status", "approved").get()
        val grammarQuery = if (includeUnapproved) grammarCol.get() else grammarCol.whereEqualTo("status", "approved").get()
        val intelQuery = if (includeUnapproved) intellectualCol.get() else intellectualCol.whereEqualTo("status", "approved").get()
        val sanatanQuery = if (includeUnapproved) sanatanCol.get() else sanatanCol.whereEqualTo("status", "approved").get()
        val qQuery = if (includeUnapproved) questionsCol.get() else questionsCol.whereEqualTo("status", "approved").get()
        val srcQuery = sourcesCol.get()

        val vocab = vocabQuery.await().documents.mapNotNull { doc ->
            doc.data?.let { mapToVocabWord(doc.id, it) }
        }
        val grammar = grammarQuery.await().documents.mapNotNull { doc ->
            doc.data?.let { mapToGrammarLesson(doc.id, it) }
        }.sortedBy { it.chapterOrder }
        val intel = intelQuery.await().documents.mapNotNull { doc ->
            doc.data?.let { mapToIntellectualTopic(doc.id, it) }
        }
        val sanatan = sanatanQuery.await().documents.mapNotNull { doc ->
            doc.data?.let { mapToSanatanLesson(doc.id, it) }
        }
        val questions = qQuery.await().documents.mapNotNull { doc ->
            doc.data?.let { mapToQuestion(doc.id, it) }
        }
        val sources = srcQuery.await().documents.mapNotNull { doc ->
            doc.data?.let {
                LearnSourceRef(
                    id = doc.id,
                    title = it["title"] as? String ?: "",
                    category = it["category"] as? String ?: "",
                    authorOrEdition = it["authorOrEdition"] as? String ?: "",
                    notes = it["notes"] as? String ?: ""
                )
            }
        }
        return LearnLibrarySnapshot(vocab, grammar, intel, sanatan, questions, sources)
    }

    suspend fun loadUserProfile(uid: String): Result<LearnUserProfile> = try {
        val snap = userProfilesCol.document(uid).get().await()
        if (!snap.exists() || snap.data == null) {
            Result.success(LearnUserProfile(userId = uid))
        } else {
            Result.success(mapToUserProfile(uid, snap.data!!))
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveUserProfile(profile: LearnUserProfile): Result<Unit> = try {
        val uid = requireUserId()
        require(uid == profile.userId) { "Cannot modify another user's learning profile." }
        val data = mapOf(
            "userId" to uid,
            "categoryLevels" to profile.categoryLevels,
            "dailyStreak" to profile.dailyStreak,
            "lastStudyDate" to profile.lastStudyDate,
            "learnedWordIds" to profile.learnedWordIds.distinct().takeLast(5000),
            "completedGrammarIds" to profile.completedGrammarIds.distinct().takeLast(500),
            "completedIntellectualIds" to profile.completedIntellectualIds.distinct().takeLast(1000),
            "completedSanatanIds" to profile.completedSanatanIds.distinct().takeLast(1000),
            "completedTestIds" to profile.completedTestIds.distinct().takeLast(1000),
            "testScores" to profile.testScores,
            "bookmarkedIds" to profile.bookmarkedIds.distinct().takeLast(1000),
            "weakWordIds" to profile.weakWordIds.distinct().takeLast(500),
            "revisionQueueIds" to profile.revisionQueueIds.distinct().takeLast(500),
            "totalTestsAttempted" to profile.totalTestsAttempted,
            "totalScorePercentSum" to profile.totalScorePercentSum,
            "totalStudySeconds" to profile.totalStudySeconds,
            "todayStudyDate" to profile.todayStudyDate,
            "todayStudySeconds" to profile.todayStudySeconds,
            "totalQuestionsAnswered" to profile.totalQuestionsAnswered,
            "totalQuestionsCorrect" to profile.totalQuestionsCorrect,
            "todayQuestionsAnswered" to profile.todayQuestionsAnswered,
            "categoryAttempted" to profile.categoryAttempted,
            "categoryCorrect" to profile.categoryCorrect,
            "lastOpenedCategory" to profile.lastOpenedCategory,
            "lastOpenedTopicId" to profile.lastOpenedTopicId,
            "lastOpenedTitle" to profile.lastOpenedTitle,
            "failedTestIds" to profile.failedTestIds.distinct().takeLast(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        userProfilesCol.document(uid).set(data, SetOptions.merge()).await()
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun loadRecentAssignments(uid: String): Result<List<LearnDailyAssignment>> = try {
        val snap = dailyCol.whereEqualTo("userId", uid).get().await()
        val list = snap.documents.mapNotNull { doc ->
            doc.data?.let { mapToDailyAssignment(doc.id, it) }
        }.sortedByDescending { it.dateIso }
        Result.success(list)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun loadOrCreateDailyAssignment(
        uid: String,
        dateIso: String,
        profile: LearnUserProfile,
        library: LearnLibrarySnapshot,
        recentAssignedWordIds: Set<String>
    ): Result<LearnDailyAssignment> = try {
        val docId = "${uid}_$dateIso"
        val existingSnap = dailyCol.document(docId).get().await()
        if (existingSnap.exists() && existingSnap.data != null) {
            Result.success(mapToDailyAssignment(docId, existingSnap.data!!))
        } else {
            val pick = LearnDistributionEngine.selectDailyContent(
                userId = uid,
                dateIso = dateIso,
                profile = profile,
                allVocab = library.vocabWords,
                allIntellectual = library.intellectualTopics,
                allSanatan = library.sanatanLessons,
                recentAssignedWordIds = recentAssignedWordIds
            )
            val assignment = LearnDailyAssignment(
                id = docId,
                userId = uid,
                dateIso = dateIso,
                vocabWordIds = pick.vocabWords.map { it.id },
                completedWordIds = emptyList(),
                revisionWordIds = pick.revisionWordIds,
                intellectualTopicId = pick.intellectualTopic?.id.orEmpty(),
                sanatanLessonId = pick.sanatanLesson?.id.orEmpty(),
                vocabShortageCount = pick.shortageCount
            )
            val data = mapOf(
                "id" to assignment.id,
                "userId" to uid,
                "dateIso" to dateIso,
                "vocabWordIds" to assignment.vocabWordIds,
                "completedWordIds" to assignment.completedWordIds,
                "revisionWordIds" to assignment.revisionWordIds,
                "intellectualTopicId" to assignment.intellectualTopicId,
                "sanatanLessonId" to assignment.sanatanLessonId,
                "vocabShortageCount" to assignment.vocabShortageCount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            dailyCol.document(docId).set(data, SetOptions.merge()).await()
            Result.success(assignment)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveDailyAssignmentProgress(assignment: LearnDailyAssignment): Result<Unit> = try {
        val uid = requireUserId()
        require(assignment.userId == uid)
        dailyCol.document(assignment.id).set(
            mapOf(
                "id" to assignment.id,
                "userId" to uid,
                "dateIso" to assignment.dateIso,
                "vocabWordIds" to assignment.vocabWordIds,
                "completedWordIds" to assignment.completedWordIds.distinct(),
                "revisionWordIds" to assignment.revisionWordIds,
                "intellectualTopicId" to assignment.intellectualTopicId,
                "sanatanLessonId" to assignment.sanatanLessonId,
                "vocabShortageCount" to assignment.vocabShortageCount,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun loadTestHistory(uid: String): Result<List<LearnWeeklyTestAttempt>> = try {
        val snap = testsCol.whereEqualTo("userId", uid).get().await()
        val list = snap.documents.mapNotNull { doc ->
            doc.data?.let { mapToTestAttempt(doc.id, it) }
        }.sortedByDescending { it.completedAtIso }
        Result.success(list)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveTestAttempt(attempt: LearnWeeklyTestAttempt): Result<Unit> = try {
        val uid = requireUserId()
        val docId = attempt.id.ifBlank { "${attempt.testType}_${uid}_${System.currentTimeMillis()}" }
        testsCol.document(docId).set(
            mapOf(
                "id" to docId,
                "userId" to uid,
                "testType" to attempt.testType,
                "weekKey" to attempt.weekKey,
                "questionIds" to attempt.questionIds,
                "selectedAnswers" to attempt.selectedAnswers,
                "score" to attempt.score,
                "totalQuestions" to attempt.totalQuestions,
                "percentage" to attempt.percentage,
                "incorrectQuestionIds" to attempt.incorrectQuestionIds,
                "shortageNote" to attempt.shortageNote,
                "completedAtIso" to attempt.completedAtIso,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- ADMIN CMS OPERATIONS (Protected by Firestore isAdmin() rules) ---

    suspend fun seedStarterLibrary(adminEmail: String): Result<Int> = try {
        requireUserId()
        val pack = LearnContentPackLoader.loadMerged(appContext)
        val writes = ArrayList<Pair<DocumentReference, Map<String, Any>>>(pack.totalCount)
        pack.vocabWords.forEach { w ->
            writes.add(vocabCol.document(w.id) to vocabToMap(w))
        }
        pack.grammarLessons.forEach { g ->
            writes.add(grammarCol.document(g.id) to grammarToMap(g))
        }
        pack.intellectualTopics.forEach { t ->
            writes.add(intellectualCol.document(t.id) to intellectualToMap(t))
        }
        pack.sanatanLessons.forEach { s ->
            writes.add(sanatanCol.document(s.id) to sanatanToMap(s))
        }
        pack.questions.forEach { q ->
            writes.add(questionsCol.document(q.id) to questionToMap(q))
        }
        pack.sources.forEach { src ->
            writes.add(
                sourcesCol.document(src.id) to mapOf(
                    "id" to src.id,
                    "title" to src.title,
                    "category" to src.category,
                    "authorOrEdition" to src.authorOrEdition,
                    "notes" to src.notes,
                    "updatedBy" to adminEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        // Firestore enforces a hard 500-write limit per batch.
        writes.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (ref, data) ->
                batch.set(ref, data, SetOptions.merge())
            }
            batch.commit().await()
        }
        recordVersionSnapshot(
            entityType = "master_pack",
            entityId = "batch_${System.currentTimeMillis()}",
            versionNumber = 4,
            summary = "Seeded ${writes.size} verified v4 Learn & Grow records (vocab=${pack.vocabWords.size}, grammar=${pack.grammarLessons.size}, intel=${pack.intellectualTopics.size}, sanatan=${pack.sanatanLessons.size}, q=${pack.questions.size}, sources=${pack.sources.size})",
            snapshotText = "${writes.size} records",
            adminEmail = adminEmail
        )
        Result.success(writes.size)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Safely upgrades only missing documents or records whose Firestore version is lower than
     * the bundled Master Pack version (e.g., v1 -> v2). Any record manually edited by an admin
     * (version >= pack version) is left untouched.
     */
    suspend fun upgradeOutdatedMasterDocs(
        adminEmail: String,
        existingLibrary: LearnLibrarySnapshot
    ): Result<Int> = try {
        requireUserId()
        val pack = LearnContentPackLoader.loadMerged(appContext)
        val vocabVersions = existingLibrary.vocabWords.associate { it.id to it.version }
        val grammarVersions = existingLibrary.grammarLessons.associate { it.id to it.version }
        val intelVersions = existingLibrary.intellectualTopics.associate { it.id to it.version }
        val sanatanVersions = existingLibrary.sanatanLessons.associate { it.id to it.version }
        val questionVersions = existingLibrary.questions.associate { it.id to it.version }
        val existingSourceIds = existingLibrary.sources.map { it.id }.toSet()

        val writes = ArrayList<Pair<DocumentReference, Map<String, Any>>>()
        pack.vocabWords.forEach { w ->
            val current = vocabVersions[w.id]
            if (current == null || current < w.version) {
                writes.add(vocabCol.document(w.id) to vocabToMap(w))
            }
        }
        pack.grammarLessons.forEach { g ->
            val current = grammarVersions[g.id]
            if (current == null || current < g.version) {
                writes.add(grammarCol.document(g.id) to grammarToMap(g))
            }
        }
        pack.intellectualTopics.forEach { t ->
            val current = intelVersions[t.id]
            if (current == null || current < t.version) {
                writes.add(intellectualCol.document(t.id) to intellectualToMap(t))
            }
        }
        pack.sanatanLessons.forEach { s ->
            val current = sanatanVersions[s.id]
            if (current == null || current < s.version) {
                writes.add(sanatanCol.document(s.id) to sanatanToMap(s))
            }
        }
        pack.questions.forEach { q ->
            val current = questionVersions[q.id]
            if (current == null || current < q.version) {
                writes.add(questionsCol.document(q.id) to questionToMap(q))
            }
        }
        pack.sources.forEach { src ->
            if (src.id !in existingSourceIds) {
                writes.add(
                    sourcesCol.document(src.id) to mapOf(
                        "id" to src.id,
                        "title" to src.title,
                        "category" to src.category,
                        "authorOrEdition" to src.authorOrEdition,
                        "notes" to src.notes,
                        "updatedBy" to adminEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        if (writes.isEmpty()) {
            return Result.success(0)
        }
        writes.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (ref, data) ->
                batch.set(ref, data, SetOptions.merge())
            }
            batch.commit().await()
        }
        recordVersionSnapshot(
            entityType = "master_pack_upgrade",
            entityId = "v3_${System.currentTimeMillis()}",
            versionNumber = 3,
            summary = "Upgraded ${writes.size} missing/outdated records to deep v3 (manual admin edits preserved)",
            snapshotText = "${writes.size} upgraded records",
            adminEmail = adminEmail
        )
        Result.success(writes.size)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun upsertVocabWord(
        word: LearnVocabWord,
        adminEmail: String,
        changeSummary: String = "Manual CMS save"
    ): Result<Unit> = try {
        requireUserId()
        val safeId = LearnBulkImportParser.sanitizeId(word.id.ifBlank { "v_${word.word}" })
        val nextVersion = word.version.coerceAtLeast(1)
        val finalWord = word.copy(id = safeId, version = nextVersion)
        vocabCol.document(safeId).set(vocabToMap(finalWord), SetOptions.merge()).await()
        recordVersionSnapshot("vocab", safeId, nextVersion, changeSummary, word.word, adminEmail)
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun bulkImportVocab(
        items: List<LearnVocabWord>,
        adminEmail: String
    ): Result<Int> = try {
        requireUserId()
        var written = 0
        items.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { word ->
                val safeId = LearnBulkImportParser.sanitizeId(word.id.ifBlank { "v_${word.word}" })
                batch.set(vocabCol.document(safeId), vocabToMap(word.copy(id = safeId)), SetOptions.merge())
                written++
            }
            batch.commit().await()
        }
        recordVersionSnapshot("vocab_bulk", "batch_${System.currentTimeMillis()}", 1, "Bulk imported $written words", "$written records", adminEmail)
        Result.success(written)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateItemStatus(
        entityType: String,
        itemId: String,
        newStatus: LearnContentStatus,
        publishDate: String,
        adminEmail: String
    ): Result<Unit> = try {
        requireUserId()
        val col = when (entityType) {
            "vocab" -> vocabCol
            "grammar" -> grammarCol
            "intellectual" -> intellectualCol
            "sanatan" -> sanatanCol
            "question" -> questionsCol
            else -> throw IllegalArgumentException("Unsupported entity type: $entityType")
        }
        col.document(itemId).update(
            mapOf(
                "status" to newStatus.wire,
                "publishDate" to publishDate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (newStatus == LearnContentStatus.SCHEDULED) {
            val schedId = "${entityType}_$itemId"
            scheduleCol.document(schedId).set(
                mapOf(
                    "id" to schedId,
                    "entityType" to entityType,
                    "entityId" to itemId,
                    "publishDate" to publishDate,
                    "status" to "scheduled",
                    "updatedBy" to adminEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        }
        recordVersionSnapshot(entityType, itemId, 1, "Status -> ${newStatus.wire} ($publishDate)", itemId, adminEmail)
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun loadVersionHistory(): Result<List<LearnContentVersion>> = try {
        val snap = versionsCol.get().await()
        val list = snap.documents.mapNotNull { doc ->
            doc.data?.let {
                LearnContentVersion(
                    id = doc.id,
                    entityType = it["entityType"] as? String ?: "",
                    entityId = it["entityId"] as? String ?: "",
                    versionNumber = (it["versionNumber"] as? Long)?.toInt() ?: 1,
                    summary = it["summary"] as? String ?: "",
                    snapshotJson = it["snapshotJson"] as? String ?: "",
                    editedByEmail = it["editedByEmail"] as? String ?: "",
                    createdAt = it["createdAt"] as? Timestamp
                )
            }
        }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(40)
        Result.success(list)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun recordVersionSnapshot(
        entityType: String,
        entityId: String,
        versionNumber: Int,
        summary: String,
        snapshotText: String,
        adminEmail: String
    ) {
        val vid = "${entityType}_${entityId}_${System.currentTimeMillis()}"
        versionsCol.document(vid).set(
            mapOf(
                "id" to vid,
                "entityType" to entityType,
                "entityId" to entityId,
                "versionNumber" to versionNumber,
                "summary" to summary.take(180),
                "snapshotJson" to snapshotText.take(1500),
                "editedByEmail" to adminEmail,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- MAPPERS ---

    private fun vocabToMap(w: LearnVocabWord): Map<String, Any> = mapOf(
        "id" to w.id,
        "word" to w.word,
        "pronunciation" to w.pronunciation,
        "englishMeaning" to w.englishMeaning,
        "hindiMeaning" to w.hindiMeaning,
        "partOfSpeech" to w.partOfSpeech,
        "level" to w.level,
        "examples" to w.examples,
        "synonyms" to w.synonyms,
        "antonyms" to w.antonyms,
        "commonMistake" to w.commonMistake,
        "practiceQuestion" to w.practiceQuestion,
        "practiceOptions" to w.practiceOptions,
        "correctOptionIndex" to w.correctOptionIndex,
        "practiceExplanation" to w.practiceExplanation,
        "status" to w.status,
        "publishDate" to w.publishDate,
        "version" to w.version,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun grammarToMap(g: LearnGrammarLesson): Map<String, Any> = mapOf(
        "id" to g.id,
        "chapterOrder" to g.chapterOrder,
        "topic" to g.topic,
        "level" to g.level,
        "englishExplanation" to g.englishExplanation,
        "hindiExplanation" to g.hindiExplanation,
        "rules" to g.rules,
        "examples" to g.examples,
        "commonMistakes" to g.commonMistakes,
        "dailyApplications" to g.dailyApplications,
        "exercisePrompt" to g.exercisePrompt,
        "exerciseAnswer" to g.exerciseAnswer,
        "status" to g.status,
        "publishDate" to g.publishDate,
        "version" to g.version,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun intellectualToMap(t: LearnIntellectualTopic): Map<String, Any> = mapOf(
        "id" to t.id,
        "title" to t.title,
        "topicCategory" to t.topicCategory,
        "level" to t.level,
        "explanation" to t.explanation,
        "facts" to t.facts,
        "practicalApplication" to t.practicalApplication,
        "questions" to t.questions.map { q ->
            mapOf(
                "prompt" to q.prompt,
                "options" to q.options,
                "correctOptionIndex" to q.correctOptionIndex,
                "explanation" to q.explanation
            )
        },
        "sourceReference" to t.sourceReference,
        "status" to t.status,
        "publishDate" to t.publishDate,
        "version" to t.version,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun sanatanToMap(s: LearnSanatanLesson): Map<String, Any> = mapOf(
        "id" to s.id,
        "title" to s.title,
        "sourceScripture" to s.sourceScripture,
        "reference" to s.reference,
        "originalSanskrit" to s.originalSanskrit,
        "hindiMeaning" to s.hindiMeaning,
        "englishExplanation" to s.englishExplanation,
        "commentaryNote" to s.commentaryNote,
        "practicalApplication" to s.practicalApplication,
        "takeaways" to s.takeaways,
        "questions" to s.questions.map { q ->
            mapOf(
                "prompt" to q.prompt,
                "options" to q.options,
                "correctOptionIndex" to q.correctOptionIndex,
                "explanation" to q.explanation
            )
        },
        "sourceEdition" to s.sourceEdition,
        "verified" to s.verified,
        "level" to s.level,
        "status" to s.status,
        "publishDate" to s.publishDate,
        "version" to s.version,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun questionToMap(q: LearnQuestion): Map<String, Any> = mapOf(
        "id" to q.id,
        "category" to q.category,
        "questionType" to q.questionType,
        "linkedItemId" to q.linkedItemId,
        "level" to q.level,
        "prompt" to q.prompt,
        "options" to q.options,
        "correctOptionIndex" to q.correctOptionIndex,
        "explanation" to q.explanation,
        "status" to q.status,
        "publishDate" to q.publishDate,
        "version" to q.version,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    @Suppress("UNCHECKED_CAST")
    private fun strList(map: Map<String, Any>, key: String): List<String> =
        (map[key] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

    private fun embeddedQuestions(map: Map<String, Any>): List<LearnEmbeddedQuestion> {
        val raw = map["questions"] as? List<*> ?: return emptyList()
        return raw.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            LearnEmbeddedQuestion(
                prompt = m["prompt"] as? String ?: "",
                options = (m["options"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                correctOptionIndex = (m["correctOptionIndex"] as? Number)?.toInt() ?: 0,
                explanation = m["explanation"] as? String ?: ""
            )
        }
    }

    private fun mapToVocabWord(id: String, m: Map<String, Any>) = LearnVocabWord(
        id = id,
        word = m["word"] as? String ?: "",
        pronunciation = m["pronunciation"] as? String ?: "",
        englishMeaning = m["englishMeaning"] as? String ?: "",
        hindiMeaning = m["hindiMeaning"] as? String ?: "",
        partOfSpeech = m["partOfSpeech"] as? String ?: "noun",
        level = m["level"] as? String ?: LearnLevel.BEGINNER.wire,
        examples = strList(m, "examples"),
        synonyms = strList(m, "synonyms"),
        antonyms = strList(m, "antonyms"),
        commonMistake = m["commonMistake"] as? String ?: "",
        practiceQuestion = m["practiceQuestion"] as? String ?: "",
        practiceOptions = strList(m, "practiceOptions"),
        correctOptionIndex = (m["correctOptionIndex"] as? Number)?.toInt() ?: 0,
        practiceExplanation = m["practiceExplanation"] as? String ?: "",
        status = m["status"] as? String ?: LearnContentStatus.APPROVED.wire,
        publishDate = m["publishDate"] as? String ?: "2026-01-01",
        version = (m["version"] as? Number)?.toInt() ?: 1,
        updatedAt = m["updatedAt"] as? Timestamp
    )

    private fun mapToGrammarLesson(id: String, m: Map<String, Any>) = LearnGrammarLesson(
        id = id,
        chapterOrder = (m["chapterOrder"] as? Number)?.toInt() ?: 1,
        topic = m["topic"] as? String ?: "",
        level = m["level"] as? String ?: LearnLevel.BEGINNER.wire,
        englishExplanation = m["englishExplanation"] as? String ?: "",
        hindiExplanation = m["hindiExplanation"] as? String ?: "",
        rules = strList(m, "rules"),
        examples = strList(m, "examples"),
        commonMistakes = strList(m, "commonMistakes"),
        dailyApplications = strList(m, "dailyApplications"),
        exercisePrompt = m["exercisePrompt"] as? String ?: "",
        exerciseAnswer = m["exerciseAnswer"] as? String ?: "",
        status = m["status"] as? String ?: LearnContentStatus.APPROVED.wire,
        publishDate = m["publishDate"] as? String ?: "2026-01-01",
        version = (m["version"] as? Number)?.toInt() ?: 1,
        updatedAt = m["updatedAt"] as? Timestamp
    )

    private fun mapToIntellectualTopic(id: String, m: Map<String, Any>) = LearnIntellectualTopic(
        id = id,
        title = m["title"] as? String ?: "",
        topicCategory = m["topicCategory"] as? String ?: "General Knowledge",
        level = m["level"] as? String ?: LearnLevel.BEGINNER.wire,
        explanation = m["explanation"] as? String ?: "",
        facts = strList(m, "facts"),
        practicalApplication = m["practicalApplication"] as? String ?: "",
        questions = embeddedQuestions(m),
        sourceReference = m["sourceReference"] as? String ?: "",
        status = m["status"] as? String ?: LearnContentStatus.APPROVED.wire,
        publishDate = m["publishDate"] as? String ?: "2026-01-01",
        version = (m["version"] as? Number)?.toInt() ?: 1,
        updatedAt = m["updatedAt"] as? Timestamp
    )

    private fun mapToSanatanLesson(id: String, m: Map<String, Any>) = LearnSanatanLesson(
        id = id,
        title = m["title"] as? String ?: "",
        sourceScripture = m["sourceScripture"] as? String ?: "",
        reference = m["reference"] as? String ?: "",
        originalSanskrit = m["originalSanskrit"] as? String ?: "",
        hindiMeaning = m["hindiMeaning"] as? String ?: "",
        englishExplanation = m["englishExplanation"] as? String ?: "",
        commentaryNote = m["commentaryNote"] as? String ?: "",
        practicalApplication = m["practicalApplication"] as? String ?: "",
        takeaways = strList(m, "takeaways"),
        questions = embeddedQuestions(m),
        sourceEdition = m["sourceEdition"] as? String ?: "",
        verified = m["verified"] as? Boolean ?: false,
        level = m["level"] as? String ?: LearnLevel.BEGINNER.wire,
        status = m["status"] as? String ?: LearnContentStatus.APPROVED.wire,
        publishDate = m["publishDate"] as? String ?: "2026-01-01",
        version = (m["version"] as? Number)?.toInt() ?: 1,
        updatedAt = m["updatedAt"] as? Timestamp
    )

    private fun mapToQuestion(id: String, m: Map<String, Any>) = LearnQuestion(
        id = id,
        category = m["category"] as? String ?: "vocab",
        questionType = m["questionType"] as? String ?: "meaning",
        linkedItemId = m["linkedItemId"] as? String ?: "",
        level = m["level"] as? String ?: LearnLevel.BEGINNER.wire,
        prompt = m["prompt"] as? String ?: "",
        options = strList(m, "options"),
        correctOptionIndex = (m["correctOptionIndex"] as? Number)?.toInt() ?: 0,
        explanation = m["explanation"] as? String ?: "",
        status = m["status"] as? String ?: LearnContentStatus.APPROVED.wire,
        publishDate = m["publishDate"] as? String ?: "2026-01-01",
        version = (m["version"] as? Number)?.toInt() ?: 1,
        updatedAt = m["updatedAt"] as? Timestamp
    )

    private fun mapToUserProfile(uid: String, m: Map<String, Any>): LearnUserProfile {
        val rawLevels = m["categoryLevels"] as? Map<*, *>
        val levels = mutableMapOf(
            LearnCategoryKey.VOCAB.wire to LearnLevel.BEGINNER.wire,
            LearnCategoryKey.GRAMMAR.wire to LearnLevel.BEGINNER.wire,
            LearnCategoryKey.INTELLECTUAL.wire to LearnLevel.BEGINNER.wire,
            LearnCategoryKey.SANATAN.wire to LearnLevel.BEGINNER.wire
        )
        rawLevels?.forEach { (k, v) ->
            if (k is String && v is String) levels[k] = LearnLevel.fromWire(v).wire
        }
        val rawScores = m["testScores"] as? Map<*, *>
        val scores = mutableMapOf<String, Int>()
        rawScores?.forEach { (k, v) ->
            if (k is String && v is Number) scores[k] = v.toInt()
        }
        val rawCatAttempted = m["categoryAttempted"] as? Map<*, *>
        val catAttempted = mutableMapOf<String, Int>()
        rawCatAttempted?.forEach { (k, v) ->
            if (k is String && v is Number) catAttempted[k] = v.toInt()
        }
        val rawCatCorrect = m["categoryCorrect"] as? Map<*, *>
        val catCorrect = mutableMapOf<String, Int>()
        rawCatCorrect?.forEach { (k, v) ->
            if (k is String && v is Number) catCorrect[k] = v.toInt()
        }
        return LearnUserProfile(
            userId = uid,
            categoryLevels = levels,
            dailyStreak = (m["dailyStreak"] as? Number)?.toInt() ?: 0,
            lastStudyDate = m["lastStudyDate"] as? String ?: "",
            learnedWordIds = strList(m, "learnedWordIds"),
            completedGrammarIds = strList(m, "completedGrammarIds"),
            completedIntellectualIds = strList(m, "completedIntellectualIds"),
            completedSanatanIds = strList(m, "completedSanatanIds"),
            completedTestIds = strList(m, "completedTestIds"),
            testScores = scores,
            bookmarkedIds = strList(m, "bookmarkedIds"),
            weakWordIds = strList(m, "weakWordIds"),
            revisionQueueIds = strList(m, "revisionQueueIds"),
            totalTestsAttempted = (m["totalTestsAttempted"] as? Number)?.toInt() ?: 0,
            totalScorePercentSum = (m["totalScorePercentSum"] as? Number)?.toInt() ?: 0,
            totalStudySeconds = (m["totalStudySeconds"] as? Number)?.toLong() ?: 0L,
            todayStudyDate = m["todayStudyDate"] as? String ?: "",
            todayStudySeconds = (m["todayStudySeconds"] as? Number)?.toInt() ?: 0,
            totalQuestionsAnswered = (m["totalQuestionsAnswered"] as? Number)?.toInt() ?: 0,
            totalQuestionsCorrect = (m["totalQuestionsCorrect"] as? Number)?.toInt() ?: 0,
            todayQuestionsAnswered = (m["todayQuestionsAnswered"] as? Number)?.toInt() ?: 0,
            categoryAttempted = catAttempted,
            categoryCorrect = catCorrect,
            lastOpenedCategory = m["lastOpenedCategory"] as? String ?: "",
            lastOpenedTopicId = m["lastOpenedTopicId"] as? String ?: "",
            lastOpenedTitle = m["lastOpenedTitle"] as? String ?: "",
            failedTestIds = strList(m, "failedTestIds"),
            updatedAt = m["updatedAt"] as? Timestamp
        )
    }

    private fun mapToDailyAssignment(id: String, m: Map<String, Any>) = LearnDailyAssignment(
        id = id,
        userId = m["userId"] as? String ?: "",
        dateIso = m["dateIso"] as? String ?: "",
        vocabWordIds = strList(m, "vocabWordIds"),
        completedWordIds = strList(m, "completedWordIds"),
        revisionWordIds = strList(m, "revisionWordIds"),
        intellectualTopicId = m["intellectualTopicId"] as? String ?: "",
        sanatanLessonId = m["sanatanLessonId"] as? String ?: "",
        vocabShortageCount = (m["vocabShortageCount"] as? Number)?.toInt() ?: 0,
        updatedAt = m["updatedAt"] as? Timestamp
    )

    private fun mapToTestAttempt(id: String, m: Map<String, Any>): LearnWeeklyTestAttempt {
        val rawAnswers = m["selectedAnswers"] as? Map<*, *>
        val answers = mutableMapOf<String, Int>()
        rawAnswers?.forEach { (k, v) ->
            if (k is String && v is Number) answers[k] = v.toInt()
        }
        return LearnWeeklyTestAttempt(
            id = id,
            userId = m["userId"] as? String ?: "",
            testType = m["testType"] as? String ?: "weekly_vocab",
            weekKey = m["weekKey"] as? String ?: "",
            questionIds = strList(m, "questionIds"),
            selectedAnswers = answers,
            score = (m["score"] as? Number)?.toInt() ?: 0,
            totalQuestions = (m["totalQuestions"] as? Number)?.toInt() ?: 0,
            percentage = (m["percentage"] as? Number)?.toInt() ?: 0,
            incorrectQuestionIds = strList(m, "incorrectQuestionIds"),
            shortageNote = m["shortageNote"] as? String ?: "",
            completedAtIso = m["completedAtIso"] as? String ?: "",
            updatedAt = m["updatedAt"] as? Timestamp
        )
    }
}
