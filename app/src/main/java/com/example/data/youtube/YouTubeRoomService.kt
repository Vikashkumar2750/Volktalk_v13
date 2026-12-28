package com.example.data.youtube

import com.example.data.moderation.YouTubeContentSafetyFilter
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Playable YouTube video metadata resolved via keyword search or direct link.
 */
data class YouTubeSearchResult(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val durationText: String = "",
    val thumbnailUrl: String = YouTubeRoomService.thumbnailUrlFor(videoId)
)

/**
 * Stateless service for YouTube link parsing, validation, oEmbed metadata lookup,
 * real YouTube keyword search with strict SafeSearch + content safety filtering,
 * synchronized playback position calculation, and hardened full-viewport IFrame HTML.
 *
 * Uses pure Kotlin + standard JDK networking (no extra dependencies, JVM unit-test safe).
 */
object YouTubeRoomService {

    private val VIDEO_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
    private val ALLOWED_YOUTUBE_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "www.youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    // PREF=f2=8000000 activates YouTube Restricted Mode (SafeSearch) server-side; SOCS+CONSENT bypasses cookie gates.
    private const val YOUTUBE_SAFE_COOKIE =
        "PREF=f2=8000000&hl=en; CONSENT=YES+cb; SOCS=CAESEwgDEgk2ODE3MTM0OTQaAmVuIAEaBgiA_LyaBg"
    private const val INNERTUBE_SEARCH_URL =
        "https://www.youtube.com/youtubei/v1/search?prettyPrint=false"
    private const val INNERTUBE_CLIENT_VERSION = "2.20250115.01.00"
    // YouTube protobuf filter parameter: Videos only (excludes channels, playlists, shelves)
    private const val VIDEOS_ONLY_PARAMS = "EgIQAQ%3D%3D"

    fun isValidVideoId(id: String): Boolean = VIDEO_ID_REGEX.matches(id.trim())

    fun thumbnailUrlFor(videoId: String): String {
        val clean = videoId.trim()
        return if (isValidVideoId(clean)) "https://i.ytimg.com/vi/$clean/hqdefault.jpg" else ""
    }

