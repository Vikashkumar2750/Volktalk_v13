package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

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
        RoomGameType.RAPID_FIRE -> VdaaGold
        RoomGameType.TRUTH_DARE -> VdaaAccent
        RoomGameType.DEBATE -> VdaaTeal
    }

    Surface(
        color = if (isDark) VdaaSurface.copy(alpha = 0.94f) else VdaaSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, modeAccent.copy(alpha = 0.55f)),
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
                    .height(34.dp)
                    .clickable(onClick = onToggleMinimized)
                    .padding(horizontal = 10.dp)
                    .testTag("room_game_minimized_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = gameType.badgeEmoji,
                    fontSize = 13.sp
                )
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
                        text = "⏱ ${remainingSec}s",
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
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            modeAccent.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Mode badge + Target / Round + Timer + Local Minimize + Host Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = modeAccent.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.75.dp, modeAccent.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "${gameType.badgeEmoji} ${gameType.displayName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = modeAccent,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                val subtitleText = when (gameType) {
                    RoomGameType.RAPID_FIRE -> {
                        val seatTag = if (activeGame.targetSeatNumber > 0L) "Seat #${activeGame.targetSeatNumber} " else ""
                        "${seatTag}${activeGame.targetUserName.ifBlank { "Speaker" }} · Score ${activeGame.score}"
                    }
                    RoomGameType.TRUTH_DARE -> {
                        val modeTag = when (activeGame.subMode.lowercase()) {
                            "truth" -> "TRUTH"
                            "dare" -> "DARE"
                            else -> "PICK MODE"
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
                        color = if (remainingSec <= 5L) VdaaError.copy(alpha = 0.2f) else VdaaMidnightDeep.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            0.75.dp,
                            if (remainingSec <= 5L) VdaaError else VdaaGold.copy(alpha = 0.55f)
                        )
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
                                text = if (remainingSec > 0L) "${remainingSec}s" else "TIME!",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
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
                        .size(26.dp)
                        .testTag("room_game_minimize_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandLess,
                        contentDescription = "Minimize game card",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                // Close button (Host / Owner / Room Admin / Seat #1 / Safety Admin)
                if (canManageGames) {
                    IconButton(
                        onClick = onCloseGame,
                        modifier = Modifier
                            .size(26.dp)
                            .testTag("room_game_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close room game",
                            tint = VdaaError,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Middle: Crisp prompt text (2-3 lines max)
            val displayPrompt = activeGame.promptText.ifBlank {
                when (gameType) {
                    RoomGameType.TRUTH_DARE -> "${activeGame.targetUserName.ifBlank { "Selected speaker" }}, choose Truth, Dare, or Surprise!"
                    else -> "Loading fresh daily prompt..."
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
                            OutlinedButton(
                                onClick = { onRapidFireScoreNext(false) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(32.dp)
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
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextPrimary,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = { onRapidFireScoreNext(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VdaaGreen,
                                    contentColor = VdaaMidnightDeep
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(32.dp)
                                    .testTag("game_rapid_answered_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Answered +1",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = onRapidFireSpinNextSeat,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(32.dp)
                                    .testTag("game_rapid_spin_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = null,
                                    tint = VdaaGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Next Seat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaGold,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Answer fast before the timer hits 0s! Host tracks +1 score live.",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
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
                                    containerColor = VdaaTeal,
                                    contentColor = VdaaMidnightDeep
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .testTag("game_td_truth_btn")
                            ) {
                                Text(
                                    text = "Truth",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = { onTruthDareChoose("dare") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VdaaAccent,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .testTag("game_td_dare_btn")
                            ) {
                                Text(
                                    text = "Dare",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { onTruthDareChoose("surprise") },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(32.dp)
                                    .testTag("game_td_surprise_btn")
                            ) {
                                Text(
                                    text = "🎲 Auto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaGold,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            if (canManageGames) {
                                OutlinedButton(
                                    onClick = onTruthDareSpinMic,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .height(32.dp)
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
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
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
                                .clip(RoundedCornerShape(999.dp))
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
                            OutlinedButton(
                                onClick = { onDebateVote("A") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    width = if (myVote == "A") 1.5.dp else 1.dp,
                                    color = if (myVote == "A") VdaaTeal else VdaaTeal.copy(alpha = 0.45f)
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (myVote == "A") VdaaTeal.copy(alpha = 0.22f) else Color.Transparent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .testTag("game_debate_vote_a_btn")
                            ) {
                                Text(
                                    text = "$labelA · $pctA% ($votesA)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    color = if (myVote == "A") VdaaTeal else VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onDebateVote("B") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    width = if (myVote == "B") 1.5.dp else 1.dp,
                                    color = if (myVote == "B") VdaaAccent else VdaaAccent.copy(alpha = 0.45f)
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (myVote == "B") VdaaAccent.copy(alpha = 0.22f) else Color.Transparent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .testTag("game_debate_vote_b_btn")
                            ) {
                                Text(
                                    text = "$labelB · $pctB% ($votesB)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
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

/**
 * Material 3 Games Picker Bottom Sheet opened from the single clean `🎲 Games` pill in the voice room.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedSeatId by remember { mutableStateOf<String?>(null) } // null = Spin Random Seat
    var rapidFireDurationSec by remember { mutableLongStateOf(30L) }

    val selectedSeat = remember(selectedSeatId, occupiedSeats) {
        occupiedSeats.firstOrNull { it.occupantId == selectedSeatId }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VdaaSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .padding(bottom = 16.dp)
                .testTag("room_games_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Room Social Games",
                        style = MaterialTheme.typography.titleMedium,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "360+ Hinglish & English prompts · Fresh daily deck at midnight IST",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTeal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = VdaaGold.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.45f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = VdaaGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Fresh Daily",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!canManageGames) {
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Only the Room Owner, Room Admin, or Seat #1 host can start or switch room games. Everyone can vote live in Debatable Topics!",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                // Target Speaker Selector for Rapid Fire & Truth/Dare
                if (occupiedSeats.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "SPOTLIGHT SPEAKER (FOR RAPID FIRE / TRUTH & DARE)",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedSeatId == null,
                                    onClick = { selectedSeatId = null },
                                    label = { Text("🎲 Random Seat", maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VdaaGold.copy(alpha = 0.22f),
                                        selectedLabelColor = VdaaGold
                                    ),
                                    modifier = Modifier.testTag("game_picker_random_seat_chip")
                                )
                            }
                            items(occupiedSeats, key = { it.occupantId }) { seat ->
                                FilterChip(
                                    selected = selectedSeatId == seat.occupantId,
                                    onClick = { selectedSeatId = seat.occupantId },
                                    label = {
                                        Text(
                                            text = "#${seat.seatNumber} ${seat.occupantName}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VdaaTeal.copy(alpha = 0.22f),
                                        selectedLabelColor = VdaaTeal
                                    ),
                                    modifier = Modifier.testTag("game_picker_seat_${seat.seatNumber}")
                                )
                            }
                        }
                    }
                }

                // Rapid Fire Mode Card
                GameModePickerCard(
                    emoji = "⚡",
                    title = "Rapid Fire",
                    badge = "120+ Prompts",
                    subtitle = "Fast-paced 30s/60s questions with live +1 score & speaker spotlight",
                    accentColor = VdaaGold,
                    testTag = "start_rapid_fire_btn",
                    extraContent = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(30L, 60L).forEach { sec ->
                                FilterChip(
                                    selected = rapidFireDurationSec == sec,
                                    onClick = { rapidFireDurationSec = sec },
                                    label = { Text("${sec}s", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VdaaGold.copy(alpha = 0.25f),
                                        selectedLabelColor = VdaaGold
                                    ),
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    },
                    onStart = {
                        onStartRapidFire(selectedSeat, rapidFireDurationSec)
                        onDismiss()
                    }
                )

                // Truth & Dare Mode Card
                GameModePickerCard(
                    emoji = "🎭",
                    title = "Truth & Dare",
                    badge = "120+ Voice-Safe",
                    subtitle = "Spin the mic! Target picks Truth, Dare, or Auto — 100% audio-doable dares",
                    accentColor = VdaaAccent,
                    testTag = "start_truth_dare_btn",
                    onStart = {
                        onStartTruthDare(selectedSeat)
                        onDismiss()
                    }
                )

                // Debatable Topics Mode Card
                GameModePickerCard(
                    emoji = "⚖️",
                    title = "Debatable Topics",
                    badge = "120+ Live Polls",
                    subtitle = "Hot takes & food wars with real-time 2-side voting for everyone in the room",
                    accentColor = VdaaTeal,
                    testTag = "start_debate_btn",
                    onStart = {
                        onStartDebate()
                        onDismiss()
                    }
                )

                if (hasActiveGame) {
                    OutlinedButton(
                        onClick = {
                            onCloseActiveGame()
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("game_picker_end_current_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = VdaaError,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "End Active Game",
                            color = VdaaError,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameModePickerCard(
    emoji: String,
    title: String,
    badge: String,
    subtitle: String,
    accentColor: Color,
    testTag: String,
    extraContent: (@Composable () -> Unit)? = null,
    onStart: () -> Unit
) {
    Surface(
        color = VdaaSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onStart)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = accentColor.copy(alpha = 0.18f),
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = emoji, fontSize = 18.sp)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = accentColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = VdaaTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                extraContent?.invoke()
            }
            Surface(
                color = accentColor,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Play",
                    style = MaterialTheme.typography.labelMedium,
                    color = VdaaMidnightDeep,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}
