package com.example.ui.components

import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaInk
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.util.Locale

data class InboxGifItem(
    val id: String,
    val title: String,
    val category: String,
    val url: String,
    val tags: List<String>
)

object InboxGifCatalog {
    val categories = listOf("Trending", "Laugh", "Love", "Party", "Vibes")

    val items: List<InboxGifItem> = listOf(
        InboxGifItem(
            id = "hi_wave",
            title = "Hello Wave",
            category = "Trending",
            url = "https://media.giphy.com/media/ASd0Ukj0y3qMM/giphy.gif",
            tags = listOf("hi", "hello", "hey", "wave", "welcome", "namaste")
        ),
        InboxGifItem(
            id = "thumbs_up",
            title = "Awesome",
            category = "Trending",
            url = "https://media.giphy.com/media/111ebonMs90YLu/giphy.gif",
            tags = listOf("ok", "thumbs", "nice", "good", "yes", "approved", "cool")
        ),
        InboxGifItem(
            id = "mind_blown",
            title = "Whoa!",
            category = "Trending",
            url = "https://media.giphy.com/media/l0IypeKl9NJhPFMrK/giphy.gif",
            tags = listOf("wow", "shocked", "surprised", "omg", "whoa")
        ),
        InboxGifItem(
            id = "fire_vibe",
            title = "On Fire",
            category = "Trending",
            url = "https://media.giphy.com/media/3o72FfM5HJydzafgUE/giphy.gif",
            tags = listOf("fire", "lit", "hot", "amazing", "op", "super")
        ),
        InboxGifItem(
            id = "laugh_hard",
            title = "LOL",
            category = "Laugh",
            url = "https://media.giphy.com/media/10JhviFuU2gWD6/giphy.gif",
            tags = listOf("lol", "haha", "laugh", "funny", "comedy", "hasi")
        ),
        InboxGifItem(
            id = "giggle_cat",
            title = "Giggle",
            category = "Laugh",
            url = "https://media.giphy.com/media/ZqlvCTNHpqrio/giphy.gif",
            tags = listOf("laugh", "hehe", "cute", "funny", "minion", "smile")
        ),
        InboxGifItem(
            id = "rofl_laugh",
            title = "Can't Stop",
            category = "Laugh",
            url = "https://media.giphy.com/media/lszAB3TzFtRaU/giphy.gif",
            tags = listOf("rofl", "lmao", "laugh", "hilarious", "joke")
        ),
        InboxGifItem(
            id = "love_hearts",
            title = "Sending Love",
            category = "Love",
            url = "https://media.giphy.com/media/26BRv0ThflsHCqDrG/giphy.gif",
            tags = listOf("love", "heart", "pyar", "cute", "miss", "crush")
        ),
        InboxGifItem(
            id = "warm_hug",
            title = "Big Hug",
            category = "Love",
            url = "https://media.giphy.com/media/3M4NpbLCTxBqU/giphy.gif",
            tags = listOf("hug", "care", "friend", "sweet", "aww", "love")
        ),
        InboxGifItem(
            id = "thank_you",
            title = "Thank You",
            category = "Love",
            url = "https://media.giphy.com/media/osjgQPWRx3cac/giphy.gif",
            tags = listOf("thanks", "thank you", "shukriya", "grateful", "appreciate")
        ),
        InboxGifItem(
            id = "party_dance",
            title = "Party Time",
            category = "Party",
            url = "https://media.giphy.com/media/l0MYt5jPR6QX5pnqM/giphy.gif",
            tags = listOf("party", "dance", "celebrate", "music", "fun", "yay")
        ),
        InboxGifItem(
            id = "applause_clap",
            title = "Clap Clap",
            category = "Party",
            url = "https://media.giphy.com/media/nbvFVPiEiJH6JOGIok/giphy.gif",
            tags = listOf("clap", "bravo", "congrats", "well done", "applause")
        ),
        InboxGifItem(
            id = "confetti_yay",
            title = "Celebrate",
            category = "Party",
            url = "https://media.giphy.com/media/g9582DNuQppxC/giphy.gif",
            tags = listOf("cheers", "congrats", "celebrate", "win", "party")
        ),
        InboxGifItem(
            id = "chill_vibe",
            title = "Chill Vibes",
            category = "Vibes",
            url = "https://media.giphy.com/media/l0HlBO7eyXzSZkJri/giphy.gif",
            tags = listOf("chill", "waiting", "mood", "vibe", "relax", "cool")
        ),
        InboxGifItem(
            id = "sorry_cute",
            title = "Sorry!",
            category = "Vibes",
            url = "https://media.giphy.com/media/3ohA2ZD9EkeK2AyfdK/giphy.gif",
            tags = listOf("sorry", "oops", "apology", "my bad", "please")
        ),
        InboxGifItem(
            id = "bye_wave",
            title = "See Ya!",
            category = "Vibes",
            url = "https://media.giphy.com/media/42D3CxaINsAFemFuId/giphy.gif",
            tags = listOf("bye", "goodbye", "cya", "tata", "later", "gn")
        )
    )

