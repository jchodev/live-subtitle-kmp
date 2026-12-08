package com.jerry.live_subtitle_kmp

import androidx.compose.ui.window.Window
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")
private val audio = HelperAudioCapture()
private val ollama = OllamaTranslator()
private val appleFm = AppleFmTranslator()
private val nim = NimTranslator()
private val settings = FileSettingsStore()

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "LiveSubtitle",
        state = rememberWindowState(width = 900.dp, height = 700.dp),
    ) {
        App(audio, ollama, appleFm, nim, settings, now = { LocalTime.now().format(clock) })
    }
}
