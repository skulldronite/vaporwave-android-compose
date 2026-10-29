package com.vui.vaporwave.ui.app

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.MusicViewModel
import kotlinx.coroutines.launch

/** Entry points the screens use to start system pickers. */
@Stable
class AppLaunchers(
    val pickAudioFile: () -> Unit,
    val grantLyricsFolderAccess: () -> Unit
)

/**
 * Registers the activity-result launchers (media permissions, the audio file picker, the lyrics
 * folder grant, the metadata write-consent dialog), asks for the media permissions once, and
 * returns the entry points for the pickers.
 */
@Composable
fun rememberAppLaunchers(
    viewModel: MusicViewModel,
    takePersistableReadPermission: (Uri) -> Unit
): AppLaunchers {
    // Permissions for Android 10 (API 29) to Android 16 (API 36)
    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.any { it }
        if (granted) {
            viewModel.loadTracks()
        }
    }

    // Storage Access Framework Picker (Zero permission required)
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            takePersistableReadPermission(it)
            viewModel.openAndPlayUri(it)
        }
    }

    // One-time folder grant for reading sibling .lrc lyric files -- see LyricsRepository's
    // fetchLyrics SAF fallback for why this exists (scoped storage blocks direct/MediaStore
    // access to a non-owned, non-audio file on some devices).
    val lyricsFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let {
            takePersistableReadPermission(it)
            viewModel.lyricsState.setLyricsTreeUri(it)
        }
    }

    LaunchedEffect(Unit) {
        // Request appropriate permissions based on Android API level
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionsLauncher.launch(perms.toTypedArray())
    }

    // Launches the write-access consent dialog (createWriteRequest on API30+, or the
    // recoverable-access prompt Android hands back on API29 when a write is denied) --
    // saveMetadata() suspends until this reports back via onWriteRequestResult.
    val writeRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.metadata.onWriteRequestResult(result.resultCode == android.app.Activity.RESULT_OK)
    }
    val pendingWriteRequest by viewModel.metadata.pendingWriteRequest.collectAsStateWithLifecycle()
    LaunchedEffect(pendingWriteRequest) {
        pendingWriteRequest?.let { writeRequestLauncher.launch(it) }
    }

    return remember(filePickerLauncher, lyricsFolderLauncher) {
        AppLaunchers(
            pickAudioFile = { filePickerLauncher.launch(arrayOf("audio/*")) },
            grantLyricsFolderAccess = { lyricsFolderLauncher.launch(null) }
        )
    }
}
