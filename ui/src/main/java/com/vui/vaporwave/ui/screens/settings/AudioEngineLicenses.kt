package com.vui.vaporwave.ui.screens.settings

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Full notices travel with the APK and can be read without a network connection. */
@Composable
internal fun AudioEngineLicenses() {
    var show by remember { mutableStateOf(false) }
    TextButton(onClick = { show = true }) { Text("Open source licenses") }
    if (!show) return
    val context = LocalContext.current
    var notices by remember(context) { mutableStateOf("Loading license notices...") }
    LaunchedEffect(context) {
        notices =
            withContext(Dispatchers.IO) {
                listOf(
                    "Oboe 1.11.2" to "oboe.txt",
                    "SignalSmith Stretch 1.3.2" to "signalsmith-stretch.txt",
                    "SignalSmith Linear 0.6.6" to "signalsmith-linear.txt",
                    "miniaudio 0.11.26" to "miniaudio.txt",
                    "stb_vorbis" to "stb-vorbis.txt",
                ).joinToString("\n\n") { (name, file) ->
                    "$name\n\n" +
                        context.assets
                            .open("licenses/$file")
                            .bufferedReader()
                            .use { it.readText() }
                }
            }
    }
    AlertDialog(
        onDismissRequest = { show = false },
        title = { Text("Audio engine licenses") },
        text = {
            Text(notices, Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()))
        },
        confirmButton = { TextButton(onClick = { show = false }) { Text("Close") } },
    )
}
