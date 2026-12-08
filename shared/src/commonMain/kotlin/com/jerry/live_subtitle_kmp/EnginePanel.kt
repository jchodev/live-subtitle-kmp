package com.jerry.live_subtitle_kmp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun EnginePanel(state: EngineState, target: ChineseVariant) {
    val scope = rememberCoroutineScope()

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("AI")
        Engine.entries.forEach { engine ->
            FilterChip(
                selected = state.engine == engine,
                onClick = { state.engine = engine },
                enabled = engine != Engine.AppleFm || state.appleFmProblem == null,
                label = { Text(engine.label) },
            )
        }
    }
    state.appleFmProblem?.let { Text("Apple FM 用唔到：$it", style = MaterialTheme.typography.bodySmall) }

    if (state.engine == Engine.Nim) {
        OutlinedTextField(
            value = state.apiKey,
            onValueChange = state::changeApiKey,
            label = { Text("NVIDIA API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.width(420.dp),
        )
        Text(
            "英文字句會送去 NVIDIA。免費版有次數限制，建議「中文更新」揀 3 秒或以上。",
            style = MaterialTheme.typography.bodySmall,
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Model")
        ModelPicker(state.models, state.model, state::choose)
        TextButton(onClick = { scope.launch { state.loadModels() } }) {
            Text(if (state.engine == Engine.Nim) "載入 models" else "重新整理")
        }
        TextButton(onClick = { scope.launch { state.test(target) } }, enabled = state.model != null) { Text("Test") }
    }
    state.testResult?.let { Text(it) }
    state.problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun ModelPicker(models: List<String>, selected: String?, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    Box {
        OutlinedButton(onClick = { open = true }, enabled = models.isNotEmpty()) {
            Text(selected ?: if (models.isEmpty()) "冇 model" else "揀 model")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (models.size > 15) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("搜尋") },
                    singleLine = true,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            models.filter { it.contains(search, ignoreCase = true) }.forEach { name ->
                DropdownMenuItem(
                    text = { Text(if (name == RECOMMENDED_NIM_MODEL) "$name  ⭐ 建議" else name) },
                    onClick = {
                        onSelect(name)
                        open = false
                        search = ""
                    },
                )
            }
        }
    }
}
