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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** The colour and start-up switches in the Appearance card. */
@Composable
internal fun ColumnScope.AppearanceToggles(
    state: AppearanceState,
    actions: AppearanceActions,
) {
    val materialYouAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    val overriddenReason = paletteOverrideReason(state, materialYouAvailable)
    val paletteOverridden = overriddenReason != null
    ThemeColourPicker(state, actions, paletteOverridden, overriddenReason)

    // Neon Theme
    SettingSwitchRow(
        icon = Icons.Default.Palette,
        iconTint = primary,
        title = "Neon Theme",
        subtitle = "1980s colour theme! Neon Pink.",
        checked = state.useVaporwaveTheme,
        onCheckedChange = actions.onToggleVaporwaveTheme,
    )

    // Material You -- hidden outright before Android 12, where the API it relies on doesn't exist.
    // Dimmed while Neon Theme is on, since Neon's fixed palette overrides it.
    if (materialYouAvailable) {
        Spacer(modifier = Modifier.height(16.dp))
        SettingSwitchRow(
            icon = Icons.Default.AutoAwesome,
            iconTint = if (state.useVaporwaveTheme) muted else primary,
            title = "Material You",
            subtitle =
                if (state.useVaporwaveTheme) {
                    "Disabled while Neon Theme is on"
                } else {
                    "Using wallpaper-based dynamic colours"
                },
            checked = state.useMaterialYou,
            onCheckedChange = actions.onToggleMaterialYou,
            enabled = !state.useVaporwaveTheme,
        )
    }

    // OLED Black -- only shown while dark is the effective appearance, animated in and out since a
    // theme mode change or the system's day/night state can toggle it at any time.
    AnimatedVisibility(visible = state.isEffectivelyDark) {
        Column {
            Spacer(modifier = Modifier.height(16.dp))
            SettingSwitchRow(
                icon = Icons.Default.Contrast,
                iconTint = primary,
                title = "OLED Theme",
                subtitle = "Pure black backgrounds to save power on OLED screens",
                checked = state.useOledBlack,
                onCheckedChange = actions.onToggleOledBlack,
            )
        }
    }

    ArtworkColourToggle(state, actions, paletteOverridden, overriddenReason)

    // Skip Intro Animation -- always shown (unlike OLED Theme, not tied to dark/light).
    Spacer(modifier = Modifier.height(16.dp))
    SettingSwitchRow(
        icon = Icons.Default.SkipNext,
        iconTint = primary,
        title = "Skip Intro Animation",
        subtitle = "Go straight to your library, skips the intro splash screen",
        checked = state.skipSplashScreen,
        onCheckedChange = actions.onToggleSkipSplashScreen,
    )
}

@Composable
private fun ColumnScope.ThemeColourPicker(
    state: AppearanceState,
    actions: AppearanceActions,
    paletteOverridden: Boolean,
    overriddenReason: String?,
) {
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // Theme -- opens the colour picker.
    SettingRow(
        icon = Icons.Default.ColorLens,
        iconTint = if (paletteOverridden) muted else primary,
        title = "Theme",
        subtitle = overriddenReason ?: "Make Vaporwave yours, and make it look how you want!",
        modifier =
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = !paletteOverridden, role = Role.Button, onClick = actions.onOpenColourPicker),
    ) {
        SpectrumIcon(
            selectedColor = state.customThemeColor?.let { Color(it) },
            otherModeSet = state.otherModeHasCustomColor,
            enabled = !paletteOverridden,
        )
    }

    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
private fun ColumnScope.ArtworkColourToggle(
    state: AppearanceState,
    actions: AppearanceActions,
    paletteOverridden: Boolean,
    overriddenReason: String?,
) {
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // Album Art Colours -- Now Playing's glow, play button and active toggles take the playing song's artwork colour.
    Spacer(modifier = Modifier.height(16.dp))
    SettingSwitchRow(
        icon = Icons.Default.ColorLens,
        iconTint = if (paletteOverridden) muted else primary,
        title = "Album Art Colours",
        subtitle = overriddenReason ?: "Tints Now Playing with colours from the song's artwork",
        checked = state.useArtworkColors,
        onCheckedChange = actions.onToggleArtworkColors,
        enabled = !paletteOverridden,
    )
    AnimatedVisibility(
        visible = state.artworkColorsNoteVisible && !paletteOverridden && state.useArtworkColors,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text =
                    "Now Playing uses the song's album art colours, not your theme colour. " +
                        "Turn Album Art Colours off to use your theme colour there.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = actions.onDismissArtworkColorsNote) { Text("Got it") }
        }
    }
}

// Neon Theme and Material You each supply a whole palette, which overrides the custom colour and the album art
// colours; those controls dim and say why.
private fun paletteOverrideReason(
    state: AppearanceState,
    materialYouAvailable: Boolean,
): String? =
    when {
        state.useVaporwaveTheme -> "Disabled while Neon Theme is on"
        materialYouAvailable && state.useMaterialYou -> "Disabled while Material You is on"
        else -> null
    }