    fun isValidGifUrl(raw: String): Boolean {
        return KeyboardMediaResolver.isSafePublicHttpsUrl(raw)
    }

    fun search(query: String, selectedCategory: String): List<InboxGifItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) {
            return if (selectedCategory == "Trending") {
                items
            } else {
                items.filter { it.category.equals(selectedCategory, ignoreCase = true) }
            }
        }
        return items.filter { item ->
            item.title.lowercase(Locale.ROOT).contains(q) ||
                item.category.lowercase(Locale.ROOT).contains(q) ||
                item.tags.any { it.contains(q) }
        }
    }
}

object KeyboardMediaResolver {
    private val directMediaHosts = setOf(
        "media.tenor.com",
        "media1.tenor.com",
        "media2.tenor.com",
        "c.tenor.com",
        "media.giphy.com",
        "media0.giphy.com",
        "media1.giphy.com",
        "media2.giphy.com",
        "media3.giphy.com",
        "media4.giphy.com",
        "i.giphy.com",
        "lh3.googleusercontent.com",
        "i.imgur.com",
        "i.pinimg.com",
        "i.redd.it"
    )

    private val resolvableGifPageHosts = setOf(
        "tenor.com",
        "www.tenor.com",
        "giphy.com",
        "www.giphy.com",
        "share.google",
        "www.share.google",
        "images.app.goo.gl",
        "goo.gl",
        "g.co",
        "google.com",
        "www.google.com",
        "m.google.com",
        "imgur.com",
        "www.imgur.com",
        "giphy.gif"
    )

    private val rawIpOrLocalHostRegex = Regex(
        """^(localhost|127\.\d+\.\d+\.\d+|10\.\d+\.\d+\.\d+|192\.168\.\d+\.\d+|172\.(1[6-9]|2\d|3[01])\.\d+\.\d+|169\.254\.\d+\.\d+|0\.0\.0\.0|\[.*\]|\d+\.\d+\.\d+\.\d+)$""",
        RegexOption.IGNORE_CASE
    )

