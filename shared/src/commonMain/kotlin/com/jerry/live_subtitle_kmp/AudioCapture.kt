package com.jerry.live_subtitle_kmp

import kotlinx.coroutines.flow.Flow

sealed interface CaptureEvent {
    data object Ready : CaptureEvent
    data class Level(val rms: Float) : CaptureEvent
    data class Failed(val message: String) : CaptureEvent
}

/** Captures what the computer is playing. Collecting starts it, cancelling stops it. */
fun interface AudioCapture {
    fun capture(): Flow<CaptureEvent>
}

/** Parses one line printed by the native helper. Unknown lines give null. */
fun parseHelperLine(line: String): CaptureEvent? {
    val parts = line.trim().split(" ", limit = 2)
    val rest = parts.getOrElse(1) { "" }
    return when (parts[0]) {
        "ready" -> CaptureEvent.Ready
        "level" -> rest.substringBefore(" ").toFloatOrNull()?.let { CaptureEvent.Level(it) }
        "error" -> CaptureEvent.Failed(rest)
        else -> null
    }
}
