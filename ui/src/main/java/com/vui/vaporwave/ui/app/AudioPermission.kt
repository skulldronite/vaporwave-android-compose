package com.vui.vaporwave.ui.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vui.vaporwave.audioPermissionFor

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
