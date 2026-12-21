package com.example.data.moderation

import java.text.Normalizer

data class ProfanityCheckResult(
    val isBlocked: Boolean,
    val message: String = ""
)

/**
 * Real-time Hindi & Hinglish (Devanagari + Romanized Hindi) profanity & abuse filter.
 * Prevents abusive words, slurs, leetspeak obfuscations, spaced-out evasion, and
 * elongated spellings from being sent in Voice Room chat, Private Inbox chat,
 * or Room titles/descriptions.
 */
object HindiProfanityFilter {

    const val BLOCKED_MESSAGE_REASON =
        "Message blocked: Abusive Hindi or inappropriate language is not allowed in chat or rooms."

    const val BLOCKED_ROOM_TEXT_REASON =
        "Blocked: Room title or description contains abusive Hindi or inappropriate language."

    // Short / ambiguous tokens matched strictly on word boundaries to prevent English false positives
    // (e.g., "because", "welcome", "public", "sales", "salary", "document", "music").
    private val exactWordLatinTerms: Set<String> = setOf(
        "bc", "mc", "bkl", "mkc", "tmkc", "tmkb", "bsdk", "bhdk", "ckm", "bkb", "mkl", "lkb",
        "chut", "choot", "chutd", "chutad", "chootad",
        "lund", "loda", "lode", "lodu", "lauda", "laude", "lawda", "lawde", "lavda", "lavde", "laura", "laure",
        "gand", "gaand", "gnd", "gandu", "gaandu", "gndu",
        "chod", "chodu", "chud", "chuda", "chudi", "chudai", "chudwa", "chudwana", "chodna", "chodne", "choda",
        "rand", "raand", "randi", "randwa", "randibaaz",
        "jhant", "jhaant", "jhantu", "jhaantu", "jhat", "jhatu",
        "tatte", "tatta", "tatti", "tati",
        "kutta", "kutte", "kutti", "kutiya", "kuttiya",
        "suar", "suwar", "suaar",
        "harami", "haramkhor", "haramzada", "haramzadi", "haraami", "haramjade",
        "kamina", "kamine", "kameena", "kameene", "kamini", "kameeni",
        "chinal", "chinaal", "chhinal", "chhinaal",
        "bhadwa", "bhadwe", "bhadva", "bhadve", "bhadvagiri",
        "dalla", "dalle", "dalal",
        "hijda", "hijra", "hijde", "chhakka", "chakka", "chhakke",
        "saala", "saale", "saali", "sala", "sale", "sali",
        "muth", "mutthal", "muthal", "muthbaaz",
        "chuchi", "chuchiya", "chuchiyan", "boobe", "bubbe",
        "pataka", "bhen", "behna" // only matched inside compound phrases below, keep clean single words out!
    ).minus(setOf("pataka", "bhen", "behna"))

    // Unambiguous Romanized Hindi / Hinglish abusive stems matched even inside compound words
    // (e.g., "tu_madarchod123", "oyebhosdike", "chutiyapa").
    private val substringLatinTerms: Set<String> = setOf(
        "madarchod", "maderchod", "madarchoot", "madarchut", "madarjat", "madarjaat", "madarchd",
        "bhenchod", "behenchod", "behanchod", "bhnchod", "banchod", "bahenchod", "bhenchd", "bhenchot",
        "betichod", "baapchod", "maachod", "machod", "behnchod", "bhainchod",
        "bhosdike", "bhosadike", "bhosdi", "bhosda", "bhosada", "bhosadi", "bhosad", "bhosri", "bhosrike", "bhosdiwale", "bhosdiwala",
        "chutiya", "chutiye", "chutiyapa", "chutiyap", "chootiya", "chootiye", "chutya", "chutye", "chutiyaap",
        "chutmarike", "chutmarika", "chutmari", "chutmaar", "chootmarike",
        "bakchod", "bakchodi", "bakchodu",
        "behenkelode", "bhenkelode", "behenkaloda", "bhenkaloda", "behenkichut", "bhenkichut",
        "maakichut", "makichut", "maakabhosda", "makabhosda", "maakelode", "terimaaki", "terimaki",
        "teribehenki", "teribhenki", "terimaaka",
        "gandmara", "gaandmara", "gandmar", "gaandmar", "gandphat", "gaandphat", "gandfat", "gaandfat",
        "gandwa", "gaandwa", "gandchatai", "gandmasti",
        "lundfakir", "lundbhakt", "lundchusa", "laudachusa", "laudelasun", "lodelasun",
        "randikhana", "randibazi", "randibaazi", "randi", "randwa",
        "haramzada", "haramzadi", "haramjade", "haramjadi", "haramkhor", "haramipana",
        "bhadwa", "bhadwe", "bhadva", "bhadve",
        "chinal", "chinaal", "chhinal", "chhinaal",
        "jhaantu", "jhantu", "jhaant",
        "kaminey", "kameeney", "kuttiya",
        "ullukapattha", "ullukapatha", "gadhekiaulad", "kuttekiaulad", "suarkiaulad",
        "chudakkad", "chudwa", "chudai", "chodu"
    )