    private val metaTagRegex = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val metaAttrPropertyRegex = Regex("""(?:property|name)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val metaAttrContentRegex = Regex("""content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val metaRefreshRegex = Regex(
        """<meta[^>]*http-equiv\s*=\s*["']?refresh["']?[^>]*content\s*=\s*["'][^"']*url\s*=\s*([^"'\s>]+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val googleImgUrlParamRegex = Regex("""[?&]imgurl=([^&"'<>\s]+)""", RegexOption.IGNORE_CASE)
    private val jsonContentUrlRegex = Regex(
        """"(?:contentUrl|url|gif_url|image)"\s*:\s*"(https?:\\?/\\?/[^"]+)"""",
        RegexOption.IGNORE_CASE
    )
    private val directGifInHtmlRegex = Regex(
        """https://[a-zA-Z0-9.-]+/[^"'<>\s\\]+?\.(?:gif|webp)(?:\?[^"'<>\s\\]*)?""",
        RegexOption.IGNORE_CASE
    )

    fun extractHost(url: String): String {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return ""
        val afterScheme = trimmed.substring(8)
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.contains('@')) return ""
        return authority.substringBefore(':').lowercase(Locale.ROOT)
    }

    /**
     * Strict public HTTPS URL validator (SSRF-safe: rejects HTTP, localhost, raw IP literals,
     * credentials in authority, non-443 ports, and whitespace).
     */
    fun isSafePublicHttpsUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length !in 12..1200) return false
        if (trimmed.any { it.isWhitespace() }) return false
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val afterScheme = trimmed.substring(8)
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.isBlank() || authority.contains('@')) return false
        if (authority.contains(':')) {
            val portPart = authority.substringAfter(':')
            if (portPart != "443") return false
        }
        val host = authority.substringBefore(':').lowercase(Locale.ROOT)
        if (!host.contains('.') || host.startsWith('.') || host.endsWith('.')) return false
        if (rawIpOrLocalHostRegex.matches(host)) return false
        if (host.endsWith(".local") || host.endsWith(".internal") || host.endsWith(".localhost")) return false
        return true
    }

    fun isDirectMediaUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length !in 12..600) return false
        if (!isSafePublicHttpsUrl(trimmed)) return false
        val lower = trimmed.lowercase(Locale.ROOT)
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        if (pathOnly.endsWith(".gif") ||
            pathOnly.endsWith(".webp") ||
            pathOnly.endsWith(".png") ||
            pathOnly.endsWith(".jpg") ||
            pathOnly.endsWith(".jpeg")
        ) {
            return true
        }
        val host = extractHost(trimmed)
        return host in directMediaHosts && !pathOnly.contains("/view/")
    }

    fun isResolvableGifPageUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (!isSafePublicHttpsUrl(trimmed)) return false
        if (isDirectMediaUrl(trimmed)) return false
        val host = extractHost(trimmed)
        return host in resolvableGifPageHosts ||
            host.endsWith(".tenor.com") ||
            host.endsWith(".giphy.com") ||
            host.endsWith(".google.com") ||
            host.endsWith(".google.co.in")
    }

    /**
     * Returns true when a standalone message in chat should be automatically resolved to a GIF
     * bubble if it points to a direct GIF/WebP, Google Share link, Google Images imgres link,
     * or Tenor/Giphy page.
     */
    fun isAutoExpandableGifOrShareUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (!isSafePublicHttpsUrl(trimmed)) return false
        val lower = trimmed.lowercase(Locale.ROOT)
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        if (pathOnly.endsWith(".gif") || pathOnly.endsWith(".webp")) return true
        val host = extractHost(trimmed)
        return host == "share.google" ||
            host == "www.share.google" ||
            host == "images.app.goo.gl" ||
            host == "goo.gl" ||
            host == "g.co" ||
            host == "tenor.com" ||
            host.endsWith(".tenor.com") ||
            host == "giphy.com" ||
            host.endsWith(".giphy.com") ||
            ((host == "google.com" || host.endsWith(".google.com") || host.endsWith(".google.co.in")) &&
                (lower.contains("/imgres") || lower.contains("imgurl=")))
    }

    /**
     * Extracts and URL-decodes the direct `imgurl` target from Google Images redirect URLs
     * (e.g. `https://www.google.com/imgres?imgurl=https%3A%2F%2Fmedia1.tenor.com%2F...gif&...`).
     */
    fun extractGoogleImgUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val match = googleImgUrlParamRegex.find(trimmed) ?: return null
        val encoded = match.groupValues.getOrNull(1)?.trim().orEmpty()
        if (encoded.isBlank()) return null
        val decoded = try {
            URLDecoder.decode(encoded, "UTF-8").trim()
        } catch (_: Throwable) {
            encoded
        }.replace("&amp;", "&")
        return decoded.takeIf { isSafePublicHttpsUrl(it) }
    }

    fun extractMetaRefreshUrl(html: String): String? {
        val match = metaRefreshRegex.find(html) ?: return null
        val candidate = match.groupValues.getOrNull(1)?.trim()?.replace("&amp;", "&").orEmpty()
        return candidate.takeIf { isSafePublicHttpsUrl(it) }
    }

    private fun isLikelySiteLogoOrIcon(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("googlelogo") ||
            lower.contains("favicon") ||
            lower.contains("gstatic.com/images/branding") ||
            lower.contains("/logos/") ||
            lower.contains("apple-touch-icon")
    }

    fun extractDirectGifUrlFromHtml(html: String): String? {
        val normalizedHtml = html
            .replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("\\u003D", "=")
            .replace("&amp;", "&")

        // 1. Embedded Google Images imgurl= parameter (common in share.google / imgres / search pages)
        extractGoogleImgUrl(normalizedHtml)?.let { imgUrl ->
            if (!isLikelySiteLogoOrIcon(imgUrl)) return imgUrl
        }

        // 2. OpenGraph / Twitter image meta tags (either attribute order)
        val metaCandidates = mutableListOf<String>()
        for (match in metaTagRegex.findAll(normalizedHtml)) {
            val tag = match.value
            val prop = metaAttrPropertyRegex.find(tag)?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT) ?: continue
            if (prop in setOf("og:image", "og:image:secure_url", "og:image:url", "twitter:image", "twitter:image:src")) {
                val rawContent = metaAttrContentRegex.find(tag)?.groupValues?.getOrNull(1)
                    ?.trim()
                    .orEmpty()
                if (isSafePublicHttpsUrl(rawContent) && !isLikelySiteLogoOrIcon(rawContent)) {
                    metaCandidates.add(rawContent)
                }
            }
        }
        metaCandidates.firstOrNull { url ->
            val pathOnly = url.lowercase(Locale.ROOT).substringBefore('?').substringBefore('#')
            pathOnly.endsWith(".gif") || pathOnly.endsWith(".webp")
        }?.let { return it }

        // 3. JSON-LD / inline JSON media URLs (e.g. Tenor / Giphy / Pinterest / Google Image JSON)
        val jsonCandidates = mutableListOf<String>()
        for (match in jsonContentUrlRegex.findAll(normalizedHtml)) {
            val cleaned = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (isSafePublicHttpsUrl(cleaned) && !isLikelySiteLogoOrIcon(cleaned)) {
                jsonCandidates.add(cleaned)
            }
        }
        jsonCandidates.firstOrNull { url ->
            val pathOnly = url.lowercase(Locale.ROOT).substringBefore('?').substringBefore('#')
            pathOnly.endsWith(".gif")
        }?.let { return it }

        // 4. Direct .gif / .webp URLs anywhere in HTML (preferring known GIF CDNs)
        val directCandidates = directGifInHtmlRegex.findAll(normalizedHtml)
            .map { it.value.trim() }
            .filter { isSafePublicHttpsUrl(it) && !isLikelySiteLogoOrIcon(it) }
            .toList()
        if (directCandidates.isNotEmpty()) {
            return directCandidates.firstOrNull { url ->
                val lower = url.lowercase(Locale.ROOT)
                val pathOnly = lower.substringBefore('?').substringBefore('#')
                pathOnly.endsWith(".gif") && (
                    lower.contains("media1.tenor.com") ||
                        lower.contains("media.tenor.com") ||
                        lower.contains("c.tenor.com") ||
                        lower.contains("media.giphy.com") ||
                        lower.contains("i.giphy.com") ||
                        lower.contains("i.imgur.com") ||
                        lower.contains("i.pinimg.com")
                    )
            } ?: directCandidates.firstOrNull { url ->
                url.lowercase(Locale.ROOT).substringBefore('?').substringBefore('#').endsWith(".gif")
            } ?: directCandidates.first()
        }

        // 5. Fallback to non-GIF og:image (e.g. direct CDN image URLs without .gif extension)
        return metaCandidates.firstOrNull()
    }

    fun isGifBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 6) return false
        return bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == '8'.code.toByte() &&
            (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
            bytes[5] == 'a'.code.toByte()
    }

    fun isAnimatedWebpBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 30) return false
        val isWebp = bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        if (!isWebp) return false
        val scanLimit = minOf(bytes.size - 4, 512)
        for (i in 12..scanLimit) {
            if (bytes[i] == 'A'.code.toByte() &&
                bytes[i + 1] == 'N'.code.toByte() &&
                bytes[i + 2] == 'I'.code.toByte() &&
                bytes[i + 3] == 'M'.code.toByte()
            ) {
                return true
            }
        }
        return false
    }

    fun isPngOrStaticWebpBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isPng = bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        if (isPng) return true
        val isWebp = bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        return isWebp && !isAnimatedWebpBytes(bytes)
    }

    fun sanitizeKeyboardCaption(label: String?): String {
        val clean = label?.trim().orEmpty()
        if (clean.isBlank()) return ""
        val lower = clean.lowercase(Locale.ROOT)
        if (lower in setOf("gif", "image", "photo", "sticker", "media", "copied", "pasted", "content")) {
            return ""
        }
        if (lower.startsWith("content://") || lower.startsWith("http://") || lower.startsWith("https://")) {
            return ""
        }
        if (lower.endsWith(".gif") || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")) {
            return ""
        }
        return clean.take(120)
    }
}

