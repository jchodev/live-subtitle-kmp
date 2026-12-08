package com.jerry.live_subtitle_kmp

enum class ChineseVariant(val label: String, val promptName: String) {
    Traditional("繁中", "Traditional Chinese (繁體中文) in standard written style, not Cantonese colloquial"),
    Simplified("簡中", "Simplified Chinese (简体中文)"),
}

/** [minGapMs] is the shortest time between two translations of the sentence still being spoken. */
enum class UpdateInterval(val label: String, val minGapMs: Long) {
    Auto("自動", 300),
    Two("2 秒", 2000),
    Three("3 秒", 3000),
    Five("5 秒", 5000),
}

enum class DisplayMode(val label: String) {
    Both("Both"),
    Translation("Translation"),
    Original("Original"),
}

/** One translation engine. Ollama now; Apple FM and NVIDIA NIM later. */
interface Translator {
    suspend fun models(): List<String>
    suspend fun translate(text: String, target: ChineseVariant, model: String): String
}

fun translationPrompt(target: ChineseVariant): String =
    "You translate live English subtitles into ${target.promptName}. " +
        "Reply with the translation only: no explanations, no quotes, no English. " +
        "The text may be an unfinished sentence; translate what is there and do not complete it."

/** Removes the reasoning block some models print before the answer. */
fun cleanTranslation(reply: String): String =
    reply.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()

data class TranslationJob(val lineId: Long, val text: String, val isDraft: Boolean)

private const val RECENT_LINES = 10

/**
 * What to translate next. Finished sentences come first (newest first); the unfinished one only
 * when [draftDue]. Only recent lines are considered, so switching translation back on does not
 * queue the whole history.
 */
fun nextTranslation(transcript: Transcript, draftDue: Boolean): TranslationJob? {
    transcript.lines.take(RECENT_LINES).firstOrNull { it.translatedFrom != it.text }
        ?.let { return TranslationJob(it.id, it.text, isDraft = false) }
    val live = transcript.live ?: return null
    if (!draftDue || live.translatedFrom == live.text || live.text.length < 2) return null
    return TranslationJob(live.id, live.text, isDraft = true)
}
