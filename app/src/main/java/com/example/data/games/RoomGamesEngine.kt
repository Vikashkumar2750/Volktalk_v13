package com.example.data.games

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Random

private val Context.roomGamesDataStore by preferencesDataStore(name = "vdaa_room_games_history")

enum class RoomGameType(val wireValue: String, val displayName: String, val badgeEmoji: String) {
    RAPID_FIRE("rapid_fire", "Rapid Fire", "⚡"),
    TRUTH_DARE("truth_dare", "Truth & Dare", "🎭"),
    DEBATE("debate", "Debatable Topics", "⚖️");

    companion object {
        fun fromWire(value: String?): RoomGameType? = entries.firstOrNull {
            it.wireValue.equals(value?.trim(), ignoreCase = true)
        }
    }
}

data class RoomGamePrompt(
    val id: String,
    val gameType: RoomGameType,
    val subMode: String = "",
    val category: String = "",
    val promptText: String,
    val optionA: String = "",
    val optionB: String = ""
)

data class RoomGamesBank(
    val rapidFire: List<RoomGamePrompt> = emptyList(),
    val truthDare: List<RoomGamePrompt> = emptyList(),
    val debate: List<RoomGamePrompt> = emptyList()
) {
    fun promptsFor(type: RoomGameType, subModeFilter: String? = null): List<RoomGamePrompt> {
        val base = when (type) {
            RoomGameType.RAPID_FIRE -> rapidFire
            RoomGameType.TRUTH_DARE -> truthDare
            RoomGameType.DEBATE -> debate
        }
        val cleanSub = subModeFilter?.trim()?.lowercase().orEmpty()
        if (type == RoomGameType.TRUTH_DARE && (cleanSub == "truth" || cleanSub == "dare")) {
            return base.filter { it.subMode.equals(cleanSub, ignoreCase = true) }
        }
        return base
    }
}

/**
 * Local zero-cost Room Games Engine with:
 * - 360+ curated Hinglish/English PG-13 prompts bundled in res/raw/room_games_bank.json
 * - Deterministic Daily IST (Asia/Kolkata) deck rotation so every day at 12:00 AM IST feels fresh
 * - 14-day local DataStore anti-repeat history + session-level usedPromptIds exclusion
 */
