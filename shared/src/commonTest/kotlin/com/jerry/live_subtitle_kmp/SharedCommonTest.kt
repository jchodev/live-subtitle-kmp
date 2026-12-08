package com.jerry.live_subtitle_kmp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SharedCommonTest {

    @Test
    fun parsesHelperLines() {
        assertEquals(CaptureEvent.Ready, parseHelperLine("ready"))
        assertEquals(CaptureEvent.Level(0.25f), parseHelperLine("level 0.25000"))
        assertEquals(CaptureEvent.Partial("what is your"), parseHelperLine("partial what is your"))
        assertEquals(CaptureEvent.Final("What is your name?"), parseHelperLine("final What is your name?"))
        assertEquals(CaptureEvent.Failed("no device (-1)"), parseHelperLine("error no device (-1)"))
        assertNull(parseHelperLine("something else"))
    }

    @Test
    fun keepsNewestSentenceFirstWithItsStartTime() {
        val transcript = Transcript()
            .final("Hello.", "11:36:00")
            .partial("What is", "11:36:01")
            .partial("What is your", "11:36:02")
            .final("What is your name?", "11:36:03")

        assertEquals(listOf("What is your name?", "Hello."), transcript.lines.map { it.text })
        assertEquals("11:36:01", transcript.lines.first().time)
        assertNull(transcript.live)
    }

    @Test
    fun stopKeepsTheUnfinishedSentence() {
        val transcript = Transcript().partial("Half a sen", "11:36:00").stop()

        assertEquals(listOf("Half a sen"), transcript.lines.map { it.text })
        assertNull(transcript.live)
    }
}
