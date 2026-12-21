package com.confluxdata.storyshelf

enum class TokenSize(val label: String, val maxTokens: Int) {
    SMALL("Small", 4096), MEDIUM("Medium", 20480), LARGE("Large", 40960);

    companion object {
        fun fromSaved(value: String?): TokenSize = entries.firstOrNull { it.name == value } ?: MEDIUM
        fun isAllowed(tokens: Int) = entries.any { it.maxTokens == tokens }
    }
}
