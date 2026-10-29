package com.vui.vaporwave.ui.screens.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The colour and start-up switches in the Appearance card. */
@Composable
internal fun AppearanceToggles(
    useVaporwaveTheme: Boolean,
    onToggleVaporwaveTheme: (Boolean) -> Unit,
    useMaterialYou: Boolean,
    onToggleMaterialYou: (Boolean) -> Unit,
    useOledBlack: Boolean,
    onToggleOledBlack: (Boolean) -> Unit,
    useArtworkColors: Boolean,
    onToggleArtworkColors: (Boolean) -> Unit,
    customThemeColor: Int?,
    otherModeHasCustomColor: Boolean,
    onOpenColourPicker: () -> Unit,
    artworkColorsNoteVisible: Boolean,
    onDismissArtworkColorsNote: () -> Unit,
    skipSplashScreen: Boolean,
    onToggleSkipSplashScreen: (Boolean) -> Unit,
    isEffectivelyDark: Boolean
) {
    val materialYouAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    // Theme -- opens the colour picker. Dimmed and inert while Neon Theme or Material You is on,
    // since either one supplies its own palette that would override the colour.
    val customThemeLocked = useVaporwaveTheme || (materialYouAvailable && useMaterialYou)
    SettingRow(
        icon = Icons.Default.ColorLens,
        iconTint = if (customThemeLocked) muted else primary,
        title = "Theme",
        subtitle = "Make Vaporwave yours, and make it look how you want!",
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !customThemeLocked, onClick = onOpenColourPicker)
    ) {
        SpectrumIcon(
            selectedColor = customThemeColor?.let { Color(it) },
            otherModeSet = otherModeHasCustomColor,
            enabled = !customThemeLocked
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Neon Theme
    SettingSwitchRow(
        icon = Icons.Default.Palette,
        iconTint = primary,
        title = "Neon Theme",
        subtitle = "1980's color theme! Neon Pink.",
        checked = useVaporwaveTheme,
        onCheckedChange = onToggleVaporwaveTheme
    )

    // Material You -- hidden outright on pre-Android 12 devices, where the API this relies on
    // (dynamicDarkColorScheme/dynamicLightColorScheme) doesn't exist at all, rather than showing a
    // toggle that can never do anything on that device. Dimmed/disabled while Neon Theme is on,
    // since Neon's fixed palette overrides whatever Material You would otherwise pick.
    if (materialYouAvailable) {
        Spacer(modifier = Modifier.height(16.dp))
        SettingSwitchRow(
            icon = Icons.Default.AutoAwesome,
            iconTint = if (useVaporwaveTheme) muted else primary,
            title = "Material You",
            subtitle = if (useVaporwaveTheme) {
                "Disabled while Neon Theme is on"
            } else {
                "Using wallpaper-based dynamic colors"
            },
            checked = useMaterialYou,
            onCheckedChange = onToggleMaterialYou,
            enabled = !useVaporwaveTheme
        )
    }

    // OLED Black -- only shown while dark is actually the effective appearance, animated in/out
    // (rather than an instant if()) since ThemeMode switching or the system's day/night state
    // changing can toggle isEffectivelyDark at any time.
    AnimatedVisibility(visible = isEffectivelyDark) {
        Column {
            Spacer(modifier = Modifier.height(16.dp))
            SettingSwitchRow(
                icon = Icons.Default.Contrast,
                iconTint = primary,
                title = "OLED Theme",
                subtitle = "Pure black backgrounds to save power on OLED screens",
                checked = useOledBlack,
                onCheckedChange = onToggleOledBlack
            )
        }
    }

    // Album Art Colors -- Now Playing's glow, play button and active toggles take the playing
    // song's artwork colour. Dimmed while Neon Theme or Material You is on, since either one
    // supplies its own fixed palette and overrides it.
    val artworkColorsLocked = useVaporwaveTheme || (materialYouAvailable && useMaterialYou)
    Spacer(modifier = Modifier.height(16.dp))
    SettingSwitchRow(
        icon = Icons.Default.ColorLens,
        iconTint = if (artworkColorsLocked) muted else primary,
        title = "Album Art Colors",
        subtitle = when {
            useVaporwaveTheme -> "Disabled while Neon Theme is on"
            materialYouAvailable && useMaterialYou -> "Disabled while Material You is on"
            else -> "Tints Now Playing with colors from the song's artwork"
        },
        checked = useArtworkColors,
        onCheckedChange = onToggleArtworkColors,
        enabled = !artworkColorsLocked
    )
    AnimatedVisibility(
        visible = artworkColorsNoteVisible && !artworkColorsLocked && useArtworkColors,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Now Playing uses the song's album art colors, not your theme color. " +
                    "Turn Album Art Colors off to use your theme color there.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismissArtworkColorsNote) { Text("Got it") }
        }
    }

    // Skip Intro Animation -- always shown (unlike OLED Theme above, not tied to dark/light).
    Spacer(modifier = Modifier.height(16.dp))
    SettingSwitchRow(
        icon = Icons.Default.SkipNext,
        iconTint = primary,
        title = "Skip Intro Animation",
        subtitle = "Go straight to your library, skips the intro splash screen",
        checked = skipSplashScreen,
        onCheckedChange = onToggleSkipSplashScreen
    )
}