@Composable
fun rememberAnimatedGifImageLoader(context: Context = LocalContext.current): ImageLoader {
    val appContext = context.applicationContext
    return remember(appContext) {
        ImageLoader.Builder(appContext)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .crossfade(true)
            .build()
    }
}

@Composable
fun AnimatedGifMedia(
    gifUrl: String,
    gifDataBase64: String,
    contentDescription: String,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier,
    onAspectRatioResolved: ((Float) -> Unit)? = null
) {
    val context = LocalContext.current
    val imageLoader = rememberAnimatedGifImageLoader(context)
    val model: Any? = remember(gifUrl, gifDataBase64) {
        when {
            gifUrl.isNotBlank() -> gifUrl
            gifDataBase64.isNotBlank() -> {
                try {
                    ByteBuffer.wrap(Base64.decode(gifDataBase64, Base64.DEFAULT))
                } catch (_: Throwable) {
                    null
                }
            }
            else -> null
        }
    }
    if (model != null) {
        val request = remember(context, model) {
            ImageRequest.Builder(context)
                .data(model)
                .apply {
                    if (model is String && model.startsWith("https://", ignoreCase = true)) {
                        addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                    }
                }
                .crossfade(true)
                .build()
        }
        AsyncImage(
            model = request,
            imageLoader = imageLoader,
            contentDescription = contentDescription,
            contentScale = contentScale,
            onSuccess = { state ->
                if (onAspectRatioResolved != null) {
                    val sz = state.painter.intrinsicSize
                    if (sz.width > 0f && sz.height > 0f && sz.width.isFinite() && sz.height.isFinite()) {
                        onAspectRatioResolved((sz.width / sz.height).coerceIn(0.45f, 2.5f))
                    }
                }
            },
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(VdaaSurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "GIF unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = VdaaTextMuted
            )
        }
    }
}

