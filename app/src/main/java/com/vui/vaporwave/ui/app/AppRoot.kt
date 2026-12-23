package com.vui.vaporwave.ui.app

import android.view.Window
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.theme.VaporwaveTheme
import com.vui.vaporwave.ui.screens.SplashScreen
import com.vui.vaporwave.ui.state.ThemeSettings

/**
 * The theme and the once-per-process splash around [MainApp]. [window] is the activity's, used to
 * keep the system bar icons legible against whichever background the theme resolves to.
 */
@Composable
fun AppRoot(
    theme: ThemeSettings,
    window: Window,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val choices by theme.choices.collectAsStateWithLifecycle()
    val themeMode by theme.themeMode.collectAsStateWithLifecycle()
    val useOledBlack by theme.useOledBlack.collectAsStateWithLifecycle()
    val effectiveDarkTheme = themeMode.isEffectivelyDark()

    // enableEdgeToEdge() only decides status/nav bar icon appearance once, from whatever
    // the system was in at that instant -- it's never re-evaluated on its own when the
    // in-app ThemeMode toggle changes effectiveDarkTheme, since that doesn't recreate the
    // Activity. Re-applying it here on every change keeps the bar icons legible against
    // whichever background color just took over. A SideEffect rather than a LaunchedEffect, so it
    // is applied before the first frame is drawn instead of after it.
    val view = LocalView.current
    SideEffect {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !effectiveDarkTheme
        controller.isAppearanceLightNavigationBars = !effectiveDarkTheme
    }

    VaporwaveTheme(
        darkTheme = effectiveDarkTheme,
        useVaporwaveTheme = choices.useVaporwaveTheme,
        useDynamicColor = choices.useMaterialYou,
        useOledBlack = useOledBlack,
        customColor = choices.customTheme.colorFor(effectiveDarkTheme),
    ) {
        // Fills the whole window with the theme's background first, so both the
        // reachability pull's reveal gap and any pre-composition frame show the
        // correct color instead of the raw (white) window background.
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            // Shown each time the activity starts fresh: not on rotation (MainActivity's configChanges
            // keeps onCreate from re-running for that) and not when resuming from recents, but again
            // after leaving with Back and reopening, even if the process was kept. The setting was
            // read from disk when ThemeSettings was built, so it is already right on this first composition.
            var showSplash by remember { mutableStateOf(!theme.skipSplashScreen.value) }
            // The app starts composing underneath as soon as the splash has finished tracing its
            // word, so its heavy first composition lands while the tube is flickering on rather
            // than in the middle of the fade out.
            var mountApp by remember { mutableStateOf(!showSplash) }

            Box(modifier = Modifier.fillMaxSize()) {
                if (mountApp) {
                    // Disables the stretch overscroll effect for every scrollable in the app,
                    // applied once here since every scrollable reads this same CompositionLocal.
                    CompositionLocalProvider(LocalOverscrollFactory provides null) {
                        content()
                    }
                }
                AnimatedVisibility(
                    visible = showSplash,
                    // A longer eased fade reads as a deliberate transition; the default is an abrupt cut.
                    exit = fadeOut(tween(durationMillis = 350, easing = FastOutSlowInEasing)),
                ) {
                    SplashScreen(
                        backgroundColor = MaterialTheme.colorScheme.background,
                        isDark = effectiveDarkTheme,
                        onTraceFinish = { mountApp = true },
                        onFinish = { showSplash = false },
                        // Swallows touches so nothing underneath reacts while the splash covers it.
                        modifier = Modifier.pointerInput(Unit) {},
                    )
                }
            }
        }
    }
}
