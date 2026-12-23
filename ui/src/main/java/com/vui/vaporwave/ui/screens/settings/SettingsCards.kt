package com.vui.vaporwave.ui.screens.settings

import android.content.pm.PackageManager
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Re-query MediaStore for newly added audio tracks. */
@Composable
internal fun LibraryScanCard(
    isScanning: Boolean,
    onRescanLibrary: () -> Unit,
) {
    SettingActionCard(
        icon = Icons.Default.Refresh,
        title = "Media Library Scan",
        subtitle = "Re-query MediaStore for newly added audio tracks",
        buttonLabel = if (isScanning) "Scanning..." else "Rescan Now",
        onClick = onRescanLibrary,
        buttonEnabled = !isScanning,
    )
}

/**
 * Lyrics Folder Access -- some devices/OEM skins (confirmed on a Samsung Android 10 device with SD
 * card storage) block reading a sibling .lrc file entirely without this one-time SAF grant; see
 * LyricsRepository.fetchLyrics for the full fallback chain.
 */
@Composable
internal fun LyricsFolderCard(
    hasLyricsFolderAccess: Boolean,
    onGrantLyricsFolderAccess: () -> Unit,
) {
    SettingActionCard(
        icon = Icons.Default.LibraryMusic,
        title = "Lyrics Folder Access",
        subtitle =
            if (hasLyricsFolderAccess) {
                "Granted -- synced (.lrc) lyrics can be found reliably"
            } else {
                "Needed on some devices to find .lrc lyric files next to your music"
            },
        buttonLabel = if (hasLyricsFolderAccess) "Change Folder" else "Grant Access",
        onClick = onGrantLyricsFolderAccess,
    )
}

@Composable
internal fun AboutCard() {
    // Read from the installed package's own manifest-declared versionName rather than a hardcoded
    // string here, so this can't quietly drift out of sync with the actual build the user is running.
    val context = LocalContext.current
    val versionName =
        remember(context) {
            try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            } catch (e: PackageManager.NameNotFoundException) {
                Log.d("VaporwaveSettings", "Cannot read installed package version", e)
                null
            }
        }
    SettingsCard {
        Column {
            SettingRow(
                icon = Icons.Default.Info,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "About",
                subtitle = "Version ${versionName ?: "unknown"}",
                modifier = Modifier.padding(16.dp),
            )
            AudioEngineLicenses()
        }
    }
}

/** A card with one setting line and a button under it, at the end. */
@Composable
private fun SettingActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonLabel: String,
    onClick: () -> Unit,
    buttonEnabled: Boolean = true,
) {
    SettingsCard {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingRow(icon = icon, iconTint = MaterialTheme.colorScheme.secondary, title = title, subtitle = subtitle)

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onClick,
                enabled = buttonEnabled,
                modifier = Modifier.align(Alignment.End),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(buttonLabel)
            }
        }
    }
}
