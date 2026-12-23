package com.vui.vaporwave

import android.Manifest
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast

/**
 * The permission that lets the app read the device's audio files on Android [sdkInt]. The API 33
 * constant is only returned from the branch that checks for it.
 */

fun audioPermissionFor(sdkInt: Int): String =
    if (isTiramisuOrLater(sdkInt)) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

/** Notifications need a runtime permission from Android 13; before that they are always allowed. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
fun needsNotificationPermission(sdkInt: Int): Boolean = isTiramisuOrLater(sdkInt)

/** Callers pass the device's `Build.VERSION.SDK_INT`; taking it as a parameter keeps this unit-testable. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
private fun isTiramisuOrLater(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.TIRAMISU
