package com.vui.vaporwave.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    appearance: AppearanceState,
    appearanceActions: AppearanceActions,
    hasLyricsFolderAccess: Boolean,
    onGrantLyricsFolderAccess: () -> Unit,
    isScanningLibrary: Boolean,
    onRescanLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                // Padding goes *inside* the scroll: outside it, the 16dp margin clipped scrolled
                // content short of the top and bottom edges, leaving a visible opaque strip there.
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
    ) {
        AppearanceCard(appearance, appearanceActions)

        Spacer(modifier = Modifier.height(16.dp))
        LibraryScanCard(isScanningLibrary, onRescanLibrary)

        Spacer(modifier = Modifier.height(16.dp))
        LyricsFolderCard(hasLyricsFolderAccess, onGrantLyricsFolderAccess)

        Spacer(modifier = Modifier.height(16.dp))
        AboutCard()
    }
}
