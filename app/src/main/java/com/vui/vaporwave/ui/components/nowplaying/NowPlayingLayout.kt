package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val LANDSCAPE_PANE_WEIGHT = 0.5f
private const val PORTRAIT_ARTWORK_WIDTH_FRACTION = 0.85f

@Composable
internal fun NowPlayingLayout(
    isLandscape: Boolean,
    headerSection: @Composable ColumnScope.() -> Unit,
    artSection: @Composable ColumnScope.(Modifier) -> Unit,
    titleSection: @Composable ColumnScope.() -> Unit,
    controlsSection: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentHeader = rememberUpdatedState(headerSection)
    val currentArtwork = rememberUpdatedState(artSection)
    val currentTitle = rememberUpdatedState(titleSection)
    val currentControls = rememberUpdatedState(controlsSection)
    val header = remember { movableContentOf<ColumnScope> { currentHeader.value(it) } }
    val artwork =
        remember {
            movableContentOf<ColumnScope, Modifier> { scope, artModifier -> currentArtwork.value(scope, artModifier) }
        }
    val title = remember { movableContentOf<ColumnScope> { currentTitle.value(it) } }
    val controls = remember { movableContentOf<ColumnScope> { currentControls.value(it) } }
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        if (isLandscape) {
            LandscapeNowPlayingLayout({ header(this) }, { artwork(this, it) }, { title(this) }, { controls(this) })
        } else {
            PortraitNowPlayingLayout({ header(this) }, { artwork(this, it) }, { title(this) }, { controls(this) })
        }
    }
}

@Composable
private fun LandscapeNowPlayingLayout(
    headerSection: @Composable ColumnScope.() -> Unit,
    artSection: @Composable ColumnScope.(Modifier) -> Unit,
    titleSection: @Composable ColumnScope.() -> Unit,
    controlsSection: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
    ) {
        // Left half: just the artwork, centred in its half of the screen.
        BoxWithConstraints(
            modifier =
                Modifier
                    .weight(LANDSCAPE_PANE_WEIGHT)
                    .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            val maxArtworkSize = maxWidth.coerceIn(1.dp, 250.dp)
            val artSize =
                (maxHeight - 48.dp).coerceIn(
                    minOf(96.dp, maxArtworkSize),
                    maxArtworkSize,
                )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                artSection(Modifier.size(artSize))
            }
        }

        Spacer(modifier = Modifier.width(24.dp))

        // Right half: header actions, title and artist, then presets, seek bar and
        // transport controls.
        Column(
            modifier =
                Modifier
                    .weight(LANDSCAPE_PANE_WEIGHT)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            headerSection()
            titleSection()
            Spacer(modifier = Modifier.height(8.dp))
            controlsSection()
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PortraitNowPlayingLayout(
    headerSection: @Composable ColumnScope.() -> Unit,
    artSection: @Composable ColumnScope.(Modifier) -> Unit,
    titleSection: @Composable ColumnScope.() -> Unit,
    controlsSection: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        headerSection()

        Spacer(modifier = Modifier.height(16.dp))

        artSection(Modifier.fillMaxWidth(PORTRAIT_ARTWORK_WIDTH_FRACTION).aspectRatio(1f))

        Spacer(modifier = Modifier.height(28.dp))

        titleSection()

        Spacer(modifier = Modifier.height(20.dp))

        controlsSection()

        Spacer(modifier = Modifier.height(10.dp))
    }
}
