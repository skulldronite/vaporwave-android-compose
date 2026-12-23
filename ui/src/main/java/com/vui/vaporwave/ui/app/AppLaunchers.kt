package com.vui.vaporwave.ui.app

import android.Manifest
import android.app.Activity
import android.net.Uri
import android.os.Build
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.audioPermissionFor
import com.vui.vaporwave.data.takeReadAccess
import com.vui.vaporwave.needsNotificationPermission
import com.vui.vaporwave.ui.playback.LyricsState
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.state.MetadataEditing

/** Entry points the screens use to start system pickers. */
@Stable
class AppLaunchers(
    val pickAudioFile: () -> Unit,
    val grantLyricsFolderAccess: () -> Unit,
)

/**
 * Registers the activity-result launchers (the audio permission, the notification permission, the
 * audio file picker, the lyrics folder grant, the metadata write-consent dialog), asks for the
 * audio permission if it is missing, and returns the entry points for the pickers. Notifications
 * are asked for when the first song plays rather than at launch, when it is clear what they are for.
 */

@Composable
fun rememberAppLaunchers(
    playback: PlaybackStatus,
    metadata: MetadataEditing,
    lyricsState: LyricsState,
    onLoadTracks: (Boolean) -> Unit,
    onOpenAndPlayUri: (Uri) -> Unit,
): AppLaunchers {
    val loadTracks by rememberUpdatedState(onLoadTracks)
    val context = LocalContext.current
    val audioGranted = rememberAudioPermissionGranted()

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) loadTracks(false)
        }
    // The permission can also arrive from Settings; the scan is skipped when it has already run.
    LaunchedEffect(audioGranted) {
        if (audioGranted) {
            loadTracks(false)
        } else {
            permissionLauncher.launch(
                audioPermissionFor(Build.VERSION.SDK_INT),
            )
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val isPlaying by playback.isPlaying.collectAsStateWithLifecycle()
    var askedForNotifications by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isPlaying) {
        if (isPlaying && !askedForNotifications && needsNotificationPermission(Build.VERSION.SDK_INT)) {
            askedForNotifications = true
            if (!context.isGranted(Manifest.permission.POST_NOTIFICATIONS)) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val filePickerLauncher = rememberAudioFilePicker(onOpenAndPlayUri)
    val lyricsFolderLauncher = rememberLyricsFolderPicker(lyricsState)

    // Launches the write-access consent dialog (createWriteRequest on API30+, or the
    // recoverable-access prompt Android hands back on API29 when a write is denied) --
    // saveMetadata() suspends until this reports back via onWriteRequestResult.
    val writeRequestLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult(),
        ) { result ->
            metadata.onWriteRequestResult(result.resultCode == Activity.RESULT_OK)
        }
    val pendingWriteRequest by metadata.pendingWriteRequest.collectAsStateWithLifecycle()
    LaunchedEffect(pendingWriteRequest) {
        pendingWriteRequest?.let { writeRequestLauncher.launch(it) }
    }

    return remember(filePickerLauncher, lyricsFolderLauncher) {
        AppLaunchers(
            pickAudioFile = { filePickerLauncher.launch(arrayOf("audio/*")) },
            grantLyricsFolderAccess = { lyricsFolderLauncher.launch(null) },
        )
    }
}

// Storage Access Framework picker (no permission required).
@Composable
private fun rememberAudioFilePicker(onPick: (Uri) -> Unit): ManagedActivityResultLauncher<Array<String>, Uri?> {
    val context = LocalContext.current
    return rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            context.contentResolver.takeReadAccess(it)
            onPick(it)
        }
    }
}

// One-time folder grant for reading sibling .lrc lyric files -- see LyricsRepository's fetchLyrics SAF fallback
// for why this exists (scoped storage blocks direct/MediaStore access to a non-owned, non-audio file on some
// devices).
@Composable
private fun rememberLyricsFolderPicker(lyricsState: LyricsState): ManagedActivityResultLauncher<Uri?, Uri?> {
    val context = LocalContext.current
    return rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        uri?.let {
            context.contentResolver.takeReadAccess(it)
            lyricsState.setLyricsTreeUri(it)
        }
    }
}
