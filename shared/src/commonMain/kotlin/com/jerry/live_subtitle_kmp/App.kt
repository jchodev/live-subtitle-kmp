package com.jerry.live_subtitle_kmp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.log10

private const val SILENCE = 0.0001f
private const val SILENT_TICKS_BEFORE_HINT = 50 // the helper reports 10 times a second

/** Step 2: live English subtitles. [now] gives the clock time shown beside each sentence. */
@Composable
fun App(audio: AudioCapture, now: () -> String) {
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("撳 Start，然後播一段英文 YouTube") }
    var level by remember { mutableStateOf(0f) }
    var silentTicks by remember { mutableStateOf(0) }
    var transcript by remember { mutableStateOf(Transcript()) }

    fun stopped() {
        level = 0f
        transcript = transcript.stop()
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        silentTicks = 0
        status = "啟動緊…"
        audio.capture().collect { event ->
            when (event) {
                is CaptureEvent.Status -> status = event.message
                CaptureEvent.Ready -> status = "收聲中"
                is CaptureEvent.Level -> {
                    level = event.rms
                    silentTicks = if (event.rms < SILENCE) silentTicks + 1 else 0
                }
                is CaptureEvent.Partial -> transcript = transcript.partial(event.text, now())
                is CaptureEvent.Final -> transcript = transcript.final(event.text, now())
                is CaptureEvent.Failed -> status = "出錯：${event.message}"
            }
        }
        stopped()
        running = false
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(onClick = { running = true }, enabled = !running) { Text("Start") }
                    OutlinedButton(
                        onClick = {
                            running = false
                            stopped()
                            status = "已停止"
                        },
                        enabled = running,
                    ) { Text("Stop") }
                    Text(status)
                }
                LinearProgressIndicator(
                    progress = { meter(level) },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                )
                if (running && transcript.lines.isEmpty() && silentTicks >= SILENT_TICKS_BEFORE_HINT) {
                    Text(
                        "收唔到聲。確認電腦播緊嘢；如果之前撳咗唔允許，去 System Settings › " +
                            "Privacy & Security › Screen & System Audio Recording 開返 LiveSubtitle。",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Subtitles(transcript, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun Subtitles(transcript: Transcript, modifier: Modifier) {
    val list = rememberLazyListState()
    val newest = transcript.live ?: transcript.lines.firstOrNull()

    // Follow the newest sentence, unless the reader has scrolled down to older ones.
    LaunchedEffect(newest?.id) {
        if (list.firstVisibleItemIndex <= 1) list.scrollToItem(0)
    }

    val shown = listOfNotNull(transcript.live) + transcript.lines
    LazyColumn(modifier, state = list) {
        items(shown, key = { it.id }) { line ->
            val unfinished = line.id == transcript.live?.id
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(line.time, color = Color.Gray)
                Text(line.text, fontSize = 18.sp, color = if (unfinished) Color.Gray else Color.Unspecified)
            }
            HorizontalDivider()
        }
    }
}

/** Maps -60 dB..0 dB to 0..1. */
private fun meter(rms: Float): Float =
    if (rms <= 0f) 0f else ((20f * log10(rms) + 60f) / 60f).coerceIn(0f, 1f)
