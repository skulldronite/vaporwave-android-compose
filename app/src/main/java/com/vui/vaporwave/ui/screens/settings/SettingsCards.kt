package com.vui.vaporwave.ui.screens.settings

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Re-query MediaStore for newly added audio tracks. */
@Composable
internal fun LibraryScanCard(onRescanLibrary: () -> Unit) {
    SettingsCard {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingRow(
                icon = Icons.Default.Refresh,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "Media Library Scan",
                subtitle = "Re-query MediaStore for newly added audio tracks"
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onRescanLibrary,
                modifier = Modifier.align(Alignment.End),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Rescan Now")
            }
        }
    }
}

/**
 * Lyrics Folder Access -- some devices/OEM skins (confirmed on a Samsung Android 10 device with SD
 * card storage) block reading a sibling .lrc file entirely without this one-time SAF grant; see
 * LyricsRepository.fetchLyrics for the full fallback chain.
 */
@Composable
internal fun LyricsFolderCard(hasLyricsFolderAccess: Boolean, onGrantLyricsFolderAccess: () -> Unit) {
    SettingsCard {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingRow(
                icon = Icons.Default.LibraryMusic,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "Lyrics Folder Access",
                subtitle = if (hasLyricsFolderAccess) {
                    "Granted -- synced (.lrc) lyrics can be found reliably"
                } else {
                    "Needed on some devices to find .lrc lyric files next to your music"
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onGrantLyricsFolderAccess,
                modifier = Modifier.align(Alignment.End),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (hasLyricsFolderAccess) "Change Folder" else "Grant Access")
            }
        }
    }
}

@Composable
internal fun AboutCard() {
    SettingsCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "About",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                // Read from the installed package's own manifest-declared versionName rather than
                // a hardcoded string here, so this can't quietly drift out of sync with the actual
                // build the user is running.
                val context = LocalContext.current
                val versionName = remember {
                    try {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    } catch (e: PackageManager.NameNotFoundException) {
                        null
                    }
                }
                Text(
                    text = "Version ${versionName ?: "unknown"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
