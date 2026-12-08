package com.jerry.live_subtitle_kmp

/** Everything the app remembers. Subtitles are deliberately not part of it. */
data class AppSettings(
    val engine: Engine = Engine.Ollama,
    val models: Map<Engine, String> = emptyMap(), // the model picked for each engine
    val nimApiKey: String = "", // stored as plain text
    val variant: ChineseVariant = ChineseVariant.Traditional,
    val interval: UpdateInterval = UpdateInterval.Auto,
    val display: DisplayMode = DisplayMode.Both,
)

interface SettingsStore {
    /** The saved settings, or the defaults. */
    fun load(): AppSettings

    fun save(settings: AppSettings)

    /** Deletes the saved settings, including the API key. Exported copies are left alone. */
    fun clear()

    /** Asks where to put a copy. Returns the file's path, or null if the user cancelled. */
    fun export(settings: AppSettings): String?

    /** Asks for a file. Returns null if the user cancelled; throws if it is not a settings file. */
    fun import(): AppSettings?
}
