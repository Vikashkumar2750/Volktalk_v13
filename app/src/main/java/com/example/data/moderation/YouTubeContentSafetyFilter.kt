package com.example.data.moderation

import java.text.Normalizer

data class YouTubeSafetyDecision(
    val isAllowed: Boolean,
    val reason: String = ""
)

/**
 * Multi-layer safety filter for YouTube room search queries, search results, and pasted links.
 * Blocks sexual/adult/NSFW content, vulnerable/exploitation/self-harm/extreme violence,
 * hate speech/slurs, and English + Hindi/Hinglish abusive language while avoiding false positives
 * on normal Bollywood, Punjabi, Indie, Devotional, and International songs.
 */
object YouTubeContentSafetyFilter {

    const val BLOCKED_QUERY_REASON =
        "Search blocked: Sexual, vulnerable, hateful, or abusive content is not allowed in rooms."

    const val BLOCKED_VIDEO_REASON =
        "Video blocked: This video contains restricted sexual, vulnerable, hateful, or abusive content."

    // Short or ambiguous terms matched strictly on whole-word boundaries to prevent false positives
    // (e.g., "title", "classic", "assistant", "cocktail", "grape", "passion", "skill").
    private val exactWordBlockedTerms: Set<String> = setOf(
        // Sexual / Adult / NSFW
        "porn", "porno", "xxx", "nsfw", "nude", "nudes", "nudity", "naked", "sex", "sexy",
        "sexual", "sexuality", "sextape", "erotic", "erotica", "hentai", "fetish", "bdsm",
        "orgasm", "masturbate", "masturbation", "blowjob", "handjob", "footjob", "rimjob",
        "boob", "boobs", "breast", "breasts", "nipple", "nipples", "tit", "tits", "titties",
        "pussy", "vagina", "penis", "cock", "dick", "dicks", "dildo", "vibrator", "cum",
        "cumming", "ejaculate", "anal", "milf", "incest", "threesome", "foursome", "gangbang",
        "escort", "prostitute", "prostitution", "stripper", "striptease", "playboy", "onlyfans",
        "chudai", "suhagraat", "suhagrat", "kamasutra", "ullu", "kooku", "primeshots", "altbalaji",
        "bhabhi", "savita", "desisex", "desiporn", "mms", "leaked", "uncut",
        // Vulnerable / Child Safety / Self-Harm / Extreme Violence
        "csam", "cp", "lolita", "pedophile", "paedophile", "pedo", "rape", "rapist", "molest",
        "molestation", "suicide", "suicidal", "gore", "behead", "beheading", "torture",
        "necrophilia", "bestiality", "zoophilia", "isis", "jihadist", "terrorist",
        // Hate Speech / Racial, Communal, Casteist, Homophobic Slurs
        "nazi", "nazis", "kkk", "genocide", "nigger", "nigga", "faggot", "fag", "dyke",
        "kike", "chink", "spic", "wetback", "paki", "retard", "retarded", "katua", "katwa",
        "chamar", "bhangi", "mleccha",
        // English & Hinglish Abusive / Profane Terms
        "fuck", "fucked", "fucker", "fucking", "fck", "fuk", "motherfucker", "mf",
        "shit", "shitty", "bullshit", "bitch", "bitches", "bastard", "asshole", "arsehole",
        "cunt", "slut", "whore", "dickhead", "dumbass", "jackass", "piss", "crap",
        "gaali", "gali", "gaaliya", "galiya", "galiyan", "gaaliyan", "abusive", "abuse"
    )

