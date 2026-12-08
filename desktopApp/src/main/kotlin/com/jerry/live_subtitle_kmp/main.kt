package com.jerry.live_subtitle_kmp

import androidx.compose.ui.window.Window
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")
private val audio = HelperAudioCapture()
private val translator = OllamaTranslator()

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "LiveSubtitle",
        state = rememberWindowState(width = 900.dp, height = 700.dp),
    ) {
        App(audio, translator, now = { LocalTime.now().format(clock) })
    }
}
