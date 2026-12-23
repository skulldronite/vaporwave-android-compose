package com.vui.vaporwave.ui.app

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.vui.vaporwave.ui.MusicViewModel

/** Puts the whole app on screen. It lives here so that only the UI module needs the Compose compiler. */
fun ComponentActivity.setVaporwaveContent(
    viewModel: MusicViewModel,
    onDarkThemeChange: (Boolean) -> Unit,
    onOpenSystemEqualizer: () -> Unit,
) {
    setContent {
        AppRoot(
            theme = viewModel.theme,
            onDarkThemeChange = onDarkThemeChange,
        ) {
            MainApp(viewModel = viewModel, onOpenSystemEqualizer = onOpenSystemEqualizer)
        }
    }
}
