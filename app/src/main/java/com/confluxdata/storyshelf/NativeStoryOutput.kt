package com.confluxdata.storyshelf

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

data class DecodedStoryOutput(val text: String, val complete: Boolean)

/** Native byte-BPE output can contain malformed UTF-8. Never silently replace it. */
object NativeStoryOutput {
    fun decode(result: ByteArray): DecodedStoryOutput {
        check(result.isNotEmpty() && result[0] in byteArrayOf(0, 1)) { "The model returned an invalid story result. Try again." }
        val text = try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(result, 1, result.size - 1)).toString().trim()
        } catch (_: CharacterCodingException) {
            error("Malformed model output was held back. No story was saved. Try another idea.")
        }
        check('\uFFFD' !in text) { "Malformed model output was held back. No story was saved. Try another idea." }
        return DecodedStoryOutput(text, result[0] == 0.toByte())
    }
}
