package com.jerry.live_subtitle_kmp

private const val MAX_LINES = 500

data class SubtitleLine(
    val id: Long,
    val time: String,
    val text: String,
    val translation: String = "",
    val translatedFrom: String? = null, // the English text [translation] was made from
)

/** What is on screen. Kept in memory only, so closing the app clears it. */
data class Transcript(
    val lines: List<SubtitleLine> = emptyList(), // newest first
    val live: SubtitleLine? = null, // the sentence still being recognised
    private val nextId: Long = 0,
) {
    /** [time] is only used when a new sentence starts. */
    fun partial(text: String, time: String): Transcript =
        if (live != null) copy(live = live.copy(text = text))
        else copy(live = SubtitleLine(nextId, time, text), nextId = nextId + 1)

    fun final(text: String, time: String): Transcript {
        val started = partial(text, time)
        return started.copy(lines = (listOf(started.live!!) + lines).take(MAX_LINES), live = null)
    }

    /** Keeps an unfinished sentence when listening stops. */
    fun stop(): Transcript = live?.let { final(it.text, it.time) } ?: this

    /** Stores the result of translating [source]. A null [translation] means it failed: keep the old one. */
    fun translated(lineId: Long, source: String, translation: String?): Transcript {
        fun SubtitleLine.updated() =
            if (id != lineId) this
            else copy(translation = translation ?: this.translation, translatedFrom = source)
        return copy(lines = lines.map { it.updated() }, live = live?.updated())
    }
}
