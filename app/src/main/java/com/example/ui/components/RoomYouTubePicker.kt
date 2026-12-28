package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.RoomYouTubeQueueItem
import com.example.data.youtube.YouTubeRoomService
import com.example.data.youtube.YouTubeSearchResult
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaAccentContainer
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaInkDeep
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaSurfaceHighest
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/**
 * Full-screen picker for the room's shared player. The host on seat 1 plays or queues songs, everyone else
 * suggests and upvotes. Songs come from a YouTube search or a pasted link.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomYouTubePickerDialog(
    searchQuery: String,
    searchResults: List<YouTubeSearchResult>,
    isSearching: Boolean,
    isResolvingLink: Boolean,
    searchError: String?,
    currentVideoId: String,
    canControlYouTube: Boolean = true,
    currentUserId: String = "",
    queueItems: List<RoomYouTubeQueueItem> = emptyList(),
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onPlaySearchResult: (YouTubeSearchResult) -> Unit,
    onPlayByLink: (String, onDone: (Boolean) -> Unit) -> Unit,
    onSuggestSearchResult: ((YouTubeSearchResult) -> Unit)? = null,
    onSuggestByLink: ((String, onDone: (Boolean) -> Unit) -> Unit)? = null,
    onToggleQueueUpvote: ((String) -> Unit)? = null,
    onApproveQueueItem: ((String) -> Unit)? = null,
    onPlayQueueItem: ((RoomYouTubeQueueItem) -> Unit)? = null,
    onRemoveQueueItem: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    adsEnabled: Boolean = true
) {
    var activeTab by remember { mutableIntStateOf(if (!canControlYouTube && queueItems.isNotEmpty()) 2 else 0) } // 0 = Search, 1 = Link, 2 = Queue
    var linkDraft by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf<String?>(null) }
    val extractedPreviewId = remember(linkDraft) { YouTubeRoomService.extractVideoId(linkDraft) }

    val quickQueries = remember {
        listOf(
            "Arijit Singh Songs",
            "Punjabi Hit Songs",
            "Haryanvi Hit Songs",
            "Bhojpuri Hit Songs",
            "Lo-fi Chill Beats",
            "Bollywood Acoustic"
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("youtube_picker_dialog"),
            containerColor = VdaaMidnight,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Music and videos",
                                style = MaterialTheme.typography.titleLarge,
                                color = VdaaTextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = if (canControlYouTube) {
                                    "Plays for everyone in the room"
                                } else {
                                    "Suggest songs, the host plays them"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("youtube_picker_back_btn")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to room",
                                tint = VdaaTextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = VdaaMidnight)
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickerTab("Search", activeTab == 0, { activeTab = 0 }, "youtube_tab_search", Modifier.weight(1f))
                    PickerTab("Paste link", activeTab == 1, { activeTab = 1 }, "youtube_tab_link", Modifier.weight(1f))
                    PickerTab(
                        label = if (queueItems.isNotEmpty()) "Queue · ${queueItems.size}" else "Queue",
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        testTag = "youtube_tab_queue",
                        modifier = Modifier.weight(1f)
                    )
                }

                when (activeTab) {
                    0 -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PickerTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = "Song, singer or video",
                                icon = Icons.Rounded.SmartDisplay,
                                clearDescription = "Clear search",
                                testTag = "youtube_search_input",
                                imeAction = ImeAction.Search,
                                onImeAction = { if (searchQuery.isNotBlank()) onSubmitSearch(searchQuery) },
                                onClear = { onSearchQueryChange("") },
                                modifier = Modifier.weight(1f)
                            )
                            val canSearch = searchQuery.isNotBlank() && !isSearching
                            Surface(
                                onClick = { onSubmitSearch(searchQuery) },
                                enabled = canSearch,
                                color = if (canSearch) VdaaAccent else VdaaSurface,
                                contentColor = if (canSearch) VdaaOnAccent else VdaaTextMuted,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("youtube_search_submit_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Search, contentDescription = "Search YouTube")
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            items(quickQueries) { suggestion ->
                                Surface(
                                    onClick = {
                                        onSearchQueryChange(suggestion)
                                        onSubmitSearch(suggestion)
                                    },
                                    color = VdaaSurface,
                                    contentColor = VdaaTextPrimary,
                                    shape = VdaaCorners.pill
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        // YouTube's policy allows an ad here, but never over a playing video.
                        AdMobCompactBanner(
                            adsEnabled = adsEnabled,
                            adUnitId = com.example.data.ads.AdManager.youtubePickerBannerAdUnitId,
                            placementTag = "admob_youtube_picker_banner"
                        )

                        when {
                            isSearching -> YouTubeSearchSkeletonList(modifier = Modifier.weight(1f))

                            searchError != null -> PickerMessage(
                                icon = Icons.Rounded.ErrorOutline,
                                iconTint = VdaaError,
                                title = if (searchError.contains("blocked", ignoreCase = true)) {
                                    "This search isn't allowed"
                                } else {
                                    "Search didn't work"
                                },
                                message = searchError,
                                testTag = "youtube_search_error_state"
                            ) {
                                PickerPrimaryButton("Try again", { onSubmitSearch(searchQuery) }, "youtube_search_retry_btn")
                                TextButton(onClick = { activeTab = 1 }) {
                                    Text("Paste a link instead", color = VdaaAccent)
                                }
                            }

                            searchResults.isEmpty() -> PickerMessage(
                                icon = Icons.Rounded.SmartDisplay,
                                iconTint = VdaaAccent,
                                title = if (searchQuery.isBlank()) "Find something to play" else "No videos yet",
                                message = if (searchQuery.isBlank()) {
                                    "Search above or tap one of the ideas."
                                } else {
                                    "Search for \"$searchQuery\", try other words, or paste a link."
                                },
                                testTag = "youtube_search_empty_state"
                            ) {
                                TextButton(
                                    onClick = { activeTab = 1 },
                                    modifier = Modifier.testTag("youtube_empty_switch_to_link_btn")
                                ) {
                                    Text("Paste a YouTube link", color = VdaaAccent)
                                }
                            }

                            else -> LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("youtube_search_results_list"),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                items(searchResults, key = { it.videoId }) { item ->
                                    YouTubeResultRow(
                                        item = item,
                                        isCurrentlyPlaying = item.videoId == currentVideoId,
                                        canPlayDirect = canControlYouTube,
                                        onAddToQueue = onSuggestSearchResult?.let { suggest -> { suggest(item) } },
                                        onClick = {
                                            if (canControlYouTube) {
                                                onPlaySearchResult(item)
                                                onDismiss()
                                            } else {
                                                onSuggestSearchResult?.invoke(item)
                                                activeTab = 2
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        PickerTextField(
                            value = linkDraft,
                            onValueChange = {
                                linkDraft = it.take(300)
                                linkError = null
                            },
                            placeholder = "youtube.com or youtu.be link",
                            icon = Icons.Rounded.Link,
                            clearDescription = "Clear link",
                            testTag = "youtube_link_input",
                            imeAction = ImeAction.Done,
                            onImeAction = {},
                            onClear = {
                                linkDraft = ""
                                linkError = null
                            }
                        )
                        if (extractedPreviewId != null) {
                            Surface(color = VdaaSurface, shape = VdaaCorners.large, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    VideoThumbnail(
                                        url = YouTubeRoomService.thumbnailUrlFor(extractedPreviewId),
                                        modifier = Modifier.width(120.dp)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = VdaaGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Video found",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VdaaTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                        val problem = linkError
                            ?: "This doesn't look like a YouTube link.".takeIf { linkDraft.isNotBlank() && extractedPreviewId == null }
                        Text(
                            text = problem ?: "Videos, Shorts and live streams all work.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (problem != null) VdaaError else VdaaTextSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        PickerPrimaryButton(
                            text = when {
                                isResolvingLink -> "Loading video"
                                canControlYouTube -> "Play for the room"
                                else -> "Suggest this song"
                            },
                            onClick = {
                                linkError = null
                                if (canControlYouTube) {
                                    onPlayByLink(linkDraft.trim()) { ok ->
                                        if (ok) onDismiss() else linkError = "Couldn't open this link. Check it and try again."
                                    }
                                } else {
                                    onSuggestByLink?.invoke(linkDraft.trim()) { ok ->
                                        if (ok) {
                                            linkDraft = ""
                                            activeTab = 2
                                        } else {
                                            linkError = "Couldn't add this link to the queue."
                                        }
                                    }
                                }
                            },
                            testTag = "youtube_play_link_btn",
                            enabled = extractedPreviewId != null && !isResolvingLink,
                            loading = isResolvingLink,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> if (queueItems.isEmpty()) {
                        PickerMessage(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            iconTint = VdaaAccent,
                            title = "The queue is empty",
                            message = "Add a song. The ones with the most votes come first.",
                            testTag = "youtube_queue_empty_state"
                        ) {
                            PickerPrimaryButton("Find a song", { activeTab = 0 }, "youtube_queue_suggest_cta_btn")
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("youtube_queue_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(queueItems, key = { it.id }) { item ->
                                YouTubeQueueCard(
                                    item = item,
                                    hasUpvoted = currentUserId.isNotBlank() && currentUserId in item.upvoteUids,
                                    canControlYouTube = canControlYouTube,
                                    canRemove = canControlYouTube ||
                                        (currentUserId.isNotBlank() && item.requestedByUid == currentUserId),
                                    onToggleUpvote = { onToggleQueueUpvote?.invoke(item.id) },
                                    onPlay = {
                                        onPlayQueueItem?.invoke(item)
                                        onDismiss()
                                    },
                                    onApprove = { onApproveQueueItem?.invoke(item.id) },
                                    onRemove = { onRemoveQueueItem?.invoke(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) VdaaAccent else VdaaSurface,
        contentColor = if (selected) VdaaOnAccent else VdaaTextSecondary,
        shape = VdaaCorners.pill,
        modifier = modifier
            .height(44.dp)
            .clip(VdaaCorners.pill)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PickerTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    clearDescription: String,
    testTag: String,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = onClear) { Icon(Icons.Rounded.Close, contentDescription = clearDescription) }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onSearch = { onImeAction() }),
        shape = VdaaCorners.pill,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = VdaaSurface,
            unfocusedContainerColor = VdaaSurface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = VdaaTextPrimary,
            unfocusedTextColor = VdaaTextPrimary,
            focusedPlaceholderColor = VdaaTextMuted,
            unfocusedPlaceholderColor = VdaaTextMuted,
            focusedLeadingIconColor = VdaaTextSecondary,
            unfocusedLeadingIconColor = VdaaTextSecondary,
            focusedTrailingIconColor = VdaaTextSecondary,
            unfocusedTrailingIconColor = VdaaTextSecondary,
            cursorColor = VdaaAccent
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun PickerPrimaryButton(
    text: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = VdaaCorners.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = VdaaAccent,
            contentColor = VdaaOnAccent,
            disabledContainerColor = VdaaSurfaceElevated,
            disabledContentColor = VdaaTextMuted
        ),
        contentPadding = PaddingValues(horizontal = 24.dp),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = VdaaTextMuted, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun PickerMessage(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    message: String,
    testTag: String,
    actions: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(color = VdaaSurface, shape = CircleShape, modifier = Modifier.size(72.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = VdaaTextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = VdaaTextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        actions()
    }
}

@Composable
private fun VideoThumbnail(url: String, modifier: Modifier = Modifier, durationText: String = "") {
    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(VdaaCorners.small)
            .background(VdaaInkDeep)
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (durationText.isNotBlank()) {
            Text(
                text = durationText,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .background(VdaaInkDeep.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun YouTubeResultRow(
    item: YouTubeSearchResult,
    isCurrentlyPlaying: Boolean,
    canPlayDirect: Boolean,
    onAddToQueue: (() -> Unit)?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(VdaaCorners.medium)
            .clickable(onClickLabel = if (canPlayDirect) "Play" else "Suggest", onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag("youtube_result_${item.videoId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VideoThumbnail(url = item.thumbnailUrl, durationText = item.durationText, modifier = Modifier.width(120.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = VdaaTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isCurrentlyPlaying) "Playing now" else item.channelTitle.ifBlank { "YouTube" },
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrentlyPlaying) VdaaGreen else VdaaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (canPlayDirect) {
            if (onAddToQueue != null) {
                IconButton(
                    onClick = onAddToQueue,
                    modifier = Modifier.testTag("youtube_result_queue_${item.videoId}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = "Add ${item.title} to the queue",
                        tint = VdaaTextSecondary
                    )
                }
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = VdaaAccent,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(24.dp)
            )
        }
    }
}

@Composable
private fun YouTubeQueueCard(
    item: RoomYouTubeQueueItem,
    hasUpvoted: Boolean,
    canControlYouTube: Boolean,
    canRemove: Boolean,
    onToggleUpvote: () -> Unit,
    onPlay: () -> Unit,
    onApprove: () -> Unit,
    onRemove: () -> Unit
) {
    val isApproved = item.status == RoomYouTubeQueueItem.STATUS_APPROVED
    Surface(
        color = VdaaSurface,
        shape = VdaaCorners.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("youtube_queue_item_${item.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VideoThumbnail(
                    url = item.thumbnailUrl.ifBlank { YouTubeRoomService.thumbnailUrlFor(item.videoId) },
                    modifier = Modifier.width(96.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "From ${item.requestedByName.ifBlank { "a listener" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isApproved) {
                        Text(text = "Approved", style = MaterialTheme.typography.labelMedium, color = VdaaGreen)
                    }
                }
                Surface(
                    onClick = onToggleUpvote,
                    color = if (hasUpvoted) VdaaAccentContainer else VdaaSurfaceElevated,
                    contentColor = if (hasUpvoted) VdaaAccent else VdaaTextPrimary,
                    shape = VdaaCorners.pill,
                    modifier = Modifier.testTag("youtube_queue_upvote_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ThumbUp,
                            contentDescription = if (hasUpvoted) "Remove your vote" else "Vote for this song",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = item.upvoteCount.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
            if (canRemove) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canControlYouTube) {
                        QueueActionButton("Play now", VdaaAccent, VdaaOnAccent, onPlay, "youtube_queue_play_${item.id}")
                        if (!isApproved) {
                            QueueActionButton(
                                text = "Approve",
                                containerColor = VdaaSurfaceElevated,
                                contentColor = VdaaTextPrimary,
                                onClick = onApprove,
                                testTag = "youtube_queue_approve_${item.id}"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = onRemove, modifier = Modifier.testTag("youtube_queue_remove_${item.id}")) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove from the queue",
                            tint = VdaaTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueActionButton(
    text: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Button(
        onClick = onClick,
        shape = VdaaCorners.pill,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = Modifier
            .height(40.dp)
            .testTag(testTag)
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun YouTubeSearchSkeletonList(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "yt_skeleton_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "yt_skeleton_alpha"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("youtube_search_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        items(5) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .aspectRatio(16f / 9f)
                        .clip(VdaaCorners.small)
                        .background(VdaaSurfaceHighest.copy(alpha = alpha))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(VdaaSurfaceHighest.copy(alpha = alpha))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(VdaaSurfaceHighest.copy(alpha = alpha * 0.8f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.4f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(VdaaSurfaceHighest.copy(alpha = alpha * 0.65f))
                    )
                }
            }
        }
    }
}
