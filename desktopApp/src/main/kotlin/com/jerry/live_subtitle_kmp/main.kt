package com.jerry.live_subtitle_kmp

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    val audio = HelperAudioCapture()
    Window(
        onCloseRequest = ::exitApplication,
        title = "LiveSubtitle",
    ) {
        App(audio)
    }
}
