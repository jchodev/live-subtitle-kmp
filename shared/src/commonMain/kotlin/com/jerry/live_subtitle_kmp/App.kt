package com.jerry.live_subtitle_kmp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.log10
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SILENCE = 0.0001f
private const val SILENT_TICKS_BEFORE_HINT = 50 // the helper reports 10 times a second

/** Step 3: live English subtitles with Ollama translation. [now] gives the time shown beside each sentence. */
@Composable
fun App(audio: AudioCapture, translator: Translator, now: () -> String) {
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("撳 Start，然後播一段英文 YouTube") }
    var level by remember { mutableStateOf(0f) }
    var silentTicks by remember { mutableStateOf(0) }
    var transcript by remember { mutableStateOf(Transcript()) }

    var models by remember { mutableStateOf(emptyList<String>()) }
    var model by remember { mutableStateOf<String?>(null) }
    var variant by remember { mutableStateOf(ChineseVariant.Traditional) }
    var interval by remember { mutableStateOf(UpdateInterval.Auto) }
    var display by remember { mutableStateOf(DisplayMode.Both) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun loadModels() {
        try {
            models = translator.models()
            if (model !in models) model = models.firstOrNull()
            problem = if (models.isEmpty()) "Ollama 冇任何 model，請先 ollama pull 一個" else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = "連唔到 Ollama，開咗未？開咗就撳「重新整理」"
        }
    }

    LaunchedEffect(Unit) { loadModels() }

    // Translates one thing at a time, so a slow model never piles up requests.
    LaunchedEffect(model, variant, interval, display) {
        val chosen = model ?: return@LaunchedEffect
        if (display == DisplayMode.Original) return@LaunchedEffect
        var lastDraft: TimeMark? = null
        while (true) {
            val due = lastDraft.let { it == null || it.elapsedNow().inWholeMilliseconds >= interval.minGapMs }
            val job = nextTranslation(transcript, due)
            if (job == null) {
                delay(100)
                continue
            }
            if (job.isDraft) lastDraft = TimeSource.Monotonic.markNow()
            val result = try {
                translator.translate(job.text, variant, chosen).also { problem = null }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = "翻譯失敗：${e.message ?: e.toString()}"
                null
            }
            transcript = transcript.translated(job.lineId, job.text, result)
        }
    }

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
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Ollama")
                    ModelPicker(models, model) { model = it }
                    TextButton(onClick = { scope.launch { loadModels() } }) { Text("重新整理") }
                }
                Choices("翻譯成", ChineseVariant.entries, variant, { it.label }) { variant = it }
                Choices("中文更新", UpdateInterval.entries, interval, { it.label }) { interval = it }
                Choices("顯示", DisplayMode.entries, display, { it.label }) { display = it }
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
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
                Subtitles(transcript, display, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun ModelPicker(models: List<String>, selected: String?, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, enabled = models.isNotEmpty()) {
            Text(selected ?: "冇 model")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            models.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        onSelect(name)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun <T> Choices(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title)
        options.forEach { option ->
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
        }
    }
}

@Composable
private fun Subtitles(transcript: Transcript, display: DisplayMode, modifier: Modifier) {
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
            val color = if (unfinished) Color.Gray else Color.Unspecified
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(line.time, color = Color.Gray)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (display != DisplayMode.Translation) Text(line.text, fontSize = 18.sp, color = color)
                    if (display != DisplayMode.Original) {
                        Text(line.translation.ifEmpty { "…" }, fontSize = 20.sp, color = color)
                    }
                }
            }
            HorizontalDivider()
        }
    }
}

/** Maps -60 dB..0 dB to 0..1. */
private fun meter(rms: Float): Float =
    if (rms <= 0f) 0f else ((20f * log10(rms) + 60f) / 60f).coerceIn(0f, 1f)
