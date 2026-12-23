package com.vui.vaporwave.ui.screens.search

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/** The search bar row: a back button and the text field, which asks for a docked (not fullscreen) keyboard. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun SearchHeader(
    query: String,
    placeholder: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    val field = rememberSearchField(query, onQueryChange)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = {
            keyboardController?.hide()
            onBack()
        }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Close search",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }

        // Landscape keyboards default to a fullscreen "extract" mode that covers the whole
        // window, mini player included -- ask for the normal docked one instead.
        InterceptPlatformTextInput(interceptor = NoExtractUiInterceptor) {
            TextField(
                value = field.value,
                onValueChange = field::change,
                placeholder = { Text(placeholder) },
                singleLine = true,
                colors = searchFieldColors(),
                keyboardOptions =
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Search,
                    ),
                keyboardActions =
                    KeyboardActions(
                        onSearch = { keyboardController?.hide() },
                    ),
                trailingIcon = {
                    if (field.value.text.isNotEmpty()) {
                        IconButton(onClick = { field.change(TextFieldValue("")) }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear query")
                        }
                    }
                },
                modifier =
                    Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
            )
        }
    }
}

@Composable
private fun searchFieldColors() =
    TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )

/**
 * The text lives here and is pushed up, rather than being read back from the view model: that value arrives a frame
 * late, and a field fed from it drops or reorders characters typed quickly. A query that changes from outside
 * (clear, a recent search) replaces the text; the echo of what was typed here, which can arrive after later
 * keystrokes, does not.
 */
@Stable
private class SearchField(
    query: String,
    private val onQueryChange: State<(String) -> Unit>,
) {
    private val sent = ArrayDeque<String>()
    var value by mutableStateOf(TextFieldValue(query, TextRange(query.length)))
        private set

    fun change(changed: TextFieldValue) {
        val textChanged = changed.text != value.text
        value = changed
        if (textChanged) {
            sent.addLast(changed.text)
            onQueryChange.value(changed.text)
        }
    }

    fun receive(query: String) {
        val echoed = sent.indexOf(query)
        if (echoed >= 0) {
            repeat(echoed + 1) { sent.removeFirst() }
        } else {
            sent.clear()
            if (value.text != query) value = TextFieldValue(query, TextRange(query.length))
        }
    }
}

@Composable
private fun rememberSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
): SearchField {
    val latestOnQueryChange = rememberUpdatedState(onQueryChange)
    val field = remember { SearchField(query, latestOnQueryChange) }
    LaunchedEffect(query) { field.receive(query) }
    return field
}