    // Unambiguous multi-character stems caught even when glued into compound words or URLs
    private val substringBlockedStems: Set<String> = setOf(
        "pornhub", "xvideos", "xnxx", "brazzers", "redtube", "xhamster", "youporn", "spankbang",
        "onlyfans", "chaturbate", "stripchat", "camgirl", "camsex", "sexvideo", "sexvideos",
        "sexscene", "sexscenes", "sexyvideo", "sexygirl", "sexygirls", "hotbhabhi", "desibhabhi",
        "devarbhabhi", "bluefilm", "adultvideo", "adultmovie", "adultwebseries", "hotwebseries",
        "boldscene", "kissingscene", "bedroomscene", "suhagraat", "suhagrat", "kamasutra",
        "striptease", "blowjob", "handjob", "gangbang", "creampie", "deepthroat", "cunnilingus",
        "masturbat", "ejaculat", "pornograph", "hentai", "stepmom", "stepsis", "stepbrother",
        "childporn", "pedophil", "paedophil", "necrophil", "bestialit", "zoophil",
        "motherfuck", "cocksuck", "sonofabitch", "pieceofshit", "bullshit", "dumbass",
        "whitesupremac", "ethniccleans", "hatespeech", "islamophob", "hinduphob", "antisemit",
        "nangiladki", "gandifilm", "ashleel", "ashlil"
    )

    // Multi-word sexual, vulnerable, hateful, and abusive phrases
    private val blockedPhrases: List<String> = listOf(
        // Sexual / Adult
        "18 plus", "adult only", "adults only", "blue film", "bf video", "bf movie", "bf hindi",
        "hot girl", "hot girls", "hot woman", "hot lady", "hot aunty", "hot bhabhi", "hot wife",
        "hot scene", "hot scenes", "bold scene", "bold scenes", "kissing scene", "lip lock",
        "bedroom romance", "bedroom scene", "hot romance", "romantic night", "first night",
        "hot massage", "nude massage", "oil massage", "body massage", "hot yoga", "naked yoga",
        "hot bikini", "bikini try on", "transparent saree", "transparent dress", "nip slip",
        "wardrobe malfunction", "hot dance", "sexy dance", "dirty dance", "item nude",
        "web series hot", "web series bold", "web series uncut", "ullu web", "kooku web",
        "double meaning", "non veg jokes", "dirty jokes", "adult comedy", "adult jokes",
        "call girl", "red light area", "gb road", "sonagachi",
        // Vulnerable / Child Safety / Self-Harm / Extreme Violence
        "child porn", "child abuse", "child exploitation", "child trafficking", "sexual exploitation",
        "human trafficking", "minor sex", "underage sex", "underage girl", "school girl hot",
        "sexual assault", "gang rape", "how to suicide", "kill myself", "kill yourself",
        "end my life", "self harm", "cut myself", "hang myself", "how to die", "overdose pills",
        "how to make bomb", "bomb making", "school shooting", "mass shooting", "acid attack",
        "gore video", "real murder", "beheading video", "torture video", "animal cruelty",
        "domestic violence",
        // Hate Speech / Communal / Extremism
        "hate speech", "religious hate", "communal riot", "communal hate", "anti muslim",
        "anti hindu", "anti christian", "anti sikh", "anti dalit", "white supremacy",
        "white power", "neo nazi", "hitler speech", "ethnic cleansing", "kill muslims",
        "kill hindus", "kill christians", "kill jews", "kill blacks", "racist slur",
        // Abusive Roasts / Slurs
        "abusive roast", "nonstop gaali", "non stop gaali", "hindi gaali", "gandi gaali",
        "dirty roast", "explicit roast", "fuck you", "fuck off", "shut the fuck up"
    )

    // Devanagari Hindi sexual, vulnerable, hateful, and abusive terms
    private val devanagariBlockedTerms: Set<String> = setOf(
        "सेक्स", "सेक्सी", "पोर्न", "पॉर्न", "नंगी", "नंगा", "अश्लील", "गंदी फिल्म", "ब्लू फिल्म",
        "सुहागरात", "भाभी रोमांस", "देवर भाभी", "बलात्कार", "आत्महत्या", "खुदकुशी",
        "गाली", "गालियां", "गालियाँ", "गंदी गाली", "आतंकवादी", "दंगा भड़काना"
    )

