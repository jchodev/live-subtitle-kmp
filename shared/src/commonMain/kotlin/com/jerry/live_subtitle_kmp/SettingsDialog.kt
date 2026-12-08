package com.jerry.live_subtitle_kmp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** The floating settings window. Changes apply and are saved immediately. */
@Composable
fun SettingsDialog(
    engines: EngineState,
    variant: ChineseVariant,
    onVariant: (ChineseVariant) -> Unit,
    interval: UpdateInterval,
    onInterval: (UpdateInterval) -> Unit,
    display: DisplayMode,
    onDisplay: (DisplayMode) -> Unit,
    message: String?,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 2.dp, shadowElevation = 8.dp) {
            Column(
                Modifier.width(640.dp).heightIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("設定", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("完成") }
                }
                EnginePanel(engines, variant)
                Choices("翻譯成", ChineseVariant.entries, variant, { it.label }, onVariant)
                Choices("中文更新", UpdateInterval.entries, interval, { it.label }, onInterval)
                Choices("顯示", DisplayMode.entries, display, { it.label }, onDisplay)
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onImport) { Text("匯入設定") }
                    TextButton(onClick = onExport) { Text("匯出設定") }
                    TextButton(onClick = onClear) { Text("清除設定", color = MaterialTheme.colorScheme.error) }
                }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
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