class RoomGamesEngine(private val context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    private var cachedBank: RoomGamesBank? = null

    fun loadBank(): RoomGamesBank {
        cachedBank?.let { return it }
        val loaded = try {
            appContext.resources.openRawResource(R.raw.room_games_bank).use { stream ->
                val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                parseBankJson(text)
            }
        } catch (_: Exception) {
            RoomGamesBank()
        }
        cachedBank = loaded
        return loaded
    }

    suspend fun getRecentlyPlayedIds(
        type: RoomGameType,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Set<String> {
        return try {
            val prefs = appContext.roomGamesDataStore.data.first()
            val raw = prefs[historyKeyFor(type)].orEmpty()
            parseRecentHistory(raw, nowEpochMs).keys
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun recordPromptPlayed(
        type: RoomGameType,
        promptId: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        val cleanId = promptId.trim()
        if (cleanId.isBlank()) return
        try {
            appContext.roomGamesDataStore.edit { prefs ->
                val key = historyKeyFor(type)
                val current = parseRecentHistory(prefs[key].orEmpty(), nowEpochMs).toMutableMap()
                current[cleanId] = nowEpochMs
                // Keep rolling cap of MAX_HISTORY_PER_GAME newest entries within 14-day window
                val trimmed = current.entries
                    .sortedByDescending { it.value }
                    .take(MAX_HISTORY_PER_GAME)
                    .associate { it.key to it.value }
                prefs[key] = serializeHistory(trimmed)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun pickNextPrompt(
        type: RoomGameType,
        sessionUsedIds: List<String> = emptyList(),
        subModeFilter: String? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): RoomGamePrompt? {
        val bank = loadBank()
        val recentIds = getRecentlyPlayedIds(type, nowEpochMs)
        val picked = selectNextPromptPure(
            bank = bank,
            type = type,
            istDateKey = currentIstDateKey(nowEpochMs),
            sessionUsedIds = sessionUsedIds.toSet(),
            recent14DayIds = recentIds,
            subModeFilter = subModeFilter
        )
        if (picked != null) {
            recordPromptPlayed(type, picked.id, nowEpochMs)
        }
        return picked
    }

    private fun historyKeyFor(type: RoomGameType) = stringPreferencesKey("history_${type.wireValue}")

    companion object {
        const val DAILY_FRESH_DECK_SIZE = 25
        const val FOURTEEN_DAYS_MS = 14L * 24L * 60L * 60L * 1000L
        const val MAX_HISTORY_PER_GAME = 80
        private val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

        fun currentIstDateKey(nowEpochMs: Long = System.currentTimeMillis()): String {
            return Instant.ofEpochMilli(nowEpochMs).atZone(IST_ZONE).toLocalDate().format(DATE_FMT)
        }

        fun parseBankJson(rawJson: String): RoomGamesBank {
            val root = JSONObject(rawJson)
            val rfList = mutableListOf<RoomGamePrompt>()
            val rfArr = root.optJSONArray("rapid_fire")
            if (rfArr != null) {
                for (i in 0 until rfArr.length()) {
                    val obj = rfArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val prompt = obj.optString("prompt").trim()
                    if (id.isNotBlank() && prompt.isNotBlank()) {
                        rfList += RoomGamePrompt(
                            id = id,
                            gameType = RoomGameType.RAPID_FIRE,
                            category = obj.optString("category").trim(),
                            promptText = prompt
                        )
                    }
                }
            }

            val tdList = mutableListOf<RoomGamePrompt>()
            val tdArr = root.optJSONArray("truth_dare")
            if (tdArr != null) {
                for (i in 0 until tdArr.length()) {
                    val obj = tdArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val prompt = obj.optString("prompt").trim()
                    val subMode = obj.optString("subMode").trim().lowercase()
                    if (id.isNotBlank() && prompt.isNotBlank() && (subMode == "truth" || subMode == "dare")) {
                        tdList += RoomGamePrompt(
                            id = id,
                            gameType = RoomGameType.TRUTH_DARE,
                            subMode = subMode,
                            category = obj.optString("category").trim(),
                            promptText = prompt
                        )
                    }
                }
            }

            val dbList = mutableListOf<RoomGamePrompt>()
            val dbArr = root.optJSONArray("debate")
            if (dbArr != null) {
                for (i in 0 until dbArr.length()) {
                    val obj = dbArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val prompt = obj.optString("prompt").trim()
                    val optionA = obj.optString("optionA").trim()
                    val optionB = obj.optString("optionB").trim()
                    if (id.isNotBlank() && prompt.isNotBlank() && optionA.isNotBlank() && optionB.isNotBlank()) {
                        dbList += RoomGamePrompt(
                            id = id,
                            gameType = RoomGameType.DEBATE,
                            category = obj.optString("category").trim(),
                            promptText = prompt,
                            optionA = optionA,
                            optionB = optionB
                        )
                    }
                }
            }

            return RoomGamesBank(
                rapidFire = rfList,
                truthDare = tdList,
                debate = dbList
            )
        }

        /**
         * Produces a deterministic daily-shuffled deck for [type] on [istDateKey].
         * Same IST date => identical daily order across sessions; next IST date => fresh daily order.
         */
        fun buildDailyDeck(
            bank: RoomGamesBank,
            type: RoomGameType,
            istDateKey: String,
            subModeFilter: String? = null
        ): List<RoomGamePrompt> {
            val pool = bank.promptsFor(type, subModeFilter)
            if (pool.size <= 1) return pool
            val seedString = "${type.wireValue}|${subModeFilter?.lowercase().orEmpty()}|$istDateKey"
            var seed = 1125899906842597L
            for (ch in seedString) {
                seed = 31L * seed + ch.code.toLong()
            }
            val mutable = pool.toMutableList()
            val rng = Random(seed)
            for (i in mutable.lastIndex downTo 1) {
                val j = rng.nextInt(i + 1)
                val tmp = mutable[i]
                mutable[i] = mutable[j]
                mutable[j] = tmp
            }
            return mutable
        }

        /**
         * Picks the next prompt using:
         * 1) Today's Fresh Daily Deck (first 25 of daily IST shuffle) excluding sessionUsedIds AND recent14DayIds
         * 2) Remaining bank prompts (beyond 25) excluding sessionUsedIds AND recent14DayIds
         * 3) Fallback excluding only sessionUsedIds (if user played all prompts in 14 days)
         * 4) Final full-deck cycle fallback
         */
        fun selectNextPromptPure(
            bank: RoomGamesBank,
            type: RoomGameType,
            istDateKey: String,
            sessionUsedIds: Set<String> = emptySet(),
            recent14DayIds: Set<String> = emptySet(),
            subModeFilter: String? = null
        ): RoomGamePrompt? {
            val deck = buildDailyDeck(bank, type, istDateKey, subModeFilter)
            if (deck.isEmpty()) return null

            val todayFresh = deck.take(DAILY_FRESH_DECK_SIZE)
            val restOfBank = deck.drop(DAILY_FRESH_DECK_SIZE)

            todayFresh.firstOrNull { it.id !in sessionUsedIds && it.id !in recent14DayIds }?.let { return it }
            restOfBank.firstOrNull { it.id !in sessionUsedIds && it.id !in recent14DayIds }?.let { return it }
            deck.firstOrNull { it.id !in sessionUsedIds }?.let { return it }
            return deck.first()
        }

        internal fun parseRecentHistory(raw: String, nowEpochMs: Long): Map<String, Long> {
            if (raw.isBlank()) return emptyMap()
            val cutoff = nowEpochMs - FOURTEEN_DAYS_MS
            val result = linkedMapOf<String, Long>()
            raw.split(',').forEach { entry ->
                val parts = entry.split(':')
                if (parts.size == 2) {
                    val id = parts[0].trim()
                    val ts = parts[1].trim().toLongOrNull() ?: return@forEach
                    if (id.isNotBlank() && ts >= cutoff) {
                        result[id] = ts
                    }
                }
            }
            return result
        }

        internal fun serializeHistory(map: Map<String, Long>): String {
            return map.entries.joinToString(",") { "${it.key}:${it.value}" }
        }
    }
}