    /**
     * Extracts and strictly validates an 11-character YouTube video ID from:
     * - Raw 11-char ID (e.g. `dQw4w9WgXcQ`)
     * - `https://www.youtube.com/watch?v=...`
     * - `https://youtu.be/...`
     * - `https://youtube.com/shorts/...`
     * - `https://youtube.com/live/...`
     * - `https://www.youtube.com/embed/...`
     * - `https://m.youtube.com/watch?v=...`
     * - `https://music.youtube.com/watch?v=...`
     *
     * Rejects non-YouTube hosts, private IP/SSRF URLs, javascript: URIs, and malformed IDs.
     */
    fun extractVideoId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.length > 512) return null

        // Direct 11-char ID
        if (isValidVideoId(trimmed)) return trimmed

        // Reject unsafe schemes immediately
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:")) {
            return null
        }

        val normalizedUrl = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
            lower.startsWith("youtube.com") || lower.startsWith("www.youtube.com") ||
                lower.startsWith("m.youtube.com") || lower.startsWith("music.youtube.com") ||
                lower.startsWith("youtu.be") || lower.startsWith("www.youtu.be") ||
                lower.startsWith("youtube-nocookie.com") || lower.startsWith("www.youtube-nocookie.com") ->
                "https://$trimmed"
            else -> return null
        }

        val uri = try {
            URI(normalizedUrl)
        } catch (_: Exception) {
            return null
        }

        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null

        val host = uri.host?.lowercase() ?: return null
        if (host !in ALLOWED_YOUTUBE_HOSTS) return null

        val pathSegments = (uri.path ?: "")
            .split('/')
            .filter { it.isNotBlank() }

        // 1. youtu.be/<id>
        if (host == "youtu.be" || host == "www.youtu.be") {
            val candidate = pathSegments.firstOrNull()?.trim().orEmpty()
            return candidate.takeIf(::isValidVideoId)
        }

        // 2. Query param ?v=<id>
        val query = uri.rawQuery.orEmpty()
        if (query.isNotBlank()) {
            val vParam = query.split('&')
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
                }
                .firstOrNull { (k, _) -> k == "v" }
                ?.second
                ?.substringBefore('#')
                ?.trim()
            if (!vParam.isNullOrBlank() && isValidVideoId(vParam)) {
                return vParam
            }
        }

        // 3. Path forms: /shorts/<id>, /embed/<id>, /live/<id>, /v/<id>
        if (pathSegments.size >= 2) {
            val prefix = pathSegments[0].lowercase()
            if (prefix in setOf("shorts", "embed", "live", "v")) {
                val candidate = pathSegments[1].trim()
                if (isValidVideoId(candidate)) return candidate
            }
        }

        return null
    }

    /**
     * Computes live synchronized playback position in seconds across all room participants.
     */
    fun computeSyncedPositionSeconds(
        basePositionSeconds: Long,
        updatedAtEpochMs: Long,
        isPlaying: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val safeBase = basePositionSeconds.coerceIn(0L, 86_400L)
        if (!isPlaying || updatedAtEpochMs <= 0L) return safeBase
        val elapsedSeconds = ((nowMs - updatedAtEpochMs) / 1000L).coerceAtLeast(0L)
        return (safeBase + elapsedSeconds).coerceIn(0L, 86_400L)
    }

    /**
     * Resolves a pasted YouTube link or 11-char ID into playable metadata using YouTube's
     * public oEmbed endpoint (no API key required) and screens it with [YouTubeContentSafetyFilter].
     */
    suspend fun resolveVideoByUrlOrId(rawInput: String): Result<YouTubeSearchResult> = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(rawInput)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Please enter a valid YouTube link (youtube.com or youtu.be) or 11-character video ID.")
            )

        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val encodedWatchUrl = URLEncoder.encode(watchUrl, StandardCharsets.UTF_8.name())
        val oEmbedEndpoint = "https://www.youtube.com/oembed?url=$encodedWatchUrl&format=json"

        val fallback = YouTubeSearchResult(
            videoId = videoId,
            title = "YouTube Video ($videoId)",
            channelTitle = "YouTube",
            durationText = "",
            thumbnailUrl = thumbnailUrlFor(videoId)
        )

        try {
            val (statusCode, json) = httpGetStatusAndText(oEmbedEndpoint, timeoutMs = 6000)
            if (statusCode == 401 || statusCode == 404) {
                return@withContext Result.failure(
                    IllegalArgumentException("This YouTube upload has disabled in-app playback or is unavailable. Please pick another version of this song.")
                )
            }
            if (json.isNullOrBlank()) return@withContext Result.success(fallback)

            val title = extractJsonStringField(json, "title")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.take(160)
                ?: fallback.title
            val author = extractJsonStringField(json, "author_name")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.take(80)
                ?: "YouTube"
            val thumb = extractJsonStringField(json, "thumbnail_url")
                ?.trim()
                ?.takeIf { it.startsWith("https://") && it.length <= 300 }
                ?: thumbnailUrlFor(videoId)

            val safety = YouTubeContentSafetyFilter.checkVideoMetadata(title, author)
            if (!safety.isAllowed) {
                return@withContext Result.failure(IllegalArgumentException(safety.reason))
            }

            Result.success(
                YouTubeSearchResult(
                    videoId = videoId,
                    title = title,
                    channelTitle = author,
                    durationText = "",
                    thumbnailUrl = thumb
                )
            )
        } catch (_: Exception) {
            Result.success(fallback)
        }
    }

    /**
     * Searches YouTube live by keywords using a resilient 3-tier pipeline:
     * 1. YouTube InnerTube `WEB` JSON Search API (with `lockedSafetyMode: true` + `safeSearch: STRICT`)
     * 2. YouTube InnerTube `MWEB` JSON Search API fallback
     * 3. Consent-bypassed Restricted Mode `www.youtube.com/results` HTML fallback
     *
     * Strictly enforces [YouTubeContentSafetyFilter] on both the query and every returned result.
     */
    suspend fun searchVideos(
        query: String,
        maxResults: Int = 18
    ): Result<List<YouTubeSearchResult>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter keywords to search YouTube."))
        }

        // 1. Strict safety gate on query BEFORE contacting YouTube
        val querySafety = YouTubeContentSafetyFilter.checkQuery(cleanQuery)
        if (!querySafety.isAllowed) {
            return@withContext Result.failure(IllegalArgumentException(querySafety.reason))
        }

        // If the user pasted a direct YouTube link inside the search box, resolve & safety-check it immediately.
        val directId = extractVideoId(cleanQuery)
        if (directId != null && (cleanQuery.contains("youtu", ignoreCase = true) || cleanQuery.length == 11)) {
            val resolved = resolveVideoByUrlOrId(cleanQuery)
            return@withContext resolved.map { listOf(it) }
        }

        val targetCount = maxResults.coerceIn(1, 25)
        val rawLimit = (targetCount + 12).coerceAtMost(40)
        var anyNetworkSucceeded = false
        var rawParsed = emptyList<YouTubeSearchResult>()

        // Tier 1: Official YouTube InnerTube WEB JSON API (fast, clean JSON, Restricted Mode locked on)
        try {
            val webJson = httpPostInnerTubeSearch(
                query = cleanQuery,
                clientName = "WEB",
                clientHeaderId = "1",
                userAgent = USER_AGENT,
                timeoutMs = 9000
            )
            if (!webJson.isNullOrBlank()) {
                anyNetworkSucceeded = true
                rawParsed = parseRawSearchResults(webJson, maxResults = rawLimit)
            }
        } catch (_: Exception) {
            // Fall through to Tier 2
        }

        // Tier 2: InnerTube MWEB JSON API fallback
        if (rawParsed.isEmpty()) {
            try {
                val mwebJson = httpPostInnerTubeSearch(
                    query = cleanQuery,
                    clientName = "MWEB",
                    clientHeaderId = "2",
                    userAgent = MOBILE_USER_AGENT,
                    timeoutMs = 9000
                )
                if (!mwebJson.isNullOrBlank()) {
                    anyNetworkSucceeded = true
                    rawParsed = parseRawSearchResults(mwebJson, maxResults = rawLimit)
                }
            } catch (_: Exception) {
                // Fall through to Tier 3
            }
        }

        // Tier 3: Consent-bypassed Restricted Mode HTML search page fallback
        if (rawParsed.isEmpty()) {
            try {
                val encoded = URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8.name())
                val searchUrl = "https://www.youtube.com/results?search_query=$encoded&sp=$VIDEOS_ONLY_PARAMS&hl=en&gl=IN"
                val html = httpGetText(searchUrl, timeoutMs = 10_000, includeYouTubeCookies = true)
                if (!html.isNullOrBlank()) {
                    anyNetworkSucceeded = true
                    rawParsed = parseRawSearchResults(html, maxResults = rawLimit)
                }
            } catch (_: Exception) {
                // Handled below
            }
        }

        if (!anyNetworkSucceeded) {
            return@withContext Result.failure(
                IllegalStateException("Could not reach YouTube search right now. Check your internet connection or paste a YouTube link directly.")
            )
        }

        // 2. Strict safety gate on EVERY returned result (title + channel)
        val safeCandidates = rawParsed
            .filter { YouTubeContentSafetyFilter.checkVideoMetadata(it.title, it.channelTitle).isAllowed }

        if (rawParsed.isNotEmpty() && safeCandidates.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(YouTubeContentSafetyFilter.BLOCKED_QUERY_REASON)
            )
        }

        // 3. Fast parallel oEmbed embeddability verification:
        // YouTube's public oEmbed endpoint returns HTTP 200 for embeddable videos and
        // HTTP 401/404 when the owner disabled third-party playback or the video is unavailable
        // (without triggering InnerTube's "Sign in to confirm you're not a bot" gate).
        val inspected = coroutineScope {
            safeCandidates.take(20).map { item ->
                async(Dispatchers.IO) {
                    item to checkVideoEmbeddable(item.videoId)
                }
            }.awaitAll()
        }
        val confirmedPlayable = inspected.filter { it.second == true }.map { it.first }
        val unknownStatus = inspected.filter { it.second == null }.map { it.first }
        val filtered = confirmedPlayable + unknownStatus
        val finalResults = if (filtered.isNotEmpty()) {
            filtered.take(targetCount)
        } else {
            // Safety fallback: never wipe out valid search results if oEmbed probing is rate-limited
            safeCandidates.take(targetCount)
        }

        Result.success(finalResults)
    }

    /**
     * Parses a YouTube `playabilityStatus` JSON block.
     * Returns `true` if explicitly embeddable & playable, `false` if owner/label disabled
     * embedding or video is unavailable/age-restricted, or `null` if indeterminate
     * (including YouTube's "not a bot" LOGIN_REQUIRED challenge, which must never wipe out search results).
     */
    fun parsePlayableInEmbedStatus(playerJson: String): Boolean? {
        if (playerJson.isBlank()) return null
        val marker = "\"playabilityStatus\":{"
        val idx = playerJson.indexOf(marker)
        if (idx < 0) return null
        val blockStart = idx + marker.length - 1
        val blockEnd = findMatchingBraceEnd(playerJson, blockStart, maxScanChars = 16_000)
        if (blockEnd <= blockStart) return null
        val block = playerJson.substring(blockStart, blockEnd + 1)
        val compact = block.replace(" ", "").lowercase()
        val lowerBlock = block.lowercase()

        if (compact.contains("\"playableinembed\":false")) return false
        if (compact.contains("\"embeddable\":false")) return false

        if (lowerBlock.contains("disabled by the video owner") ||
            lowerBlock.contains("unavailable in your") ||
            lowerBlock.contains("video unavailable")
        ) {
            return false
        }

        val status = extractJsonStringField(block, "status")?.uppercase().orEmpty()
        if (status == "LOGIN_REQUIRED") {
            return if (lowerBlock.contains("not a bot")) {
                null
            } else if (lowerBlock.contains("age") || lowerBlock.contains("private")) {
                false
            } else {
                null
            }
        }
        if (status == "UNPLAYABLE" || status == "ERROR" || status == "LIVE_STREAM_OFFLINE") {
            return false
        }
        if (status == "OK" && compact.contains("\"playableinembed\":true")) {
            return true
        }
        return if (status == "OK") true else null
    }

    /**
     * Checks whether a YouTube video permits third-party embedded playback using YouTube's
     * lightweight public oEmbed endpoint (no bot-check false negatives):
     * - HTTP 200..299 -> `true` (confirmed embeddable)
     * - HTTP 401 / 404 -> `false` (owner disabled embedding / unavailable)
     * - HTTP 403 / 429 / 5xx / timeout -> `null` (indeterminate; keep candidate)
     */
    private fun checkVideoEmbeddable(videoId: String): Boolean? {
        if (!isValidVideoId(videoId)) return false
        return try {
            val watchUrl = URLEncoder.encode("https://www.youtube.com/watch?v=$videoId", StandardCharsets.UTF_8.name())
            val conn = (URL("https://www.youtube.com/oembed?url=$watchUrl&format=json").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2200
                readTimeout = 2200
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            try {
                when (conn.responseCode) {
                    in 200..299 -> true
                    401, 404 -> false
                    else -> null
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses YouTube search JSON/HTML (`videoRenderer`, `compactVideoRenderer`,
     * `videoWithContextRenderer`, and `lockupViewModel`) into deduplicated, safety-filtered
     * [YouTubeSearchResult] entries. Pure Kotlin so it runs identically on Android and JVM tests.
     */
    fun parseSearchResultsFromHtml(html: String, maxResults: Int = 15): List<YouTubeSearchResult> {
        val raw = parseRawSearchResults(html, maxResults = (maxResults + 10).coerceAtMost(40))
        return raw
            .filter { YouTubeContentSafetyFilter.checkVideoMetadata(it.title, it.channelTitle).isAllowed }
            .take(maxResults.coerceIn(1, 25))
    }

    private fun parseRawSearchResults(source: String, maxResults: Int): List<YouTubeSearchResult> {
        if (source.isBlank()) return emptyList()
        val normalized = unescapeHexJsPayloadIfNeeded(source)
        val results = mutableListOf<YouTubeSearchResult>()
        val seenIds = mutableSetOf<String>()

        val standardMarkers = listOf(
            "\"videoRenderer\":{",
            "\"compactVideoRenderer\":{",
            "\"videoWithContextRenderer\":{"
        )
        for (marker in standardMarkers) {
            var searchIndex = 0
            while (results.size < maxResults) {
                val found = normalized.indexOf(marker, searchIndex)
                if (found < 0) break
                val blockStart = found + marker.length - 1
                val blockEnd = findMatchingBraceEnd(normalized, blockStart, maxScanChars = 22_000)
                if (blockEnd <= blockStart) {
                    searchIndex = found + marker.length
                    continue
                }
                val block = normalized.substring(blockStart, blockEnd + 1)
                searchIndex = blockEnd + 1

                val videoId = extractJsonStringField(block, "videoId")?.trim().orEmpty()
                if (!isValidVideoId(videoId) || !seenIds.add(videoId)) continue

                val title = (
                    extractNestedText(block, "title")
                        ?: extractNestedText(block, "headline")
                    )?.trim()?.takeIf { it.isNotBlank() }?.take(160)
                    ?: continue
                val channel = (
                    extractNestedText(block, "ownerText")
                        ?: extractNestedText(block, "longBylineText")
                        ?: extractNestedText(block, "shortBylineText")
                    )?.trim()?.takeIf { it.isNotBlank() }
                    ?: "YouTube"
                val duration = extractNestedText(block, "lengthText").orEmpty().trim().take(20)

                results.add(
                    YouTubeSearchResult(
                        videoId = videoId,
                        title = title,
                        channelTitle = channel.take(80),
                        durationText = duration,
                        thumbnailUrl = thumbnailUrlFor(videoId)
                    )
                )
            }
            if (results.size >= maxResults) break
        }

        // Also parse newer YouTube 2025 `lockupViewModel` cards if still short on results
        if (results.size < maxResults) {
            val lockupMarker = "\"lockupViewModel\":{"
            var searchIndex = 0
            while (results.size < maxResults) {
                val found = normalized.indexOf(lockupMarker, searchIndex)
                if (found < 0) break
                val blockStart = found + lockupMarker.length - 1
                val blockEnd = findMatchingBraceEnd(normalized, blockStart, maxScanChars = 22_000)
                if (blockEnd <= blockStart) {
                    searchIndex = found + lockupMarker.length
                    continue
                }
                val block = normalized.substring(blockStart, blockEnd + 1)
                searchIndex = blockEnd + 1

                val contentType = extractJsonStringField(block, "contentType").orEmpty()
                if (contentType.isNotBlank() && !contentType.contains("VIDEO", ignoreCase = true)) continue

                val videoId = extractJsonStringField(block, "contentId")?.trim().orEmpty()
                if (!isValidVideoId(videoId) || !seenIds.add(videoId)) continue

                val title = extractNestedText(block, "title")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.take(160)
                    ?: continue
                val channel = run {
                    val partsIdx = block.indexOf("\"metadataParts\":[")
                    if (partsIdx >= 0) {
                        extractJsonStringField(block.substring(partsIdx), "content")
                    } else {
                        extractNestedText(block, "metadataParts")
                    }
                }?.trim()?.takeIf { it.isNotBlank() } ?: "YouTube"

                results.add(
                    YouTubeSearchResult(
                        videoId = videoId,
                        title = title,
                        channelTitle = channel.take(80),
                        durationText = "",
                        thumbnailUrl = thumbnailUrlFor(videoId)
                    )
                )
            }
        }

        return results
    }

    const val DEFAULT_APP_ORIGIN = "https://com.aistudio.vdaatalk.rxoqhr"

    /**
     * Generates a hardened, self-contained HTML page hosting the official YouTube IFrame Player API
     * that fills the page, with synced play/pause/seek/volume/mute JS hooks.
     *
     * Uses the app's own HTTPS package-name origin + strict-origin-when-cross-origin Referrer Policy
     * as required by YouTube's Embedded Player Client Identity policy (prevents Error 152-4 / 153).
     */
    fun buildEmbedHtml(
        videoId: String,
        startSeconds: Long,
        autoplay: Boolean,
        muted: Boolean,
        showControls: Boolean,
        initialVolume: Int = 100,
        embedOrigin: String = DEFAULT_APP_ORIGIN
    ): String {
        val safeId = if (isValidVideoId(videoId)) videoId else ""
        val safeStart = startSeconds.coerceIn(0L, 86_400L)
        val safeVolume = initialVolume.coerceIn(0, 100)
        val safeOrigin = embedOrigin
            .trim()
            .takeIf { it.startsWith("https://") && !it.contains("youtube.com", ignoreCase = true) }
            ?: DEFAULT_APP_ORIGIN
        val encodedOrigin = URLEncoder.encode(safeOrigin, StandardCharsets.UTF_8.name())
        val autoplayFlag = if (autoplay) 1 else 0
        val muteFlag = if (muted || safeVolume <= 0) 1 else 0
        // Always keep YouTube's internal iframe controls disabled (controls=0) because Voktalk
        // renders dedicated native controls gated strictly to Room Owner/Admin on Seat #1,
        // and disabling iframe chrome prevents accidental navigation to m.youtube.com browser pages.
        val controlsFlag = if (showControls) 0 else 0
        val embedUrl = "https://www.youtube.com/embed/$safeId" +
            "?enablejsapi=1" +
            "&autoplay=$autoplayFlag" +
            "&mute=$muteFlag" +
            "&controls=$controlsFlag" +
            "&disablekb=1" +
            "&playsinline=1" +
            "&rel=0" +
            "&modestbranding=1" +
            "&fs=0" +
            "&iv_load_policy=3" +
            "&start=$safeStart" +
            "&origin=$encodedOrigin" +
            "&widget_referrer=$encodedOrigin"

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="referrer" content="strict-origin-when-cross-origin" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  background-color: #090D16;
                  overflow: hidden;
                }
                #player {
                  position: absolute;
                  top: 0;
                  left: 0;
                  width: 100%;
                  height: 100%;
                  border: 0;
                  display: block;
                }
              </style>
            </head>
            <body>
              <iframe
                id="player"
                width="100%"
                height="100%"
                src="$embedUrl"
                frameborder="0"
                referrerpolicy="strict-origin-when-cross-origin"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
                allowfullscreen
              ></iframe>
              <script>
                var player = null;
                var playerReady = false;
                var desiredState = {
                  videoId: '$safeId',
                  playing: ${if (autoplay) "true" else "false"},
                  startSeconds: $safeStart,
                  muted: ${if (muted) "true" else "false"},
                  volume: $safeVolume
                };

                function applyVolumeAndMute() {
                  if (!player || !playerReady) return;
                  try {
                    var clampedVol = Math.max(0, Math.min(100, Math.round(Number(desiredState.volume) || 0)));
                    if (desiredState.muted || clampedVol <= 0) {
                      player.mute();
                    } else {
                      player.unMute();
                      player.setVolume(clampedVol);
                    }
                  } catch (e) {}
                }

                var endedSentForVideoKey = '';
                function getVideoPlaybackKey() {
                  return String(desiredState.videoId || '') + '|' + String(desiredState.syncNonce || 0);
                }
                function triggerEndedOnce() {
                  var key = getVideoPlaybackKey();
                  if (!desiredState.videoId || endedSentForVideoKey === key) return;
                  endedSentForVideoKey = key;
                  try {
                    if (window.VoktalkYtBridge && window.VoktalkYtBridge.onPlayerEnded) {
                      window.VoktalkYtBridge.onPlayerEnded();
                    }
                  } catch (e) {}
                }

                function applyDesiredState(forceSeek) {
                  if (!player || !playerReady || !desiredState.videoId) return;
                  if (inBackground) {
                    try { player.pauseVideo(); } catch (e) {}
                    return;
                  }
                  try {
                    applyVolumeAndMute();
                    var currentId = '';
                    try {
                      var data = player.getVideoData();
                      if (data && data.video_id) currentId = data.video_id;
                    } catch (e) {}

                    if (currentId && currentId !== desiredState.videoId) {
                      endedSentForVideoKey = '';
                      lastSentCur = -1;
                      lastSentDur = -1;
                      if (desiredState.playing) {
                        player.loadVideoById({ videoId: desiredState.videoId, startSeconds: desiredState.startSeconds });
                      } else {
                        player.cueVideoById({ videoId: desiredState.videoId, startSeconds: desiredState.startSeconds });
                      }
                      setTimeout(applyVolumeAndMute, 250);
                      return;
                    }

                    if (forceSeek) {
                      var curTime = 0;
                      try { curTime = player.getCurrentTime() || 0; } catch (e) {}
                      if (Math.abs(curTime - desiredState.startSeconds) > 2) {
                        player.seekTo(desiredState.startSeconds, true);
                      }
                    }

                    if (desiredState.playing) {
                      player.playVideo();
                    } else {
                      player.pauseVideo();
                    }
                    applyVolumeAndMute();
                  } catch (e) {}
                }

                var lastSentCur = -1;
                var lastSentDur = -1;
                function emitProgress(force) {
                  if (!player || !playerReady) return;
                  try {
                    var cur = Math.max(0, Math.floor(player.getCurrentTime() || 0));
                    var dur = Math.max(0, Math.floor(player.getDuration() || 0));
                    if (force || cur !== lastSentCur || dur !== lastSentDur) {
                      lastSentCur = cur;
                      lastSentDur = dur;
                      if (window.VoktalkYtBridge && window.VoktalkYtBridge.onPlayerProgress) {
                        window.VoktalkYtBridge.onPlayerProgress(cur, dur);
                      }
                    }
                    // Backup auto-advance trigger in case WebView swallows YT state 0 (ENDED)
                    if (desiredState.playing && dur > 5 && cur >= dur - 1) {
                      triggerEndedOnce();
                    }
                  } catch (e) {}
                }

                window.voktalkSeekTo = function(positionSeconds) {
                  var target = Math.max(0, Math.floor(Number(positionSeconds) || 0));
                  desiredState.startSeconds = target;
                  if (target < 3) {
                    endedSentForVideoKey = '';
                  }
                  if (player && playerReady) {
                    try {
                      player.seekTo(target, true);
                      emitProgress(true);
                    } catch (e) {}
                  }
                };

                window.voktalkSyncYouTube = function(videoId, playing, positionSeconds, muted, forceSeek, volumePercent) {
                  var nextId = videoId || '';
                  var nextPos = Math.max(0, Number(positionSeconds) || 0);
                  if (nextId !== desiredState.videoId || (forceSeek && nextPos < 3)) {
                    desiredState.syncNonce = (desiredState.syncNonce || 0) + 1;
                    endedSentForVideoKey = '';
                  }
                  desiredState.videoId = nextId;
                  desiredState.playing = !!playing;
                  desiredState.startSeconds = nextPos;
                  desiredState.muted = !!muted;
                  if (typeof volumePercent === 'number' && !isNaN(volumePercent)) {
                    desiredState.volume = Math.max(0, Math.min(100, Math.round(volumePercent)));
                  }
                  applyDesiredState(!!forceSeek);
                  emitProgress(true);
                };

                window.voktalkSetMuted = function(muted) {
                  desiredState.muted = !!muted;
                  applyVolumeAndMute();
                };

                window.voktalkSetVolume = function(volumePercent, muted) {
                  if (typeof volumePercent === 'number' && !isNaN(volumePercent)) {
                    desiredState.volume = Math.max(0, Math.min(100, Math.round(volumePercent)));
                  }
                  if (typeof muted === 'boolean') {
                    desiredState.muted = muted;
                  }
                  applyVolumeAndMute();
                };

                // The room keeps playing for others, so desiredState stays the same while we are away.
                var inBackground = false;
                window.voktalkSetInBackground = function(away, positionSeconds, playing) {
                  inBackground = !!away;
                  if (!inBackground) {
                    desiredState.playing = !!playing;
                    desiredState.startSeconds = Math.max(0, Number(positionSeconds) || 0);
                  }
                  applyDesiredState(!inBackground);
                };

                window.voktalkForcePlay = function() {
                  desiredState.playing = true;
                  if (player && playerReady) {
                    try {
                      player.playVideo();
                      applyVolumeAndMute();
                    } catch (e) {}
                  }
                };

                window.voktalkGetCurrentSeconds = function() {
                  if (player && playerReady) {
                    try {
                      return Math.floor(player.getCurrentTime() || 0);
                    } catch (e) {}
                  }
                  return desiredState.startSeconds || 0;
                };

                var lastResizeMs = 0;
                window.addEventListener('resize', function() {
                  lastResizeMs = Date.now();
                });

                function onYouTubeIframeAPIReady() {
                  player = new YT.Player('player', {
                    events: {
                      onReady: function() {
                        playerReady = true;
                        applyDesiredState(false);
                        emitProgress(true);
                        setInterval(function() { emitProgress(false); }, 500);
                      },
                      onStateChange: function(ev) {
                        if (inBackground && ev && (ev.data === 1 || ev.data === 3)) {
                          player.pauseVideo();
                        } else if (ev && ev.data === 1) {
                          applyVolumeAndMute();
                          emitProgress(true);
                          try {
                            if (window.VoktalkYtBridge && window.VoktalkYtBridge.onPlayerPlaying) {
                              window.VoktalkYtBridge.onPlayerPlaying();
                            }
                          } catch (e) {}
                        } else if (ev && ev.data === 3) {
                          applyVolumeAndMute();
                        } else if (ev && ev.data === 2) {
                          if (desiredState.playing && (Date.now() - lastResizeMs) < 1200) {
                            setTimeout(function() {
                              if (desiredState.playing && !inBackground && player && playerReady) {
                                try {
                                  player.playVideo();
                                  applyVolumeAndMute();
                                } catch (e) {}
                              }
                            }, 120);
                          } else if (desiredState.playing && !inBackground) {
                            // Only a pause on this phone. The app already knows when the room pauses.
                            try {
                              if (window.VoktalkYtBridge && window.VoktalkYtBridge.onPlayerPaused) {
                                window.VoktalkYtBridge.onPlayerPaused();
                              }
                            } catch (e) {}
                          }
                        } else if (ev && ev.data === 0) {
                          triggerEndedOnce();
                        }
                      },
                      onError: function(ev) {
                        var code = ev && typeof ev.data === 'number' ? ev.data : -1;
                        try {
                          if (window.VoktalkYtBridge && window.VoktalkYtBridge.onPlayerError) {
                            window.VoktalkYtBridge.onPlayerError(code);
                          }
                        } catch (e) {}
                      }
                    }
                  });
                }

                var tag = document.createElement('script');
                tag.src = 'https://www.youtube.com/iframe_api';
                var firstScript = document.getElementsByTagName('script')[0];
                firstScript.parentNode.insertBefore(tag, firstScript);
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun httpPostInnerTubeSearch(
        query: String,
        clientName: String,
        clientHeaderId: String,
        userAgent: String,
        timeoutMs: Int
    ): String? {
        val escapedQuery = escapeJsonString(query)
        val payload = """
            {
              "context": {
                "client": {
                  "clientName": "$clientName",
                  "clientVersion": "$INNERTUBE_CLIENT_VERSION",
                  "hl": "en",
                  "gl": "IN",
                  "safeSearch": "STRICT"
                },
                "user": {
                  "lockedSafetyMode": true
                }
              },
              "query": "$escapedQuery",
              "params": "$VIDEOS_ONLY_PARAMS"
            }
        """.trimIndent()

        val connection = (URL(INNERTUBE_SEARCH_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Language", "en-IN,en-US;q=0.9,en;q=0.8")
            setRequestProperty("Origin", "https://www.youtube.com")
            setRequestProperty("Referer", "https://www.youtube.com/")
            setRequestProperty("X-YouTube-Client-Name", clientHeaderId)
            setRequestProperty("X-YouTube-Client-Version", INNERTUBE_CLIENT_VERSION)
            setRequestProperty("Cookie", YOUTUBE_SAFE_COOKIE)
        }
        return try {
            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }
            val code = connection.responseCode
            if (code !in 200..299) return null
            readStreamCapped(connection.inputStream, maxChars = 1_600_000)
        } finally {
            connection.disconnect()
        }
    }

    private fun httpGetStatusAndText(
        urlString: String,
        timeoutMs: Int,
        includeYouTubeCookies: Boolean = false
    ): Pair<Int, String?> {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept-Language", "en-IN,en-US;q=0.9,en;q=0.8")
            setRequestProperty("Accept", "text/html,application/json;q=0.9,*/*;q=0.8")
            if (includeYouTubeCookies) {
                setRequestProperty("Cookie", YOUTUBE_SAFE_COOKIE)
            }
        }
        return try {
            val code = connection.responseCode
            val body = if (code in 200..299) {
                readStreamCapped(connection.inputStream, maxChars = 1_600_000)
            } else {
                null
            }
            code to body
        } finally {
            connection.disconnect()
        }
    }

    private fun httpGetText(
        urlString: String,
        timeoutMs: Int,
        includeYouTubeCookies: Boolean = false
    ): String? = httpGetStatusAndText(urlString, timeoutMs, includeYouTubeCookies).second

    private fun readStreamCapped(input: java.io.InputStream, maxChars: Int): String {
        return BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { reader ->
            val sb = StringBuilder()
            val buffer = CharArray(8192)
            var totalRead = 0
            while (totalRead < maxChars) {
                val count = reader.read(buffer)
                if (count <= 0) break
                sb.append(buffer, 0, count)
                totalRead += count
            }
            sb.toString()
        }
    }

    private fun escapeJsonString(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        for (ch in raw) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code >= 0x20) sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescapeHexJsPayloadIfNeeded(raw: String): String {
        if (!raw.contains("\\x7b") && !raw.contains("\\x22")) return raw
        return raw
            .replace("\\x7b", "{")
            .replace("\\x7d", "}")
            .replace("\\x22", "\"")
            .replace("\\x5b", "[")
            .replace("\\x5d", "]")
            .replace("\\x3d", "=")
            .replace("\\x26", "&")
    }

    private fun findMatchingBraceEnd(source: String, openBraceIndex: Int, maxScanChars: Int): Int {
        if (openBraceIndex < 0 || openBraceIndex >= source.length || source[openBraceIndex] != '{') return -1
        var depth = 0
        var inString = false
        var escaped = false
        val limit = minOf(source.length, openBraceIndex + maxScanChars)
        for (i in openBraceIndex until limit) {
            val ch = source[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return -1
    }

    private fun extractNestedText(block: String, key: String): String? {
        val keyToken = "\"$key\":{"
        val idx = block.indexOf(keyToken)
        if (idx < 0) return null
        val objStart = idx + keyToken.length - 1
        val objEnd = findMatchingBraceEnd(block, objStart, maxScanChars = 3_500)
        if (objEnd <= objStart) return null
        val sub = block.substring(objStart, objEnd + 1)
        extractJsonStringField(sub, "simpleText")?.takeIf { it.isNotBlank() }?.let { return it }
        extractJsonStringField(sub, "content")?.takeIf { it.isNotBlank() }?.let { return it }
        // Combine all "text" entries inside a YouTube `runs` array so titles aren't truncated at first run
        val joinedRuns = extractAllTextRuns(sub)
        if (joinedRuns.isNotBlank()) return joinedRuns
        return extractJsonStringField(sub, "text")
    }

    private fun extractAllTextRuns(json: String): String {
        val needle = "\"text\""
        val sb = StringBuilder()
        var idx = json.indexOf(needle)
        var pieces = 0
        while (idx >= 0 && pieces < 12) {
            var cursor = idx + needle.length
            while (cursor < json.length && json[cursor].isWhitespace()) cursor++
            if (cursor < json.length && json[cursor] == ':') {
                cursor++
                while (cursor < json.length && json[cursor].isWhitespace()) cursor++
                if (cursor < json.length && json[cursor] == '"') {
                    val value = readJsonStringLiteral(json, cursor)
                    if (!value.isNullOrEmpty()) {
                        sb.append(value)
                        pieces++
                    }
                }
            }
            idx = json.indexOf(needle, idx + needle.length)
        }
        return sb.toString().trim()
    }

    private fun extractJsonStringField(json: String, fieldName: String): String? {
        val needle = "\"$fieldName\""
        var idx = json.indexOf(needle)
        while (idx >= 0) {
            var cursor = idx + needle.length
            while (cursor < json.length && json[cursor].isWhitespace()) cursor++
            if (cursor < json.length && json[cursor] == ':') {
                cursor++
                while (cursor < json.length && json[cursor].isWhitespace()) cursor++
                if (cursor < json.length && json[cursor] == '"') {
                    return readJsonStringLiteral(json, cursor)
                }
            }
            idx = json.indexOf(needle, idx + needle.length)
        }
        return null
    }

    private fun readJsonStringLiteral(source: String, quoteStart: Int): String? {
        if (quoteStart < 0 || quoteStart >= source.length || source[quoteStart] != '"') return null
        val out = StringBuilder()
        var i = quoteStart + 1
        while (i < source.length) {
            val ch = source[i]
            when {
                ch == '"' -> return out.toString()
                ch == '\\' && i + 1 < source.length -> {
                    val next = source[i + 1]
                    when (next) {
                        '"' -> { out.append('"'); i += 2 }
                        '\\' -> { out.append('\\'); i += 2 }
                        '/' -> { out.append('/'); i += 2 }
                        'b' -> { out.append('\b'); i += 2 }
                        'f' -> { out.append('\u000C'); i += 2 }
                        'n' -> { out.append('\n'); i += 2 }
                        'r' -> { out.append('\r'); i += 2 }
                        't' -> { out.append('\t'); i += 2 }
                        'u' -> {
                            if (i + 5 < source.length) {
                                val hex = source.substring(i + 2, i + 6)
                                val code = hex.toIntOrNull(16)
                                if (code != null) out.append(code.toChar())
                                i += 6
                            } else {
                                i += 2
                            }
                        }
                        else -> { out.append(next); i += 2 }
                    }
                }
                else -> {
                    out.append(ch)
                    i++
                }
            }
        }
        return null
    }
}