    // Multi-word Romanized Hindi abusive phrases
    private val latinPhrases: List<String> = listOf(
        "teri maa", "teri ma", "teri behen", "teri bhen", "teri bahan",
        "maa ki chut", "ma ki chut", "maa ka bhosda", "ma ka bhosda", "maa ke lode", "ma ke lode",
        "behen ki chut", "bhen ki chut", "behen ke lode", "bhen ke lode", "behen ka loda", "bhen ka loda",
        "behen ke laude", "bhen ke laude", "behen ki laudi", "bhen ki laudi",
        "gand mara", "gaand mara", "gand marwa", "gaand marwa", "gand me dal", "gaand me dal",
        "gand mein dal", "gaand mein dal", "gand phat", "gaand phat", "gand fat", "gaand fat",
        "lund le", "lauda le", "loda le", "lund chus", "lauda chus", "loda chus",
        "chut mar", "choot mar", "chut chaat", "choot chaat",
        "ullu ka pattha", "ullu ke patthe", "kutte ki aulad", "suar ki aulad", "gadhe ki aulad",
        "kutta kamina", "kutte kamine", "harami sala", "harami saale",
        "nikal laude", "nikal lawde", "nikal lode", "bhaag bsdk", "bhag bsdk",
        "chup bsdk", "chup bc", "chup mc", "abe bc", "abe mc", "abey bc", "abey mc",
        "teri aukaat", "baap ko mat sikha"
    ).filterNot { it == "teri aukaat" || it == "baap ko mat sikha" } // keep strictly abusive profanity

    // Devanagari Hindi script abusive words & stems
    private val devanagariTerms: Set<String> = setOf(
        "मादरचोद", "मादरचोत", "मादरजात",
        "बहनचोद", "भेनचोद", "बहिनचोद", "बहनचोत", "बेटीचोद", "बापचोद", "मांचोद",
        "भोसड़ी", "भोसड़ीके", "भोसडी", "भोसडीके", "भोसड़ा", "भोसडा", "भोसड़ीवाले", "भोसरीके", "भोसरी",
        "चूतिया", "चूतिये", "चूतियापा", "चूतियापंती", "चूत", "चूतड़", "चूतड", "चूतमारी", "चूतमारिके",
        "लौड़ा", "लौड़े", "लौडा", "लौडे", "लवड़ा", "लवड़े", "लंड", "लण्ड", "लोड़ा", "लोड़े", "लोडा", "लोडे", "लोडू",
        "गांड", "गांड़", "गांडू", "गांड़ू", "गांडमरा", "गांडफट",
        "हरामी", "हरामजादा", "हरामजादी", "हरामजादे", "हरामखोर", "हरामज़ादा", "हरामज़ादी",
        "कमीना", "कमीने", "कमीनी",
        "रंडी", "रांड", "रंडवा", "रंडीखाना", "रंडीबाज़", "रंडीबाज",
        "छिनाल", "चिनाल",
        "कुत्ता", "कुत्ते", "कुतिया", "कुत्तिया",
        "सुअर", "सूअर", "सुवर",
        "झांट", "झाँट", "झांटू", "झाँटू",
        "टट्टे", "टट्टा", "टट्टी",
        "बकचोद", "बकचोदी",
        "चोद", "चोदना", "चोदू", "चुदाई", "चुदवा", "चुदवाना",
        "भड़वा", "भडवा", "भड़वे", "भडवे",
        "दल्ला", "दल्ले",
        "हिजड़ा", "हिजडा", "हिजड़े", "छक्का", "छक्के",
        "मुठ", "मुट्ठल", "मुठ्ठल",
        "चूची", "चूचियां", "चूचियाँ",
        "साला", "साले", "साली",
        "तेरी माँ", "तेरी मां", "माँ की चूत", "मां की चूत", "माँ का भोसड़ा", "मां का भोसड़ा",
        "बहन की चूत", "बहन के लौड़े", "बहन के लोड़े", "गांड मरा", "गांड मरवा",
        "उल्लू का पट्ठा", "कुत्ते की औलाद", "सूअर की औलाद"
    )

