package com.vui.vaporwave.ui.state

import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.CustomThemeSettings
import com.vui.vaporwave.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Appearance and start-up settings, with their persistence. */
class ThemeSettings(private val scope: CoroutineScope, private val repository: MusicRepository) {
    // Seeded synchronously from disk right here, not via loadPersistedState()'s usual async
    // load -- MainActivity reads these two (through VaporwaveTheme) on its very first
    // composition, which happens before that async load would otherwise have resolved. Without
    // a synchronous seed, that first frame briefly rendered whatever hardcoded default was
    // written here regardless of what the user actually had saved -- a flash of the wrong theme
    // (dark + Neon) right at launch.
    private val _useVaporwaveTheme = MutableStateFlow(repository.theme.useVaporwaveThemeSync())

    val useVaporwaveTheme: StateFlow<Boolean> = _useVaporwaveTheme.asStateFlow()

    private val _themeMode = MutableStateFlow(repository.theme.themeModeSync())

    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _useMaterialYou = MutableStateFlow(false)

    val useMaterialYou: StateFlow<Boolean> = _useMaterialYou.asStateFlow()

    private val _useOledBlack = MutableStateFlow(false)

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

    // Tints Now Playing with the playing song's artwork colour. On until the saved value loads.
    private val _useArtworkColors = MutableStateFlow(true)

    val useArtworkColors: StateFlow<Boolean> = _useArtworkColors.asStateFlow()

    private val _skipSplashScreen = MutableStateFlow(false)

    val skipSplashScreen: StateFlow<Boolean> = _skipSplashScreen.asStateFlow()

    fun setUseVaporwaveTheme(useVaporwave: Boolean) {
        _useVaporwaveTheme.value = useVaporwave
        scope.launch { repository.theme.saveUseVaporwaveTheme(useVaporwave) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        scope.launch { repository.theme.saveThemeMode(mode) }
    }

    fun setUseMaterialYou(enabled: Boolean) {
        _useMaterialYou.value = enabled
        scope.launch { repository.theme.saveUseMaterialYou(enabled) }
    }

    fun saveCustomTheme(settings: CustomThemeSettings) {
        _customTheme.value = settings
        repository.theme.saveCustomTheme(settings)
        val recents = (listOfNotNull(settings.lightColor, settings.darkColor) + _recentColors.value)
            .distinct()
            .take(9)
        _recentColors.value = recents
        repository.theme.saveRecentColors(recents)
    }

    /**
     * Called whenever it might matter: [active] is whether the situation the note describes holds
     * right now, [onSettings] whether the Settings page is the one on screen. The first time per
     * visit that both are true it counts as a showing (two in total, ever); leaving Settings ends the
     * visit.
     */
    fun updateArtworkColorsNote(active: Boolean, onSettings: Boolean) {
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
                repository.theme.saveArtworkNoteShows(shown + 1)
                _artworkColorsNoteVisible.value = true
            }
        }
    }

    fun dismissArtworkColorsNote() {
        _artworkColorsNoteVisible.value = false
    }

    fun setUseArtworkColors(enabled: Boolean) {
        _useArtworkColors.value = enabled
        scope.launch { repository.theme.saveUseArtworkColors(enabled) }
    }

    fun setUseOledBlack(enabled: Boolean) {
        _useOledBlack.value = enabled
        scope.launch { repository.theme.saveUseOledBlack(enabled) }
    }

    fun setSkipSplashScreen(enabled: Boolean) {
        _skipSplashScreen.value = enabled
        scope.launch { repository.theme.saveSkipSplashScreen(enabled) }
    }

    /** See MusicRepository.skipSplashScreenSync's doc -- needed before MainActivity's first frame. */
    fun skipSplashScreenSync(): Boolean = repository.theme.skipSplashScreenSync()

    /** See MusicRepository.themeModeSync's doc -- used to compute the launch window background. */
    fun themeModeSync(): ThemeMode = repository.theme.themeModeSync()

    /** See MusicRepository.useOledBlackSync's doc -- used to compute the launch window background. */
    fun useOledBlackSync(): Boolean = repository.theme.useOledBlackSync()

    /** Loads the settings that are not read synchronously at construction (see the seeds above). */
    suspend fun loadPersisted() {
        // useVaporwaveTheme/themeMode are NOT re-read here -- both StateFlows are already seeded
        // synchronously from the same prefs at construction time, so re-reading would just be a
        // redundant duplicate load.
        _useMaterialYou.value = repository.theme.loadUseMaterialYou()
        _useOledBlack.value = repository.theme.loadUseOledBlack()
        _useArtworkColors.value = repository.theme.loadUseArtworkColors()
        _skipSplashScreen.value = repository.theme.loadSkipSplashScreen()
    }
}
