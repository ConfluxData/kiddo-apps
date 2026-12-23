package com.confluxdata.storyshelf

/** Explicit, pinned downloads. Switching never removes another model or downloads a file. */
enum class ModelKind(val label: String, val bytes: Long, val sha256: String,
    val fileName: String, val cacheName: String, val url: String) {
    ENGLISH("English · Qwen2.5 0.5B", 491400032L,
        "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db",
        "qwen2.5-0.5b-instruct-q4_k_m.gguf", "story-model.gguf", ModelDownloadPolicy.URL),
    MULTILINGUAL("English & Marathi · Qwen3 0.6B", 396705472L,
        "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a",
        "Qwen3-0.6B-Q4_K_M.gguf", "multilingual-model.gguf",
        "https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/50968a4468ef4233ed78cd7c3de230dd1d61a56b/Qwen3-0.6B-Q4_K_M.gguf?download=true");

    val megabytes: Long get() = (bytes + 999999) / 1000000
    fun supports(language: StoryLanguage) = language == StoryLanguage.ENGLISH ||
        (this == MULTILINGUAL && language == StoryLanguage.MARATHI)
    companion object {
        fun fromSaved(value: String?) = entries.firstOrNull { it.name == value } ?: ENGLISH
    }
}
