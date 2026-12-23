package com.confluxdata.storyshelf

import org.junit.Assert.*
import org.junit.Test

class NativeStoryOutputTest {
    @Test fun preservesRealMarathiAndCompletionStatus() {
        val text = "ससा आणि खार बागेत गेले."
        assertEquals(DecodedStoryOutput(text, true), NativeStoryOutput.decode(byteArrayOf(0) + text.toByteArray()))
        assertFalse(NativeStoryOutput.decode(byteArrayOf(1) + text.toByteArray()).complete)
    }
    @Test fun rejectsMalformedAndTruncatedUtf8InsteadOfReplacingIt() {
        for (bytes in listOf(byteArrayOf(0, 0xE0.toByte(), 0xA4.toByte()), byteArrayOf(0, 0x94.toByte()),
            byteArrayOf(0) + "bad \uFFFD output".toByteArray())) {
            assertThrows(IllegalStateException::class.java) { NativeStoryOutput.decode(bytes) }
        }
    }
    @Test fun rejectsMissingOrUnknownNativeCompletionFlag() {
        for (bytes in listOf(byteArrayOf(), byteArrayOf(2, 65), byteArrayOf(-1, 65)))
            assertThrows(IllegalStateException::class.java) { NativeStoryOutput.decode(bytes) }
    }
}
