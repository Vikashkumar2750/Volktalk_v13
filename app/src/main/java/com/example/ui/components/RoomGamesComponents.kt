package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.games.RoomGameType
import com.example.data.model.RoomActiveGame
import com.example.data.model.RoomSeat
import com.example.data.model.VoiceRoom
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaAccentContainer
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaSurfaceHighest
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Compact, clean, closable & locally minimizable Active Game Stage Card.
 * Sits directly below the 10-seat stage and above the live chat messages area.
 */
@Composable
fun RoomActiveGameStageCard(
    room: VoiceRoom,
    activeGame: RoomActiveGame,
    currentUserId: String,
    canManageGames: Boolean,
    isMinimized: Boolean,
    accentColor: Color,
    onToggleMinimized: () -> Unit,
    onCloseGame: () -> Unit,
    onRapidFireScoreNext: (answered: Boolean) -> Unit,
    onRapidFireSpinNextSeat: () -> Unit,
    onTruthDareChoose: (subMode: String) -> Unit,
    onTruthDareSpinMic: () -> Unit,
    onDebateVote: (side: String) -> Unit,
    onDebateNextTopic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalVdaaDarkTheme.current
    val gameType = RoomGameType.fromWire(activeGame.type) ?: return
    val isTargetUser = activeGame.targetUserId.isNotBlank() && activeGame.targetUserId == currentUserId

    // Live 1-second local countdown tick for Rapid Fire (and optional timer display)
    var remainingSec by remember(activeGame.timerEndsAtEpochMs, activeGame.promptId) {
        val rem = if (activeGame.timerEndsAtEpochMs > 0L) {
            ((activeGame.timerEndsAtEpochMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        } else 0L
        mutableLongStateOf(rem)
    }
    LaunchedEffect(activeGame.timerEndsAtEpochMs, activeGame.promptId) {
        if (activeGame.timerEndsAtEpochMs > 0L) {
            while (true) {
                val rem = ((activeGame.timerEndsAtEpochMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                remainingSec = rem
                if (rem <= 0L) break
                delay(500L)
            }
        }
    }

    val modeAccent = when (gameType) {
        RoomGameType.DEBATE -> VdaaTeal
        else -> VdaaAccent
    }

    Surface(
        color = VdaaSurface,
        shape = VdaaCorners.large,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .animateContentSize(animationSpec = tween(180))
            .testTag("room_active_game_card")
    ) {
        if (isMinimized) {
            // Ultra-compact 34dp local minimized pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clickable(onClick = onToggleMinimized)
                    .padding(horizontal = 10.dp)
                    .testTag("room_game_minimized_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = buildString {
                        append(gameType.displayName)
                        if (activeGame.targetUserName.isNotBlank()) {
                            append(" · ")
                            append(activeGame.targetUserName)
                        } else if (gameType == RoomGameType.DEBATE) {
                            val (a, b) = room.debateVoteCounts()
                            append(" · ${a + b} votes")
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (gameType == RoomGameType.RAPID_FIRE && activeGame.timerEndsAtEpochMs > 0L) {
                    Text(
                        text = "$remainingSec sec",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (remainingSec <= 5L) VdaaError else VdaaGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Expand",
                    style = MaterialTheme.typography.labelSmall,
                    color = modeAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Expand game card",
                    tint = modeAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
            return@Surface
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Mode badge + Target / Round + Timer + Local Minimize + Host Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = gameType.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = VdaaTextPrimary,
                    maxLines = 1
                )

                val subtitleText = when (gameType) {
                    RoomGameType.RAPID_FIRE -> {
                        val seatTag = if (activeGame.targetSeatNumber > 0L) "Seat ${activeGame.targetSeatNumber} " else ""
                        "${seatTag}${activeGame.targetUserName.ifBlank { "Speaker" }} · Score ${activeGame.score}"
                    }
                    RoomGameType.TRUTH_DARE -> {
                        val modeTag = when (activeGame.subMode.lowercase()) {
                            "truth" -> "Truth"
                            "dare" -> "Dare"
                            else -> "Choosing"
                        }
                        "${activeGame.targetUserName.ifBlank { "Speaker" }} · $modeTag"
                    }
                    RoomGameType.DEBATE -> {
                        activeGame.promptCategory.ifBlank { "Topic #${activeGame.roundNumber}" }
                    }
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaTextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (gameType == RoomGameType.RAPID_FIRE && activeGame.timerEndsAtEpochMs > 0L) {
                    Surface(
                        color = if (remainingSec <= 5L) VdaaError.copy(alpha = 0.2f) else VdaaSurfaceElevated,
                        shape = VdaaCorners.pill
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Time left",
                                tint = if (remainingSec <= 5L) VdaaError else VdaaGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = if (remainingSec > 0L) "${remainingSec}s" else "Time up",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 12.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (remainingSec <= 5L) VdaaError else VdaaGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Local Minimize button (available to every user so anyone can collapse for chat space)
                IconButton(
                    onClick = onToggleMinimized,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("room_game_minimize_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandLess,
                        contentDescription = "Minimize game card",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Close button (Host / Owner / Room Admin / Seat #1 / Safety Admin)
                if (canManageGames) {
                    IconButton(
                        onClick = onCloseGame,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("room_game_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close room game",
                            tint = VdaaTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Middle: Crisp prompt text (2-3 lines max)
            val displayPrompt = activeGame.promptText.ifBlank {
                when (gameType) {
                    RoomGameType.TRUTH_DARE -> "${activeGame.targetUserName.ifBlank { "Speaker" }}, truth or dare?"
                    else -> "Loading the question…"
                }
            }
            Text(
                text = displayPrompt,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 18.sp
                ),
                color = VdaaTextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("room_game_prompt_text")
            )

            // Bottom Action Row (mode-specific)
            when (gameType) {
                RoomGameType.RAPID_FIRE -> {
                    if (canManageGames) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onRapidFireScoreNext(false) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = VdaaCorners.pill,
                                colors = ButtonDefaults.buttonColors(containerColor = VdaaSurfaceHighest, contentColor = VdaaTextPrimary),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(44.dp)
                                    .testTag("game_rapid_skip_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = null,
                                    tint = VdaaTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Skip",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VdaaTextPrimary,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = { onRapidFireScoreNext(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VdaaAccent,
                                    contentColor = VdaaOnAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = VdaaCorners.pill,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(44.dp)
                                    .testTag("game_rapid_answered_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Correct +1",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = onRapidFireSpinNextSeat,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = VdaaCorners.pill,
                                colors = ButtonDefaults.buttonColors(containerColor = VdaaSurfaceHighest, contentColor = VdaaTextPrimary),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(44.dp)
                                    .testTag("game_rapid_spin_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = null,
                                    tint = VdaaTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Next",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Answer before the time runs out",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = VdaaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                RoomGameType.TRUTH_DARE -> {
                    val canChooseMode = canManageGames || isTargetUser
                    if (canChooseMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onTruthDareChoose("truth") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VdaaAccent,
                                    contentColor = VdaaOnAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = VdaaCorners.pill,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("game_td_truth_btn")
                            ) {
                                Text(
                                    text = "Truth",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = { onTruthDareChoose("dare") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VdaaAccent,
                                    contentColor = VdaaOnAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = VdaaCorners.pill,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("game_td_dare_btn")
                            ) {
                                Text(
                                    text = "Dare",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = { onTruthDareChoose("surprise") },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                shape = VdaaCorners.pill,
                                colors = ButtonDefaults.buttonColors(containerColor = VdaaSurfaceHighest, contentColor = VdaaTextPrimary),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(44.dp)
                                    .testTag("game_td_surprise_btn")
                            ) {
                                Text(
                                    text = "Surprise",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            if (canManageGames) {
                                Button(
                                    onClick = onTruthDareSpinMic,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    shape = VdaaCorners.pill,
                                    colors = ButtonDefaults.buttonColors(containerColor = VdaaSurfaceHighest, contentColor = VdaaTextPrimary),
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("game_td_spin_mic_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Casino,
                                        contentDescription = "Spin next speaker",
                                        tint = VdaaTextPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Listening to ${activeGame.targetUserName.ifBlank { "speaker" }}'s voice turn · Drop reactions in chat!",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = VdaaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                RoomGameType.DEBATE -> {
                    val (votesA, votesB) = room.debateVoteCounts()
                    val totalVotes = votesA + votesB
                    val pctA = if (totalVotes > 0) (votesA * 100f / totalVotes).roundToInt() else 50
                    val pctB = if (totalVotes > 0) (100 - pctA) else 50
                    val myVote = room.myDebateVote(currentUserId)
                    val animatedRatioA by animateFloatAsState(
                        targetValue = if (totalVotes > 0) (votesA.toFloat() / totalVotes.toFloat()).coerceIn(0.15f, 0.85f) else 0.5f,
                        animationSpec = tween(280),
                        label = "debate_vote_ratio"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        // Live animated split bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(VdaaCorners.pill)
                                .background(VdaaAccent.copy(alpha = 0.65f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedRatioA)
                                    .background(VdaaTeal)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val labelA = activeGame.optionA.ifBlank { "Side A" }
                            val labelB = activeGame.optionB.ifBlank { "Side B" }
                            Button(
                                onClick = { onDebateVote("A") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = VdaaCorners.pill,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (myVote == "A") VdaaTeal.copy(alpha = 0.22f) else VdaaSurfaceHighest
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("game_debate_vote_a_btn")
                            ) {
                                Text(
                                    text = "$labelA · $pctA% ($votesA)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                    color = if (myVote == "A") VdaaTeal else VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { onDebateVote("B") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = VdaaCorners.pill,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (myVote == "B") VdaaAccent.copy(alpha = 0.22f) else VdaaSurfaceHighest
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("game_debate_vote_b_btn")
                            ) {
                                Text(
                                    text = "$labelB · $pctB% ($votesB)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                    color = if (myVote == "B") VdaaAccent else VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (canManageGames) {
                                IconButton(
                                    onClick = onDebateNextTopic,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("game_debate_next_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "Next debate topic",
                                        tint = VdaaGold,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pick a game for everyone in the room, opened from the Games button. */
@Composable
fun RoomGamesPickerSheet(
    occupiedSeats: List<RoomSeat>,
    canManageGames: Boolean,
    hasActiveGame: Boolean,
    onStartRapidFire: (targetSeat: RoomSeat?, durationSec: Long) -> Unit,
    onStartTruthDare: (targetSeat: RoomSeat?) -> Unit,
    onStartDebate: () -> Unit,
    onCloseActiveGame: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSeatId by remember { mutableStateOf<String?>(null) } // null picks a random speaker
    var rapidFireDurationSec by remember { mutableLongStateOf(30L) }

    val selectedSeat = remember(selectedSeatId, occupiedSeats) {
        occupiedSeats.firstOrNull { it.occupantId == selectedSeatId }
    }

    VdaaBottomSheet(onDismiss = onDismiss, testTag = "room_games_picker_sheet") {
        Column {
            Text("Play a game", style = MaterialTheme.typography.headlineSmall, color = VdaaTextPrimary)
            Text(
                text = "Hindi and English questions, new every day",
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary
            )
        }
        if (!canManageGames) {
            VdaaNotice(
                text = "Only the host, an admin or the person on seat 1 can start a game. Everyone can vote in debates.",
                icon = Icons.Rounded.Info,
                tint = VdaaTextSecondary,
                container = VdaaSurfaceElevated
            )
            return@VdaaBottomSheet
        }
        if (occupiedSeats.isNotEmpty()) {
            Text("Who plays first?", style = MaterialTheme.typography.titleSmall, color = VdaaTextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    VdaaChoiceChip(
                        label = "Anyone",
                        selected = selectedSeatId == null,
                        onClick = { selectedSeatId = null },
                        icon = Icons.Rounded.Shuffle,
                        testTag = "game_picker_random_seat_chip"
                    )
                }
                items(occupiedSeats, key = { it.occupantId }) { seat ->
                    VdaaChoiceChip(
                        label = seat.occupantName,
                        selected = selectedSeatId == seat.occupantId,
                        onClick = { selectedSeatId = seat.occupantId },
                        testTag = "game_picker_seat_${seat.seatNumber}"
                    )
                }
            }
        }
        GameModePickerCard(
            icon = Icons.Rounded.Bolt,
            title = "Rapid fire",
            subtitle = "Quick questions against the clock",
            testTag = "start_rapid_fire_btn",
            extraContent = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf(30L, 60L).forEach { seconds ->
                        val selected = rapidFireDurationSec == seconds
                        Surface(
                            selected = selected,
                            onClick = { rapidFireDurationSec = seconds },
                            color = if (selected) VdaaAccentContainer else VdaaSurfaceHighest,
                            shape = VdaaCorners.pill
                        ) {
                            Text(
                                text = "$seconds sec",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) VdaaAccent else VdaaTextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            onStart = {
                onStartRapidFire(selectedSeat, rapidFireDurationSec)
                onDismiss()
            }
        )
        GameModePickerCard(
            icon = Icons.Rounded.TheaterComedy,
            title = "Truth or dare",
            subtitle = "Dares you can do with just your voice",
            testTag = "start_truth_dare_btn",
            onStart = {
                onStartTruthDare(selectedSeat)
                onDismiss()
            }
        )
        GameModePickerCard(
            icon = Icons.Rounded.Balance,
            title = "Debate",
            subtitle = "Pick a side. The whole room votes live",
            testTag = "start_debate_btn",
            onStart = {
                onStartDebate()
                onDismiss()
            }
        )
        if (hasActiveGame) {
            VdaaTonalButton(
                text = "End current game",
                onClick = {
                    onCloseActiveGame()
                    onDismiss()
                },
                danger = true,
                modifier = Modifier.fillMaxWidth(),
                testTag = "game_picker_end_current_btn"
            )
        }
    }
}

@Composable
private fun GameModePickerCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    extraContent: (@Composable () -> Unit)? = null,
    onStart: () -> Unit
) {
    Surface(
        onClick = onStart,
        color = VdaaSurfaceElevated,
        shape = VdaaCorners.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(color = VdaaSurfaceHighest, shape = VdaaCorners.medium, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = VdaaTextPrimary, modifier = Modifier.size(24.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VdaaTextSecondary)
                extraContent?.invoke()
            }
            Surface(color = VdaaAccent, shape = VdaaCorners.pill) {
                Text(
                    text = "Play",
                    style = MaterialTheme.typography.labelLarge,
                    color = VdaaOnAccent,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }
}
