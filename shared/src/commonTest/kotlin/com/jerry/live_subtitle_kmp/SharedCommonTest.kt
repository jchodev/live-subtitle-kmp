package com.jerry.live_subtitle_kmp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SharedCommonTest {

    @Test
    fun parsesHelperLines() {
        assertEquals(CaptureEvent.Ready, parseHelperLine("ready"))
        assertEquals(CaptureEvent.Level(0.25f), parseHelperLine("level 0.25000 9"))
        assertEquals(CaptureEvent.Failed("no device (-1)"), parseHelperLine("error no device (-1)"))
        assertNull(parseHelperLine("something else"))
    }
}
