package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.model.VoiceRoom
import com.example.ui.components.RoomYouTubeStage
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaTalkTheme
import org.junit.Assert.assertEquals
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

    private fun showStage(room: VoiceRoom, canControl: Boolean) {
        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomYouTubeStage(
                    room = room,
                    canControlYouTube = canControl,
                    localMuted = false,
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
        tap("youtube_local_mute_btn")
        tap("youtube_suggest_song_btn")
        tap("youtube_more_btn")
        composeTestRule.onNodeWithTag("youtube_stop_btn").assertDoesNotExist()
        tap("youtube_boost_toggle")
        assertEquals(listOf("mute", "picker", "boost"), events)
    }

    @Test
    fun `empty stage opens the picker`() {
        showStage(VoiceRoom(id = "r1", youtubeEnabled = true), canControl = true)
        tap("youtube_open_picker_btn")
        assertEquals(listOf("picker"), events)
    }
}
