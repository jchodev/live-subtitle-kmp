package com.jerry.live_subtitle_kmp

import kotlinx.coroutines.flow.Flow

sealed interface CaptureEvent {
    data class Status(val message: String) : CaptureEvent
    data object Ready : CaptureEvent
    data class Level(val rms: Float) : CaptureEvent
    data class Partial(val text: String) : CaptureEvent
    data class Final(val text: String) : CaptureEvent
    data class Failed(val message: String) : CaptureEvent
}

/** Captures what the computer is playing and recognises it. Collecting starts it, cancelling stops it. */
fun interface AudioCapture {
    fun capture(): Flow<CaptureEvent>
}

/** Parses one line printed by the native helper. Unknown lines give null. */
fun parseHelperLine(line: String): CaptureEvent? {
    val parts = line.trim().split(" ", limit = 2)
    val rest = parts.getOrElse(1) { "" }
    return when (parts[0]) {
        "status" -> CaptureEvent.Status(rest)
        "ready" -> CaptureEvent.Ready
        "level" -> rest.toFloatOrNull()?.let { CaptureEvent.Level(it) }
        "partial" -> CaptureEvent.Partial(rest)
        "final" -> CaptureEvent.Final(rest)
        "error" -> CaptureEvent.Failed(rest)
        else -> null
    }
}
