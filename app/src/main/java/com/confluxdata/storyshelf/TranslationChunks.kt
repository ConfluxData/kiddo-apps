package com.confluxdata.storyshelf

/** Limit each SDK request and avoid splitting UTF-16 surrogate pairs. */
object TranslationChunks {
    const val MAX_TEXT = 20_000
    const val CHUNK = 900
    fun split(text: String): List<String> {
        require(text.isNotBlank() && text.length <= MAX_TEXT) { "This story is too long to translate locally. Choose a shorter story." }
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + CHUNK, text.length)
            if (end < text.length) {
                val range = end downTo start + CHUNK / 2
                val boundary = range.firstOrNull { text[it - 1] in charArrayOf('\n', '.', '!', '?', '।') }
                    ?: range.firstOrNull { text[it - 1] == ' ' }
                if (boundary != null) end = boundary
                if (end > start && text[end - 1].isHighSurrogate()) end--
            }
            chunks += text.substring(start, end)
            start = end
        }
        return chunks
    }
}
