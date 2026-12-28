package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.model.VoiceRoom
import com.example.ui.components.RoomYouTubeStage
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class RoomYouTubeStageTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<String>()

    private var typing by mutableStateOf(false)
    private var hiddenByUser by mutableStateOf(false)

    private fun showStage(room: VoiceRoom, canControl: Boolean) {
        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomYouTubeStage(
                    room = room,
                    canControlYouTube = canControl,
                    localMuted = false,
                    compactKeyboardMode = typing,
                    collapsedToMiniBar = hiddenByUser,
                    onToggleCollapsed = { hiddenByUser = !hiddenByUser },
                    accentColor = VdaaAccent,
                    onOpenPicker = { events += "picker" },
                    onTogglePlayPause = {},
                    onRestartVideo = { events += "restart" },
                    onStopVideo = { events += "stop" },
                    onToggleLocalMute = { events += "mute" },
                    onToggleBoost = { events += "boost" },
                    queuedCount = 1,
                    onPlayNextQueued = { events += "next" }
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun tap(tag: String) {
        composeTestRule.onNodeWithTag(tag).performClick()
        composeTestRule.waitForIdle()
    }

    private val playingRoom = VoiceRoom(
        id = "r1",
        youtubeEnabled = true,
        youtubeVideoId = "dQw4w9WgXcQ",
        youtubeVideoTitle = "Song",
        youtubePlaying = true
    )

    @Test
    fun `host reaches queue volume and menu actions`() {
        showStage(playingRoom, canControl = true)
        composeTestRule.onNodeWithTag("youtube_play_pause_btn").assertIsDisplayed()
        tap("youtube_skip_next_btn")
        tap("youtube_change_video_btn")
        tap("youtube_volume_toggle_btn")
        tap("youtube_local_mute_btn")
        tap("youtube_volume_close_btn")
        tap("youtube_more_btn")
        tap("youtube_restart_btn")
        tap("youtube_more_btn")
        tap("youtube_stop_btn")
        assertEquals(listOf("next", "picker", "mute", "restart", "stop"), events)
    }

    @Test
    fun `listener can mute boost and suggest but not control playback`() {
        showStage(playingRoom, canControl = false)
        listOf("youtube_play_pause_btn", "youtube_seek_slider", "youtube_change_video_btn").forEach {
            composeTestRule.onNodeWithTag(it).assertDoesNotExist()
        }
        tap("youtube_volume_toggle_btn")
        tap("youtube_local_mute_btn")
        tap("youtube_volume_close_btn")
        tap("youtube_suggest_song_btn")
        tap("youtube_more_btn")
        composeTestRule.onNodeWithTag("youtube_stop_btn").assertDoesNotExist()
        tap("youtube_boost_toggle")
        assertEquals(listOf("mute", "picker", "boost"), events)
    }

    @Test
    fun `controls sit below the video and stay there`() {
        showStage(playingRoom, canControl = true)
        val video = composeTestRule.onNodeWithTag("room_youtube_viewport_16_9").getBoundsInRoot()
        val controls = composeTestRule.onNodeWithTag("youtube_control_row").getBoundsInRoot()
        assertTrue("Nothing may cover the YouTube player", controls.top >= video.bottom - 1.dp)

        composeTestRule.mainClock.advanceTimeBy(5_000)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("youtube_play_pause_btn").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `the player is never smaller than YouTube allows`() {
        showStage(playingRoom, canControl = true)
        assertPlayerIsBigEnough()
        typing = true
        composeTestRule.waitForIdle()
        assertPlayerIsBigEnough()
        val video = composeTestRule.onNodeWithTag("room_youtube_viewport_16_9").getBoundsInRoot()
        val controls = composeTestRule.onNodeWithTag("youtube_live_keyboard_mini_bar").getBoundsInRoot()
        assertTrue("Nothing may cover the YouTube player", controls.left >= video.right - 1.dp)
    }

    private fun assertPlayerIsBigEnough() {
        val video = composeTestRule.onNodeWithTag("room_youtube_viewport_16_9").getBoundsInRoot()
        assertTrue("Width ${video.width}", video.width >= 199.dp)
        assertTrue("Height ${video.height}", video.height >= 199.dp)
    }

    @Test
    fun `hiding the video removes the player so the song stops`() {
        showStage(playingRoom, canControl = false)
        tap("youtube_more_btn")
        tap("youtube_collapse_mini_btn")
        composeTestRule.onNodeWithTag("youtube_mini_music_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_youtube_viewport_16_9").assertDoesNotExist()
        composeTestRule.onNodeWithText("Paused for you. Tap to watch").assertIsDisplayed()

        typing = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_youtube_viewport_16_9").assertDoesNotExist()
        tap("youtube_mini_expand_btn")
        composeTestRule.onNodeWithTag("youtube_live_keyboard_mini_bar").assertIsDisplayed()
    }

    @Test
    fun `empty stage opens the picker`() {
        showStage(VoiceRoom(id = "r1", youtubeEnabled = true), canControl = true)
        tap("youtube_open_picker_btn")
        assertEquals(listOf("picker"), events)
    }
}