    private val zeroWidthRegex = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\uFEFF\\u00AD]")
    private val combiningLatinDiacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")

    fun containsHindiProfanity(input: String): Boolean {
        if (input.isBlank()) return false

        val cleanedRaw = zeroWidthRegex.replace(input, "").trim()
        if (cleanedRaw.isEmpty()) return false

        // 1. Check Devanagari script terms (direct + punctuation-stripped)
        val devCompact = cleanedRaw.replace(Regex("[\\p{Punct}\\s]+"), "")
        for (term in devanagariTerms) {
            if (cleanedRaw.contains(term)) return true
            val termNoSpaces = term.replace(" ", "")
            if (termNoSpaces.length >= 3 && devCompact.contains(termNoSpaces)) return true
        }

        // 2. Normalize Latin / Hinglish text (diacritics + leetspeak)
        val normalizedLatin = normalizeLatin(cleanedRaw)
        if (normalizedLatin.isEmpty()) return false

        // Collapse excessive repeated letters (e.g. "bcccc" -> "bc", "chutiiiiyaaa" -> "chutiya")
        val collapsedSingle = collapseRepeatedChars(normalizedLatin, maxRepeat = 1)
        val collapsedDouble = collapseRepeatedChars(normalizedLatin, maxRepeat = 2)

        val candidates = listOf(normalizedLatin, collapsedDouble, collapsedSingle).distinct()

        for (candidate in candidates) {
            // 2a. Multi-word abusive phrases
            val spaceNorm = candidate
                .replace(Regex("[^a-z]+"), " ")
                .trim()
                .replace(whitespaceRegex, " ")

            for (phrase in latinPhrases) {
                if (containsWholePhrase(spaceNorm, phrase)) return true
            }

            // 2b. Word-tokenized checks
            val words = spaceNorm.split(' ').filter { it.isNotEmpty() }
            for (word in words) {
                if (word in exactWordLatinTerms) return true
                for (stem in substringLatinTerms) {
                    if (word.contains(stem)) return true
                }
            }

            // 2c. Compacted check for space/punctuation-split obfuscation (e.g., "b.c", "m c", "b-h-o-s-d-i")
            val mergedSpacedSingles = mergeSingleLetterRuns(words)
            for (merged in mergedSpacedSingles) {
                if (merged in exactWordLatinTerms) return true
                for (stem in substringLatinTerms) {
                    if (merged.contains(stem)) return true
                }
            }

            // 2d. Full punctuation-stripped check for unmistakable long slurs (length >= 6)
            val strippedAll = candidate.replace(Regex("[^a-z]"), "")
            for (stem in substringLatinTerms) {
                if (stem.length >= 6 && strippedAll.contains(stem)) return true
            }
        }

        return false
    }

    fun checkChatMessage(input: String): ProfanityCheckResult {
        return if (containsHindiProfanity(input)) {
            ProfanityCheckResult(isBlocked = true, message = BLOCKED_MESSAGE_REASON)
        } else {
            ProfanityCheckResult(isBlocked = false)
        }
    }

    fun checkRoomMetadata(title: String, description: String): ProfanityCheckResult {
        return if (containsHindiProfanity(title) || containsHindiProfanity(description)) {
            ProfanityCheckResult(isBlocked = true, message = BLOCKED_ROOM_TEXT_REASON)
        } else {
            ProfanityCheckResult(isBlocked = false)
        }
    }

    private fun normalizeLatin(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            // Only decompose Latin-range characters so Devanagari stays untouched
            if (ch.code in 0x00C0..0x024F) {
                val decomposed = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
                sb.append(combiningLatinDiacriticsRegex.replace(decomposed, ""))
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
            .lowercase()
            .replace('0', 'o')
            .replace('1', 'i')
            .replace('!', 'i')
            .replace('3', 'e')
            .replace('4', 'a')
            .replace('@', 'a')
            .replace('$', 's')
            .replace('5', 's')
            .replace('7', 't')
            .replace('*', ' ')
    }

    private fun collapseRepeatedChars(text: String, maxRepeat: Int): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        var last = '\u0000'
        var count = 0
        for (ch in text) {
            if (ch == last && ch in 'a'..'z') {
                count++
                if (count <= maxRepeat) sb.append(ch)
            } else {
                last = ch
                count = 1
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun containsWholePhrase(normalizedSpaceText: String, phrase: String): Boolean {
        val padded = " $normalizedSpaceText "
        return padded.contains(" $phrase ")
    }

    /**
     * Merges consecutive single-letter tokens (e.g. ["b", "c"] -> ["bc"], ["b", "h", "o", "s", "d", "i"] -> ["bhosdi"])
     * to catch spaced/dotted evasion like "b.c" or "m c" without gluing normal words together.
     */
    private fun mergeSingleLetterRuns(words: List<String>): List<String> {
        val merged = mutableListOf<String>()
        val run = StringBuilder()
        for (w in words) {
            if (w.length == 1 && w[0] in 'a'..'z') {
                run.append(w)
            } else {
                if (run.length >= 2) merged.add(run.toString())
                run.clear()
            }
        }
        if (run.length >= 2) merged.add(run.toString())
        return merged
    }
}
