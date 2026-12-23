package com.vui.vaporwave

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.media.audiofx.AudioEffect
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import androidx.core.view.WindowCompat
import com.vui.vaporwave.data.takeReadAccess
import com.vui.vaporwave.model.ThemeMode
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.app.AppRoot
import com.vui.vaporwave.ui.app.MainApp

class MainActivity : ComponentActivity() {
    private val viewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Overrides the static windowBackground from themes.xml/values-night -- that XML-only
        // approach can only react to the system's own day/night state (it's painted before any
        // app code runs at all), so it has no way to reflect the app's own in-app ThemeMode
        // (System/Light/Dark) setting or OLED black when those disagree with the system. This
        // runs as early as possible in onCreate, before setContent, so it takes effect before the
        // window's first frame is actually presented -- replacing that static guess with the
        // real computed color the moment enough app code has run to know it (a synchronous prefs
        // read, not the ViewModel's usual async settings load).
        applyLaunchWindowBackground()

        enableEdgeToEdge()
        // The manifest already declares adjustNothing, but some OEM skins (observed on a Vivo
        // running Android 16) ignore that declaration and pan/resize the window on their own when
        // the IME opens -- which then stacks with our own imePadding() reservations in the search
        // card, pushing content up twice. Setting it again here forces the real window flag.
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)

        // An external file is opened once: a restored activity still carries the intent that started it.
        if (savedInstanceState == null) handleIncomingIntent(intent)

        setContent {
            AppRoot(
                theme = viewModel.theme,
                onDarkThemeChange = ::applySystemBarAppearance,
            ) {
                MainApp(viewModel = viewModel, onOpenSystemEqualizer = ::openSystemEqualizer)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // uiMode is handled here rather than by recreating the activity, so the day/night
        // background has to follow the system setting by hand.
        applyLaunchWindowBackground()
    }

    private fun applySystemBarAppearance(isDarkTheme: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDarkTheme
        controller.isAppearanceLightNavigationBars = !isDarkTheme
    }

    private fun applyLaunchWindowBackground() {
        window.setBackgroundDrawable(computeLaunchWindowBackgroundColor().toDrawable())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    /**
     * Colors matched to VaporwaveLightColorScheme/VaporwaveDarkColorScheme's own `background`
     * value (LightSurface #FCF7FD, VaporVoid #0B0813) and to the OLED override's `background`
     * (pure black -- see Theme.kt's `useOledBlack && darkTheme` branch), rather than any theme
     * token -- Compose's own theme isn't constructed yet this early, so these have to be plain
     * hardcoded literals matching what it will resolve to.
     */
    private fun computeLaunchWindowBackgroundColor(): Int {
        val themeMode = viewModel.theme.themeMode.value
        val systemInDarkTheme =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val effectiveDarkTheme =
            when (themeMode) {
                ThemeMode.SYSTEM -> systemInDarkTheme
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
        return when {
            effectiveDarkTheme && viewModel.theme.useOledBlack.value -> Color.BLACK
            effectiveDarkTheme -> "#FF0B0813".toColorInt()
            else -> "#FFFCF7FD".toColorInt()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                contentResolver.takeReadAccess(uri)
                viewModel.openAndPlayUri(uri)
            }
        }
    }

    // Hands off to whichever system equalizer app the device ships (Settings > Sound on stock
    // Android, or the OEM's own Sound/MusicFX app) rather than building one in-app -- this app
    // has no audio effects engine of its own to drive one. Not every device has one installed at
    // all (stock AOSP emulators, some budget OEMs), so this must fail quietly with a Toast rather
    // than crash on ActivityNotFoundException.
    private fun openSystemEqualizer() {
        val intent =
            Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No equalizer app found on this device", Toast.LENGTH_SHORT).show()
        }
    }
}
