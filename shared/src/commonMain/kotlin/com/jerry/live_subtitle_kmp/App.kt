package com.jerry.live_subtitle_kmp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.log10

private const val SILENCE = 0.0001f
private const val SILENT_TICKS_BEFORE_HINT = 50 // the helper reports 10 times a second

/** Step 1: only proves that system audio reaches the app. */
@Composable
fun App(audio: AudioCapture) {
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("撳 Start，然後播一段 YouTube") }
    var level by remember { mutableStateOf(0f) }
    var silentTicks by remember { mutableStateOf(0) }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        silentTicks = 0
        status = "啟動緊…"
        audio.capture().collect { event ->
            when (event) {
                CaptureEvent.Ready -> status = "收聲中"
                is CaptureEvent.Level -> {
                    level = event.rms
                    silentTicks = if (event.rms < SILENCE) silentTicks + 1 else 0
                }
                is CaptureEvent.Failed -> status = "出錯：${event.message}"
            }
        }
        running = false
        level = 0f
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("步驟 1：收聲測試", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { running = true }, enabled = !running) { Text("Start") }
                    OutlinedButton(
                        onClick = {
                            running = false
                            level = 0f
                            status = "已停止"
                        },
                        enabled = running,
                    ) { Text("Stop") }
                }
                Text(status)
                LinearProgressIndicator(
                    progress = { meter(level) },
                    modifier = Modifier.fillMaxWidth().height(16.dp),
                )
                if (running && silentTicks >= SILENT_TICKS_BEFORE_HINT) {
                    Text(
                        "收唔到聲。確認電腦播緊嘢；如果之前撳咗唔允許，去 System Settings › " +
                            "Privacy & Security › Screen & System Audio Recording 開返 LiveSubtitle。",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/** Maps -60 dB..0 dB to 0..1. */
private fun meter(rms: Float): Float =
    if (rms <= 0f) 0f else ((20f * log10(rms) + 60f) / 60f).coerceIn(0f, 1f)