@Composable
fun InboxGifPicker(
    onSelectGifUrl: (url: String, title: String) -> Unit,
    onPickDeviceGif: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Trending") }
    val filteredGifs = remember(query, selectedCategory) {
        InboxGifCatalog.search(query, selectedCategory)
    }
    val pastedUrlValid = remember(query) { InboxGifCatalog.isValidGifUrl(query) }

    Surface(
        color = VdaaSurface,
        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("inbox_gif_picker")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GifBox,
                        contentDescription = null,
                        tint = VdaaTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Send a GIF",
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onPickDeviceGif,
                        color = VdaaTeal.copy(alpha = 0.16f),
                        shape = VdaaCorners.pill,
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("inbox_pick_device_gif_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = "Pick GIF from gallery",
                                tint = VdaaTeal,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "From Phone",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("inbox_gif_picker_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close GIF picker",
                            tint = VdaaTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(600) },
                placeholder = {
                    Text(
                        text = "Search GIFs or paste GIF / Google link",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (pastedUrlValid) {
                        IconButton(
                            onClick = {
                                onSelectGifUrl(query.trim(), "GIF")
                                query = ""
                            },
                            modifier = Modifier.testTag("inbox_send_gif_url_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send GIF link",
                                tint = VdaaAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = VdaaTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (pastedUrlValid) {
                            onSelectGifUrl(query.trim(), "GIF")
                            query = ""
                        }
                    }
                ),
                shape = VdaaCorners.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VdaaMidnightDeep,
                    unfocusedContainerColor = VdaaMidnightDeep
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inbox_gif_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(InboxGifCatalog.categories) { cat ->
                    val selected = cat == selectedCategory && query.isBlank()
                    Surface(
                        onClick = {
                            selectedCategory = cat
                            query = ""
                        },
                        color = if (selected) VdaaAccent.copy(alpha = 0.22f) else VdaaSurfaceElevated,
                        shape = VdaaCorners.pill,
                        border = BorderStroke(
                            1.dp,
                            if (selected) VdaaAccent else VdaaOutline.copy(alpha = 0.4f)
                        )
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) VdaaAccent else VdaaTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredGifs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (pastedUrlValid) {
                            "Tap the Send icon above to send this GIF link!"
                        } else {
                            "No matching GIFs. Try \"hi\", \"lol\", \"love\", \"party\", or pick one from Phone."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    items(filteredGifs, key = { it.id }) { gif ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(VdaaCorners.medium)
                                .background(VdaaMidnightDeep)
                                .clickable { onSelectGifUrl(gif.url, gif.title) }
                                .testTag("inbox_gif_item_${gif.id}")
                        ) {
                            AnimatedGifMedia(
                                gifUrl = gif.url,
                                gifDataBase64 = "",
                                contentDescription = "Send ${gif.title} GIF",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = VdaaInk.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(topEnd = 8.dp),
                                modifier = Modifier.align(Alignment.BottomStart)
                            ) {
                                Text(
                                    text = gif.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                color = VdaaGold.copy(alpha = 0.9f),
                                shape = VdaaCorners.small,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                            ) {
                                Text(
                                    text = "GIF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaMidnightDeep,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
