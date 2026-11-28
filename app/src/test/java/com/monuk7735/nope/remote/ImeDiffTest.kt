package com.monuk7735.nope.remote

import com.monuk7735.nope.remote.composables.imeDiff
import org.junit.Assert.assertEquals
import org.junit.Test

class ImeDiffTest {
    @Test
    fun typingAppendsOnlyTheNewCharacter() {
        assertEquals(0 to "I", imeDiff("", "I"))
        assertEquals(0 to "b", imeDiff("I", "Ib"))
        assertEquals(0 to "bc", imeDiff("I", "Ibc"))
    }

    @Test
    fun deletingSendsBackspaces() {
        assertEquals(1 to "", imeDiff("Ib", "I"))
        assertEquals(3 to "", imeDiff("abc", ""))
    }

    @Test
    fun editInTheMiddleDeletesBackToTheChangeThenRetypes() {
        assertEquals(2 to "Xc", imeDiff("abc", "aXc"))
        assertEquals(0 to "", imeDiff("same", "same"))
    }

    @Test
    fun emojiIsOneBackspace() {
        assertEquals(1 to "", imeDiff("hi😀", "hi"))
        // Two emoji sharing a high surrogate: do not split the pair.
        assertEquals(1 to "😁", imeDiff("😀", "😁"))
    }
}
