package com.vui.vaporwave.ui.state

import androidx.compose.runtime.Stable
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.CustomThemeSettings
import com.vui.vaporwave.model.MAX_RECENT_COLOURS
import com.vui.vaporwave.model.ThemeChoices
import com.vui.vaporwave.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Appearance and start-up settings, with their persistence. */
@Stable
class ThemeSettings(
    scope: CoroutineScope,
    private val repository: MusicRepository,
) {
    private val writer = SerialWriter(scope)

    // Seeded synchronously from disk right here rather than loaded asynchronously: AppRoot reads
    // these on its very first composition, before an async load would have resolved. Without a
    // synchronous seed, that first frame briefly rendered a hard-coded default regardless of what
    // the user had saved -- a flash of the wrong theme (dark + Neon) right at launch.
    private val _useVaporwaveTheme = MutableStateFlow(repository.theme.useVaporwaveThemeSync())

    val useVaporwaveTheme: StateFlow<Boolean> = _useVaporwaveTheme.asStateFlow()

    private val _themeMode = MutableStateFlow(repository.theme.themeModeSync())

    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _useMaterialYou = MutableStateFlow(repository.theme.useMaterialYouSync())

    val useMaterialYou: StateFlow<Boolean> = _useMaterialYou.asStateFlow()

    private val _useOledBlack = MutableStateFlow(repository.theme.useOledBlackSync())

    val useOledBlack: StateFlow<Boolean> = _useOledBlack.asStateFlow()

    // The custom theme colour, read synchronously so the very first frame already has it (same
    // reasoning as the theme flags above), plus the last few colours used in the picker.
    private val _customTheme = MutableStateFlow(repository.theme.loadCustomTheme())

    val customTheme: StateFlow<CustomThemeSettings> = _customTheme.asStateFlow()

    private val _recentColors = MutableStateFlow(repository.theme.loadRecentColors())

    val recentColors: StateFlow<List<Int>> = _recentColors.asStateFlow()

    // The one-line note shown under Album Art Colors while a custom theme colour is active (Now
    // Playing keeps using the artwork's colours rather than the theme colour). Shown on at most two
    // visits to Settings, and only while the situation it describes is true.
    private val _artworkColorsNoteVisible = MutableStateFlow(false)

    val artworkColorsNoteVisible: StateFlow<Boolean> = _artworkColorsNoteVisible.asStateFlow()

    private var artworkNoteCountedThisVisit = false

    // Tints Now Playing with the playing song's artwork colour.
    private val _useArtworkColors = MutableStateFlow(repository.theme.useArtworkColorsSync())

    val useArtworkColors: StateFlow<Boolean> = _useArtworkColors.asStateFlow()

    private val _skipSplashScreen = MutableStateFlow(repository.theme.skipSplashScreenSync())

    val skipSplashScreen: StateFlow<Boolean> = _skipSplashScreen.asStateFlow()

    /** The choices that decide how Now Playing is coloured, as one value (see [ThemeChoices]). */
    val choices: StateFlow<ThemeChoices> =
        combine(
            _useArtworkColors,
            _useVaporwaveTheme,
            _useMaterialYou,
            _customTheme,
            ::ThemeChoices,
        ).stateIn(
            scope,
            SharingStarted.Lazily,
            ThemeChoices(_useArtworkColors.value, _useVaporwaveTheme.value, _useMaterialYou.value, _customTheme.value),
        )

    // Updates a setting on screen at once and saves it, in order with every other save.
    private fun <T> MutableStateFlow<T>.setAndSave(
        value: T,
        save: suspend (T) -> Unit,
    ) {
        this.value = value
        writer.write { save(value) }
    }

    fun setUseVaporwaveTheme(useVaporwave: Boolean) =
        _useVaporwaveTheme.setAndSave(useVaporwave, repository.theme.writes::saveUseVaporwaveTheme)

    fun setThemeMode(mode: ThemeMode) = _themeMode.setAndSave(mode, repository.theme.writes::saveThemeMode)

    fun setUseMaterialYou(enabled: Boolean) =
        _useMaterialYou.setAndSave(enabled, repository.theme.writes::saveUseMaterialYou)

    fun setUseArtworkColors(enabled: Boolean) =
        _useArtworkColors.setAndSave(enabled, repository.theme.writes::saveUseArtworkColors)

    fun setUseOledBlack(enabled: Boolean) = _useOledBlack.setAndSave(enabled, repository.theme.writes::saveUseOledBlack)

    fun setSkipSplashScreen(enabled: Boolean) =
        _skipSplashScreen.setAndSave(enabled, repository.theme.writes::saveSkipSplashScreen)

    fun saveCustomTheme(settings: CustomThemeSettings) {
        val recents =
            (listOfNotNull(settings.lightColor, settings.darkColor) + _recentColors.value)
                .distinct()
                .take(MAX_RECENT_COLOURS)
        _customTheme.value = settings
        _recentColors.value = recents
        writer.write {
            repository.theme.writes.saveCustomTheme(settings)
            repository.theme.writes.saveRecentColors(recents)
        }
    }

    /**
     * Called whenever it might matter: [active] is whether the situation the note describes holds
     * right now, [onSettings] whether the Settings page is the one on screen. The first time per
     * visit that both are true it counts as a showing (two in total, ever); leaving Settings ends the
     * visit.
     */
    fun updateArtworkColorsNote(
        active: Boolean,
        onSettings: Boolean,
    ) {
        if (!onSettings) {
            artworkNoteCountedThisVisit = false
            _artworkColorsNoteVisible.value = false
            return
        }
        if (!active) {
            _artworkColorsNoteVisible.value = false
            return
        }
        if (!artworkNoteCountedThisVisit) {
            artworkNoteCountedThisVisit = true
            val shown = repository.theme.loadArtworkNoteShows()
            if (shown < 2) {
                writer.write { repository.theme.writes.saveArtworkNoteShows(shown + 1) }
                _artworkColorsNoteVisible.value = true
            }
        }
    }

    fun dismissArtworkColorsNote() {
        _artworkColorsNoteVisible.value = false
    }
}
