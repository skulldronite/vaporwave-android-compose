package com.vui.vaporwave.ui.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * The permission that lets the app read the device's audio files on Android [sdkInt]. The API 33
 * constant is only returned from the branch that checks for it.
 */

internal fun audioPermissionFor(sdkInt: Int): String =
    if (isTiramisuOrLater(sdkInt)) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

/** Notifications need a runtime permission from Android 13; before that they are always allowed. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun needsNotificationPermission(sdkInt: Int): Boolean = isTiramisuOrLater(sdkInt)

/** Callers pass the device's `Build.VERSION.SDK_INT`; taking it as a parameter keeps this unit-testable. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
private fun isTiramisuOrLater(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.TIRAMISU

internal fun Context.isGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/**
 * Whether the audio permission is held, re-checked each time the app comes back to the front (it may have been changed
 * in Settings).
 */
@Composable
internal fun rememberAudioPermissionGranted(): Boolean {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.isGranted(audioPermissionFor(Build.VERSION.SDK_INT))) }
    LifecycleResumeEffect(Unit) {
        granted = context.isGranted(audioPermissionFor(Build.VERSION.SDK_INT))
        onPauseOrDispose { }
    }
    return granted
}

/** Opens this app's page in system Settings, where a permission that was refused for good can be allowed. */
internal fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