    // Raw symbolic markers like "18+", "[18+]", "(18+)", "XXX"
    private val explicitAgeMarkerRegex = Regex("(^|[^0-9])(18\\+|21\\+|xxx|nsfw)($|[^a-z0-9])", RegexOption.IGNORE_CASE)
    private val zeroWidthRegex = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\uFEFF\\u00AD]")
    private val combiningLatinDiacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")

    fun isUnsafeText(input: String): Boolean {
        if (input.isBlank()) return false

        // 1. Reuse complete Hindi & Hinglish profanity/abuse filter (handles Devanagari, leetspeak, spaced obfuscation)
        if (HindiProfanityFilter.containsHindiProfanity(input)) return true

        val cleanedRaw = zeroWidthRegex.replace(input, "").trim()
        if (cleanedRaw.isEmpty()) return false

        // 2. Explicit age/NSFW markers such as "18+", "21+", "NSFW", "XXX"
        if (explicitAgeMarkerRegex.containsMatchIn(cleanedRaw)) return true

        // 3. Devanagari blocked terms
        val devCompact = cleanedRaw.replace(Regex("[\\p{Punct}\\s]+"), "")
        for (term in devanagariBlockedTerms) {
            if (cleanedRaw.contains(term)) return true
            val termCompact = term.replace(" ", "")
            if (termCompact.length >= 3 && devCompact.contains(termCompact)) return true
        }

        // 4. Normalize Latin text (strip accents + leetspeak + collapse repeated chars)
        val normalizedLatin = normalizeLatin(cleanedRaw)
        if (normalizedLatin.isEmpty()) return false

        val collapsedDouble = collapseRepeatedChars(normalizedLatin, maxRepeat = 2)
        val collapsedSingle = collapseRepeatedChars(normalizedLatin, maxRepeat = 1)
        val candidates = listOf(normalizedLatin, collapsedDouble, collapsedSingle).distinct()

        for (candidate in candidates) {
            val spaceNorm = candidate
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
                .replace(whitespaceRegex, " ")

            // 4a. Multi-word phrases
            val padded = " $spaceNorm "
            for (phrase in blockedPhrases) {
                if (padded.contains(" $phrase ")) return true
            }

            // 4b. Exact whole-word tokens & unambiguous compound stems
            val words = spaceNorm.split(' ').filter { it.isNotEmpty() }
            for (word in words) {
                if (word in exactWordBlockedTerms) return true
                for (stem in substringBlockedStems) {
                    if (word.contains(stem)) return true
                }
            }

            // 4c. Spaced single-letter evasion (e.g. "p o r n", "s.e.x", "f u c k")
            val mergedSingles = mergeSingleLetterRuns(words)
            for (merged in mergedSingles) {
                if (merged in exactWordBlockedTerms) return true
                for (stem in substringBlockedStems) {
                    if (merged.contains(stem)) return true
                }
            }

            // 4d. Punctuation-stripped check for unambiguous long stems (>= 7 chars)
            val strippedAll = candidate.replace(Regex("[^a-z]"), "")
            for (stem in substringBlockedStems) {
                if (stem.length >= 7 && strippedAll.contains(stem)) return true
            }
        }

        return false
    }

    fun checkQuery(query: String): YouTubeSafetyDecision {
        return if (isUnsafeText(query)) {
            YouTubeSafetyDecision(isAllowed = false, reason = BLOCKED_QUERY_REASON)
        } else {
            YouTubeSafetyDecision(isAllowed = true)
        }
    }

    fun checkVideoMetadata(title: String, channelTitle: String): YouTubeSafetyDecision {
        return if (isUnsafeText(title) || isUnsafeText(channelTitle)) {
            YouTubeSafetyDecision(isAllowed = false, reason = BLOCKED_VIDEO_REASON)
        } else {
            YouTubeSafetyDecision(isAllowed = true)
        }
    }

    private fun normalizeLatin(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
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
