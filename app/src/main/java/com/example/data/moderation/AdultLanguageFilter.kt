package com.example.data.moderation

import java.text.Normalizer

/**
 * Finds English abuse and English or Hindi adult words in chat and room names.
 *
 * Works next to [HindiProfanityFilter], which covers Hindi and Hinglish abuse. It is looser than
 * [YouTubeContentSafetyFilter] on purpose: words such as "breast cancer" or "bhabhi" are fine in a chat.
 */
object AdultLanguageFilter {

    // Whole words only, because many of them sit inside ordinary words ("class", "cocktail", "Sussex").
    private val wholeWords: Set<String> = setOf(
        // Abuse
        "ass", "asses", "arse", "asshat", "fck", "fcking", "fuk", "fuking", "fuq", "fux", "phuck", "mf", "mofo",
        "wtf", "stfu", "gtfo", "shit", "shits", "shitty", "shite", "bullshit", "piss", "pissed", "bastard", "bastards",
        "cunt", "cunts", "twat", "prick", "wank", "wanker", "wankers", "douche", "douchebag", "jackass",
        "dumbass", "dick", "dicks", "dickhead", "cock", "cocks", "slut", "sluts", "slutty", "hooker",
        "pimp", "kys",
        // Slurs
        "nigga", "niggas", "negro", "fag", "fags", "faggot", "faggots", "dyke", "tranny", "shemale", "chink",
        "retard", "retards", "retarded",
        // Adult
        "sex", "sexy", "sexual", "sexting", "sext", "nude", "nudes", "nudity", "naked", "horny", "boob", "boobs",
        "boobies", "booby", "tit", "tits", "titties", "nipple", "nipples", "penis", "vagina", "clit", "cum",
        "cumming", "cumshot", "jizz", "anal", "orgasm", "erection", "dildo", "vibrator", "milf", "bdsm", "fetish",
        "erotic", "hentai", "nsfw", "xxx", "incest", "threesome", "stripper", "striptease", "prostitute", "panties",
        "panty", "rape", "raped", "rapist", "raping", "molest", "molester", "pedo", "pedophile",
        // Hindi adult words in Latin letters
        "nangi", "nangiya", "suhagraat", "suhagrat", "tharki", "tharkee", "phuddi", "fuddi", "chumban", "sambhog",
        "balatkar", "balatkari", "ashleel", "ashlil"
    )

    // Clear enough to be found inside longer words ("motherfuckers", "pornstar").
    private val stems: Set<String> = setOf(
        "fuck", "bitch", "asshole", "arsehole", "nigger", "porn", "pussy", "pussies", "whore", "shithead", "cocksuck",
        "blowjob", "handjob", "rimjob", "gangbang", "deepthroat", "creampie", "masturbat", "ejaculat", "xvideos",
        "xnxx", "xhamster", "onlyfans", "chaturbate", "camgirl", "sexchat", "sexvideo", "sexcam", "sexclip"
    )

    private val phrases: List<String> = listOf(
        "blow job", "hand job", "suck my", "suck it", "jerk off", "jack off", "call girl", "call girls",
        "blue film", "escort service", "phone chudai", "kill yourself", "go kill urself", "bf video", "nangi photo"
    )

    private val devanagariWholeWords: Set<String> = setOf(
        "फक", "फ़क", "बिच", "शिट", "रेप", "डिक", "बूब्स", "बूब", "न्यूड", "नंगी", "एस्होल", "ठरकी"
    ).mapTo(mutableSetOf(), ::nfc)

    private val devanagariStems: Set<String> = setOf(
        "सेक्स", "पोर्न", "पॉर्न", "फकिंग", "मदरफकर", "एसहोल", "बास्टर्ड", "बलात्कार", "ब्लू फिल्म", "अश्लील", "सुहागरात", "संभोग"
    ).mapTo(mutableSetOf(), ::nfc)

    // Words people cut in two to get past a filter, such as "fu ck".
    private val splitWords = setOf("fuck", "fucker", "fucking", "bitch", "pussy", "porn", "nigga", "asshole")

    private val zeroWidth = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\uFEFF\\u00AD]")
    private val plainNumber = Regex("(?<![\\p{L}\\p{N}@$!])[0-9][0-9.,:]*(?![\\p{L}\\p{N}@$!])")
    private val devanagariSeparator = Regex("[^\\u0900-\\u0963\\u0970-\\u097F]+")
    private val maskedWord = Regex("(?<![a-z*])[a-z][a-z]*\\*[a-z*]*[a-z](?![a-z*])")
    private val notLetters = Regex("[^a-z]+")

    fun containsBlockedWord(input: String): Boolean {
        val text = zeroWidth.replace(input, "")
        if (text.isBlank()) return false
        return hasDevanagariMatch(nfc(text)) || hasMaskedWord(text.lowercase()) || hasLatinMatch(text)
    }

    private fun hasDevanagariMatch(text: String): Boolean =
        devanagariStems.any { it in text } || text.split(devanagariSeparator).any { it in devanagariWholeWords }

    /** "f*ck", "s*x", "b**ch": each star stands for one hidden letter. */
    private fun hasMaskedWord(text: String): Boolean = maskedWord.findAll(text).any { match ->
        val hidden = Regex(match.value.replace("*", "[a-z]"))
        wholeWords.any(hidden::matches) || stems.any(hidden::matches)
    }

    private fun hasLatinMatch(text: String): Boolean {
        // Numbers are dropped first, otherwise "455" would read as a word in number spelling.
        val normalized = HindiProfanityFilter.normalizeLatin(plainNumber.replace(text, " "))
        // "@name" is a mention, but "@ss" is a disguised word. Check both readings.
        val withoutMentionSign = HindiProfanityFilter.normalizeLatin(
            plainNumber.replace(text, " ").replace(Regex("(^|\\s)@"), " ")
        )
        return setOf(normalized, withoutMentionSign)
            .flatMap { listOf(it, collapse(it, 2), collapse(it, 1)) }
            .distinct()
            .any(::hasBlockedWord)
    }

    private fun hasBlockedWord(text: String): Boolean {
        val words = text.split(notLetters).filter { it.isNotEmpty() }
        if (words.isEmpty()) return false
        val spelledOut = HindiProfanityFilter.mergeSingleLetterRuns(words)
        if ((words + spelledOut).any { word -> word in wholeWords || stems.any { it in word } }) return true
        if (words.zipWithNext().any { (first, second) -> first + second in splitWords }) return true
        val sentence = words.joinToString(" ")
        return phrases.any { HindiProfanityFilter.containsWholePhrase(sentence, it) }
    }

    private fun collapse(text: String, maxRepeat: Int) =
        HindiProfanityFilter.collapseRepeatedChars(text, maxRepeat)

    private fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
}
