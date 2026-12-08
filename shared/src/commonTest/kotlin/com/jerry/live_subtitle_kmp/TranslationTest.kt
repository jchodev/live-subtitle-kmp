package com.jerry.live_subtitle_kmp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TranslationTest {

    @Test
    fun finishedSentencesComeBeforeTheDraft() {
        val transcript = Transcript().final("Hello.", "1").final("Bye.", "2").partial("What is", "3")

        assertEquals("Bye.", nextTranslation(transcript, draftDue = true)?.text)
    }

    @Test
    fun draftWaitsForItsInterval() {
        val transcript = Transcript().partial("What is", "1")

        assertNull(nextTranslation(transcript, draftDue = false))
        assertEquals(true, nextTranslation(transcript, draftDue = true)?.isDraft)
    }

    @Test
    fun translatedTextIsNotSentAgain() {
        val draft = Transcript().partial("Hello", "1")
        val done = draft.translated(draft.live!!.id, "Hello", "你好")

        assertNull(nextTranslation(done, draftDue = true))
        assertEquals("Hello.", nextTranslation(done.final("Hello.", "2"), draftDue = true)?.text)
        assertEquals("你好", done.final("Hello.", "2").lines.first().translation)
    }

    @Test
    fun removesThinkingBlock() {
        assertEquals("你好", cleanTranslation("<think>\nhmm\n</think>\n你好 "))
    }
}
