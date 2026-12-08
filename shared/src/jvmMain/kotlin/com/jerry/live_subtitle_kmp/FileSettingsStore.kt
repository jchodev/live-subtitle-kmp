package com.jerry.live_subtitle_kmp

import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private const val APP_MARKER = "LiveSubtitle"
private const val EXPORT_NAME = "livesubtitle-settings.json"

private val pretty = Json { prettyPrint = true }

fun encodeSettings(settings: AppSettings): String {
    val json = buildJsonObject {
        put("app", APP_MARKER)
        put("version", 1)
        put("engine", settings.engine.name)
        putJsonObject("models") { settings.models.forEach { (engine, model) -> put(engine.name, model) } }
        put("nimApiKey", settings.nimApiKey)
        put("variant", settings.variant.name)
        put("interval", settings.interval.name)
        put("display", settings.display.name)
    }
    return pretty.encodeToString(JsonObject.serializer(), json)
}

/** Missing or unknown values fall back to the defaults. Throws for files this app did not write. */
fun decodeSettings(text: String): AppSettings {
    val json = Json.parseToJsonElement(text).jsonObject
    require(json["app"]?.jsonPrimitive?.content == APP_MARKER) { "呢個唔係 LiveSubtitle 嘅設定檔" }

    fun string(key: String) = json[key]?.jsonPrimitive?.content
    val defaults = AppSettings()
    val models = json["models"]?.jsonObject.orEmpty()

    return AppSettings(
        engine = Engine.entries.firstOrNull { it.name == string("engine") } ?: defaults.engine,
        models = Engine.entries.mapNotNull { engine ->
            models[engine.name]?.jsonPrimitive?.content?.let { engine to it }
        }.toMap(),
        nimApiKey = string("nimApiKey").orEmpty(),
        variant = ChineseVariant.entries.firstOrNull { it.name == string("variant") } ?: defaults.variant,
        interval = UpdateInterval.entries.firstOrNull { it.name == string("interval") } ?: defaults.interval,
        display = DisplayMode.entries.firstOrNull { it.name == string("display") } ?: defaults.display,
    )
}

class FileSettingsStore(
    private val file: File = File(
        System.getProperty("user.home"),
        "Library/Application Support/LiveSubtitle/settings.json",
    ),
) : SettingsStore {

    override fun load(): AppSettings {
        if (!file.exists()) return AppSettings()
        return try {
            decodeSettings(file.readText())
        } catch (e: Exception) {
            // Keep the unreadable file so the next save does not destroy it.
            file.copyTo(File(file.path + ".bad"), overwrite = true)
            AppSettings()
        }
    }

    override fun save(settings: AppSettings) = write(file, settings)

    override fun clear() {
        // The ".bad" copy of an unreadable file can hold the key too.
        listOf(file, File(file.path + ".bad")).forEach { Files.deleteIfExists(it.toPath()) }
    }

    override fun export(settings: AppSettings): String? {
        val target = pick("匯出設定", FileDialog.SAVE) ?: return null
        write(target, settings)
        return target.path
    }

    override fun import(): AppSettings? =
        pick("匯入設定", FileDialog.LOAD)?.let { decodeSettings(it.readText()) }

    /** A temp file is readable by this user only, which matters because it holds the API key. */
    private fun write(target: File, settings: AppSettings) {
        val folder = target.absoluteFile.parentFile
        folder.mkdirs()
        val temp = Files.createTempFile(folder.toPath(), "settings", ".tmp")
        Files.writeString(temp, encodeSettings(settings))
        Files.move(temp, target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun pick(title: String, mode: Int): File? {
        val dialog = FileDialog(null as Frame?, title, mode)
        if (mode == FileDialog.SAVE) dialog.file = EXPORT_NAME
        dialog.isVisible = true // blocks until the user answers
        val name = dialog.file ?: return null
        return File(dialog.directory, name)
    }
}
