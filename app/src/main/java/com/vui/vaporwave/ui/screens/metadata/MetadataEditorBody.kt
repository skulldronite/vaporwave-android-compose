package com.vui.vaporwave.ui.screens.metadata

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.rememberIsLandscape

private const val ARTWORK_COLUMN_WEIGHT = 0.42f
private const val FIELDS_COLUMN_WEIGHT = 0.58f

@Composable
internal fun MetadataEditorBody(
    form: MetadataFormState,
    initialArtworkUri: Uri?,
    isSaving: Boolean,
    isAlbumTarget: Boolean,
    encodingType: String?,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        // Artwork with its pencil badge, and the field list, as lambdas so portrait (one scrolling
        // list) and landscape (artwork left, fields right) share a single definition of each.
        val artworkEditor: @Composable (Dp) -> Unit = { artSize ->
            MetadataArtworkEditor(
                artSize = artSize,
                croppedArtwork = form.croppedArtwork,
                initialArtworkUri = initialArtworkUri,
                isSaving = isSaving,
                onPickImage = onPickImage,
            )
        }
        val fieldsContent: @Composable () -> Unit = {
            MetadataFieldsForm(form, isAlbumTarget, isSaving, encodingType)
        }

        if (rememberIsLandscape()) {
            LandscapeEditorLayout(artwork = { artworkEditor(220.dp) }, fields = fieldsContent)
        } else {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 32.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    artworkEditor(200.dp)
                    Spacer(modifier = Modifier.height(24.dp))
                }
                fieldsContent()
            }
        }
    }
}

@Composable
private fun LandscapeEditorLayout(
    artwork: @Composable () -> Unit,
    fields: @Composable () -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .weight(ARTWORK_COLUMN_WEIGHT)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            artwork()
        }
        Column(
            modifier =
                Modifier
                    .weight(FIELDS_COLUMN_WEIGHT)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
        ) {
            fields()
        }
    }
}
