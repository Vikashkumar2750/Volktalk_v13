package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import java.util.Locale

data class DetectedChatUrl(
    val start: Int,
    val end: Int,
    val displayText: String,
    val launchUrl: String
)

/**
 * Safely extracts and launches http/https web links from user-authored chat messages.
 * Blocks non-web schemes (javascript:, file:, content:, intent:, data:, etc.) and authority
 * credential spoofing, and restricts external launches to CATEGORY_BROWSABLE handlers.
 */
object SafeChatLinkHelper {
    private const val MAX_URL_LENGTH = 2048

    // Matches explicit http(s):// URLs, www. domains, or bare domain.tld(/path) links while
    // avoiding email addresses (preceded by '@') and arbitrary non-web schemes (preceded by ':').
    private val URL_CANDIDATE_REGEX = Regex(
        pattern = """(?i)(?:(?<![a-z0-9+.-:])https?://[^\s<>"{}|\\^`\[\]]+|(?<![@\w:/.-])(?:www\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+|[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\.(?:com|org|net|in|co\.in|edu|gov|io|ai|app|dev|me|tv|gg|ly|be|info|biz|xyz|live|online|site|store|tech|cloud|news|blog|shop|pro|club|link|page|video|music|chat|social|uk|us|ca|de|fr|jp|au|br|ru|nl|se|ch|es|it|sg|ae|pk|bd|np|lk))(?::\d{2,5})?(?:/[^\s<>"{}|\\^`\[\]]*)?(?:\?[^\s<>"{}|\\^`\[\]]*)?(?:#[^\s<>"{}|\\^`\[\]]*)?)"""
    )

    private val VALID_HOST_REGEX = Regex(
        pattern = """^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\.[a-z]{2,24}$"""
    )

    fun extractSafeWebUrls(text: String): List<DetectedChatUrl> {
        if (text.isBlank()) return emptyList()
        val results = mutableListOf<DetectedChatUrl>()
        for (match in URL_CANDIDATE_REGEX.findAll(text)) {
            val rawStart = match.range.first
            var rawEnd = match.range.last + 1
            var candidate = text.substring(rawStart, rawEnd)

            // Skip if candidate is actually part of an email address (e.g. foo@gmail.com)
            if (rawStart > 0 && text[rawStart - 1] == '@') continue

            // Trim trailing sentence punctuation while keeping balanced parentheses (e.g. Wikipedia URLs)
            while (candidate.isNotEmpty()) {
                val last = candidate.last()
                val shouldTrim = when (last) {
                    '.', ',', ';', ':', '!', '?', '\'', '"', '>', '…' -> true
                    ')' -> candidate.count { it == ')' } > candidate.count { it == '(' }
                    ']' -> candidate.count { it == ']' } > candidate.count { it == '[' }
                    '}' -> candidate.count { it == '}' } > candidate.count { it == '{' }
                    else -> false
                }
                if (shouldTrim) {
                    candidate = candidate.dropLast(1)
                    rawEnd -= 1
                } else {
                    break
                }
            }

            if (candidate.isBlank()) continue
            val normalized = normalizeSafeHttpUrl(candidate) ?: continue
            results.add(
                DetectedChatUrl(
                    start = rawStart,
                    end = rawEnd,
                    displayText = candidate,
                    launchUrl = normalized
                )
            )
        }
        return results
    }

    fun normalizeSafeHttpUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_URL_LENGTH) return null
        if (trimmed.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) return null

        val hasExplicitScheme = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:""").containsMatchIn(trimmed)
        val withScheme = if (hasExplicitScheme) {
            val lower = trimmed.lowercase(Locale.US)
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
                return null
            }
            // Canonicalize scheme to lowercase while preserving case-sensitive path/query tokens
            val schemeEnd = trimmed.indexOf("://")
            trimmed.substring(0, schemeEnd).lowercase(Locale.US) + trimmed.substring(schemeEnd)
        } else {
            "https://$trimmed"
        }

        val afterScheme = withScheme.substringAfter("://")
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.isBlank() || authority.contains('@')) return null

        val hostPortSplit = authority.split(':')
        if (hostPortSplit.size > 2) return null
        val host = hostPortSplit[0].lowercase(Locale.US)
        if (!VALID_HOST_REGEX.matches(host)) return null
        if (hostPortSplit.size == 2) {
            val port = hostPortSplit[1].toIntOrNull() ?: return null
            if (port !in 1..65535) return null
        }

        return withScheme
    }

    fun openSafeWebUrl(context: Context, rawUrl: String): Boolean {
        val safeUrl = normalizeSafeHttpUrl(rawUrl) ?: return false
        val uri = runCatching { Uri.parse(safeUrl) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "http" && scheme != "https") return false
        if (uri.host.isNullOrBlank()) return false

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            Toast.makeText(context, "Unable to open link on this device.", Toast.LENGTH_SHORT).show()
            false
        }
    }
}

@Composable
fun LinkifiedMessageText(
    text: String,
    style: TextStyle,
    color: Color,
    linkColor: Color,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val annotated = remember(text, linkColor, context) {
        val matches = SafeChatLinkHelper.extractSafeWebUrls(text)
        if (matches.isEmpty()) {
            null
        } else {
            val linkStyles = TextLinkStyles(
                style = SpanStyle(
                    color = linkColor,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.SemiBold
                )
            )
            buildAnnotatedString {
                var cursor = 0
                for (match in matches) {
                    if (match.start > cursor) {
                        append(text.substring(cursor, match.start))
                    }
                    val targetUrl = match.launchUrl
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "chat_web_url",
                            styles = linkStyles
                        ) {
                            SafeChatLinkHelper.openSafeWebUrl(context, targetUrl)
                        }
                    ) {
                        append(match.displayText)
                    }
                    cursor = match.end
                }
                if (cursor < text.length) {
                    append(text.substring(cursor))
                }
            }
        }
    }

    if (annotated != null) {
        Text(
            text = annotated,
            style = style.copy(color = color),
            maxLines = maxLines,
            overflow = overflow,
            modifier = modifier
        )
    } else {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            modifier = modifier
        )
    }
}
