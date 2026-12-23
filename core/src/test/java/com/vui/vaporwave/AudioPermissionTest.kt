package com.vui.vaporwave

import android.Manifest
import android.os.Build
import com.vui.vaporwave.audioPermissionFor
import com.vui.vaporwave.needsNotificationPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPermissionTest {
    @Test
    fun androidThirteenAndLaterAsksForTheAudioPermission() {
        assertEquals(Manifest.permission.READ_MEDIA_AUDIO, audioPermissionFor(Build.VERSION_CODES.TIRAMISU))
        assertEquals(Manifest.permission.READ_MEDIA_AUDIO, audioPermissionFor(Build.VERSION_CODES.BAKLAVA))
    }

    @Test
    fun earlierVersionsAskForStorageAccess() {
        assertEquals(Manifest.permission.READ_EXTERNAL_STORAGE, audioPermissionFor(Build.VERSION_CODES.TIRAMISU - 1))
        assertEquals(Manifest.permission.READ_EXTERNAL_STORAGE, audioPermissionFor(Build.VERSION_CODES.Q))
    }

    @Test
    fun onlyAndroidThirteenAndLaterNeedsTheNotificationPermission() {
        assertTrue(needsNotificationPermission(Build.VERSION_CODES.TIRAMISU))
        assertFalse(needsNotificationPermission(Build.VERSION_CODES.S_V2))
    }
}
