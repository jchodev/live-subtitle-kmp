package com.jerry.live_subtitle_kmp

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class SettingsTest {

    private val settings = AppSettings(
        engine = Engine.Nim,
        models = mapOf(Engine.Nim to RECOMMENDED_NIM_MODEL, Engine.Ollama to "qwen"),
        nimApiKey = "test-key",
        variant = ChineseVariant.Simplified,
        interval = UpdateInterval.Three,
        display = DisplayMode.Translation,
    )

    @Test
    fun savedSettingsComeBack() {
        val folder = kotlin.io.path.createTempDirectory().toFile()
        val store = FileSettingsStore(File(folder, "settings.json"))

        store.save(settings)
        store.save(settings) // overwriting works too

        assertEquals(settings, store.load())
        folder.deleteRecursively()
    }

    @Test
    fun clearRemovesTheFile() {
        val folder = kotlin.io.path.createTempDirectory().toFile()
        val file = File(folder, "settings.json")
        val store = FileSettingsStore(file)
        store.save(settings)

        store.clear()

        assertEquals(false, file.exists())
        assertEquals(AppSettings(), store.load())
        folder.deleteRecursively()
    }

    @Test
    fun refusesOtherJsonFiles() {
        assertFails { decodeSettings("""{"engine":"Nim"}""") }
    }
}
