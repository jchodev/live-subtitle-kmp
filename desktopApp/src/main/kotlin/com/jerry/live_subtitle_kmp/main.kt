package com.jerry.live_subtitle_kmp

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")

fun main() = application {
    val audio = HelperAudioCapture()
    Window(
        onCloseRequest = ::exitApplication,
        title = "LiveSubtitle",
    ) {
        App(audio, now = { LocalTime.now().format(clock) })
    }
}
