package com.vui.vaporwave.ui.app

import android.net.Uri
import android.view.Window
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.theme.VaporwaveTheme
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.screens.SplashScreen
import com.vui.vaporwave.ui.screens.SplashScreenLight

/**
 * The theme and the once-per-process splash around [MainApp]. [window] is the activity's, used to
 * keep the system bar icons legible against whichever background the theme resolves to.
 */
@Composable
fun AppRoot(
    viewModel: MusicViewModel,
    window: Window,
    takePersistableReadPermission: (Uri) -> Unit,
    onOpenSystemEqualizer: () -> Unit
) {
    val useVaporwaveTheme by viewModel.theme.useVaporwaveTheme.collectAsStateWithLifecycle()
    val themeMode by viewModel.theme.themeMode.collectAsStateWithLifecycle()
    val useMaterialYou by viewModel.theme.useMaterialYou.collectAsStateWithLifecycle()
    val useOledBlack by viewModel.theme.useOledBlack.collectAsStateWithLifecycle()
    val customTheme by viewModel.theme.customTheme.collectAsStateWithLifecycle()
    val effectiveDarkTheme = themeMode.isEffectivelyDark()

    // enableEdgeToEdge() only decides status/nav bar icon appearance once, from whatever
    // the system was in at that instant -- it's never re-evaluated on its own when the
    // in-app ThemeMode toggle changes effectiveDarkTheme, since that doesn't recreate the
    // Activity. Re-applying it here on every change keeps the bar icons legible against
    // whichever background color just took over.
    val view = LocalView.current
    LaunchedEffect(effectiveDarkTheme) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !effectiveDarkTheme
        controller.isAppearanceLightNavigationBars = !effectiveDarkTheme
    }

    VaporwaveTheme(
        darkTheme = effectiveDarkTheme,
        useVaporwaveTheme = useVaporwaveTheme,
        useDynamicColor = useMaterialYou,
        useOledBlack = useOledBlack,
        customColor = customTheme.colorFor(effectiveDarkTheme)
    ) {
        // Fills the whole window with the theme's background first, so both the
        // reachability pull's reveal gap and any pre-composition frame show the
        // correct color instead of the raw (white) window background.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            // Shown once per process (not on rotation -- MainActivity's configChanges
            // already keeps onCreate from re-running for that -- and not when just
            // resuming from recents, since onCreate isn't called then either). Seeded via
            // a synchronous prefs read (skipSplashScreenSync), not the ViewModel's usual
            // async settings load -- that load hasn't necessarily resolved yet by this
            // first composition, and this decision needs to be made before it, not after.
            var showSplash by remember { mutableStateOf(!viewModel.theme.skipSplashScreenSync()) }

            Crossfade(
                targetState = showSplash,
                // The default Crossfade spec is an untuned 300ms tween, which reads more
                // like an abrupt cut than a deliberate fade -- a bit longer with an
                // eased curve is what makes it feel like an intentional transition.
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
                label = "splash"
            ) { splashVisible ->
                if (splashVisible) {
                    if (effectiveDarkTheme) {
                        SplashScreen(
                            backgroundColor = MaterialTheme.colorScheme.background,
                            onFinished = { showSplash = false }
                        )
                    } else {
                        SplashScreenLight(
                            backgroundColor = MaterialTheme.colorScheme.background,
                            onFinished = { showSplash = false }
                        )
                    }
                } else {
                    // Disables the stretch/"jelly" overscroll effect for every scrollable
                    // in the app (all the LazyColumns, the pager, etc.) -- applied once
                    // here rather than per-list since every scrollable reads this same
                    // CompositionLocal.
                    CompositionLocalProvider(LocalOverscrollFactory provides null) {
                        MainApp(
                            viewModel = viewModel,
                            takePersistableReadPermission = takePersistableReadPermission,
                            onOpenSystemEqualizer = onOpenSystemEqualizer
                        )
                    }
                }
            }
        }
    }
}
