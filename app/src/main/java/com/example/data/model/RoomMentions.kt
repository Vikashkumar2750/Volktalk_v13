package com.example.data.model

/** "@name" tags in room chat. Spaces in a name become "_" so the tag stays one word. */
object RoomMentions {
    /** Letters of every script, so Hindi names can be tagged too. */
    const val HANDLE_CHARS = "\\p{L}\\p{M}\\p{N}_.-"

    val regex = Regex("(?<![$HANDLE_CHARS])@[$HANDLE_CHARS]+")

    fun handleFor(name: String): String = name.trim().replace(Regex("\\s+"), "_")

    /** True when [content] tags [name]. "@Ramesh" does not count as a tag for "Ram". */
    fun mentions(content: String, name: String): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return false
        return setOf(cleanName, handleFor(cleanName)).any { handle ->
            Regex(
                "(?<![$HANDLE_CHARS])@" + Regex.escape(handle) + "(?![\\p{L}\\p{M}\\p{N}_])",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(content)
        }
    }
}
