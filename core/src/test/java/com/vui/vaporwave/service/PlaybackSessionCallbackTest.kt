package com.vui.vaporwave.service

import androidx.media3.common.Player
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Player.Commands itself relies on Android classes that are stubs in unit tests, so these check the
// list the notification is denied, which playerCommandsFor removes from the full set.
class PlaybackSessionCallbackTest {
    @Test
    fun theNotificationIsDeniedEverythingThatReplacesOrReleasesTheQueue() {
        val denied = NOTIFICATION_DENIED_COMMANDS.toSet()

        assertTrue(Player.COMMAND_RELEASE in denied)
        assertTrue(Player.COMMAND_SET_MEDIA_ITEM in denied)
        assertTrue(Player.COMMAND_CHANGE_MEDIA_ITEMS in denied)
    }

    @Test
    fun theNotificationKeepsEveryPlaybackControl() {
        val denied = NOTIFICATION_DENIED_COMMANDS.toSet()

        listOf(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_PREPARE,
            Player.COMMAND_STOP,
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SET_REPEAT_MODE,
            Player.COMMAND_SET_SHUFFLE_MODE,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_TIMELINE,
        ).forEach { assertFalse("command $it must stay", it in denied) }
    }
}
