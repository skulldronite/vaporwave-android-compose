package com.vui.vaporwave.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.ThemeMode
import com.vui.vaporwave.ui.rememberIsLandscape

private const val EQUAL_COLUMN_WEIGHT = 0.5f

/**
 * Theme, colours and start-up options. In landscape the title and theme picker take the left half
 * and the toggles the right half; in portrait they stack.
 */
@Composable
internal fun AppearanceCard(
    state: AppearanceState,
    actions: AppearanceActions,
) {
    SettingsCard {
        val isLandscape = rememberIsLandscape()
        val left: @Composable ColumnScope.() -> Unit = {
            ThemeModePicker(state.themeMode, actions.onSetThemeMode, isLandscape)
        }
        val right: @Composable ColumnScope.() -> Unit = {
            AppearanceToggles(state, actions)
        }

        if (isLandscape) {
            // Landscape: title + theme picker on the left, the toggles on the right.
            Row(modifier = Modifier.padding(16.dp)) {
                Column(modifier = Modifier.weight(EQUAL_COLUMN_WEIGHT), content = left)
                Spacer(modifier = Modifier.width(24.dp))
                Column(modifier = Modifier.weight(EQUAL_COLUMN_WEIGHT), content = right)
            }
        } else {
            Column(modifier = Modifier.padding(16.dp)) {
                left()

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(16.dp))

                right()
            }
        }
    }
}

/**
 * The card's title and the System / Light / Dark picker. Landscape gives this side half the card
 * to itself, so its text and the picker are larger to fill it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.ThemeModePicker(
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    isLandscape: Boolean,
) {
    Text(
        text = "Appearance and Personalization",
        style = if (isLandscape) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
    )

    Spacer(modifier = Modifier.height(if (isLandscape) 28.dp else 16.dp))

    // Theme mode: System / Light / Dark
    Text(
        text = "Theme",
        style =
            if (isLandscape) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.labelLarge
            },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(if (isLandscape) 12.dp else 8.dp))
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        THEME_MODE_OPTIONS.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = themeMode == mode,
                onClick = { onSetThemeMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = THEME_MODE_OPTIONS.size),
                modifier = if (isLandscape) Modifier.height(48.dp) else Modifier,
            ) {
                Text(
                    text = label,
                    style =
                        if (isLandscape) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                )
            }
        }
    }
}

private val THEME_MODE_OPTIONS =
    listOf(
        ThemeMode.SYSTEM to "System",
        ThemeMode.LIGHT to "Light",
        ThemeMode.DARK to "Dark",
    )
