package com.confluxdata.storyshelf

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.security.MessageDigest

class ModelSetupTest {
    @Test fun modelSelectionPreservesLegacyAndRequiresMultilingualForMarathi() {
        assertEquals(ModelKind.ENGLISH, ModelKind.fromSaved(null))
        assertEquals(ModelKind.ENGLISH, ModelKind.fromSaved("unknown"))
        assertEquals(ModelSpec.BYTES, ModelKind.ENGLISH.bytes)
        assertEquals(ModelSpec.SHA256, ModelKind.ENGLISH.sha256)
        assertEquals(ModelSpec.FILE_NAME, ModelKind.ENGLISH.fileName)
        assertNotEquals(ModelKind.ENGLISH.cacheName, ModelKind.MULTILINGUAL.cacheName)
        assertNotEquals(ModelKind.ENGLISH.fileName, ModelKind.MULTILINGUAL.fileName)
        assertFalse(ModelKind.ENGLISH.supports(StoryLanguage.MARATHI))
        assertTrue(ModelKind.MULTILINGUAL.supports(StoryLanguage.MARATHI))
        assertTrue(ModelKind.MULTILINGUAL.supports(StoryLanguage.ENGLISH))
        assertFalse(ModelKind.MULTILINGUAL.supports(StoryLanguage.HINDI))
        assertTrue(ModelKind.entries.all { ModelDownloadPolicy.allows(URI(it.url)) })
    }
    @get:Rule val folder = TemporaryFolder()
    private val contents = "a complete verified model fixture".toByteArray()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }
    private fun writer(target: File) = VerifiedModelWriter(target, contents.size.toLong(), hash(contents))

    @Test fun allowsPinnedSourceAndObservedCdn() {
        assertTrue(ModelDownloadPolicy.allows(URI(ModelDownloadPolicy.URL)))
        assertTrue(ModelDownloadPolicy.allows(URI("https://us.aws.cdn.hf.co/model?signature=example")))
    }

    @Test fun rejectsUntrustedOrDowngradedRedirects() {
        listOf(
            "http://huggingface.co/model", "https://huggingface.co.evil.example/model",
            "https://evil.example/model", "https://huggingface.co@evil.example/model",
            "https://user@huggingface.co/model", "https://huggingface.co:8080/model", "file:///model.gguf",
        ).forEach { assertFalse(it, ModelDownloadPolicy.allows(URI(it))) }
    }

    @Test fun publishesCompleteVerifiedModelAndProgress() = runBlocking {
        val target = File(folder.root, "model.gguf")
        val progress = mutableListOf<Int>()
        writer(target).install(ByteArrayInputStream(contents)) { progress += it }
        assertArrayEquals(contents, target.readBytes())
        assertEquals(100, progress.last())
        assertFalse(File(folder.root, "model.gguf.partial").exists())
    }

    @Test fun wrongHashPreservesExistingModel() = runBlocking {
        val target = folder.newFile("model.gguf").apply { writeText("previous verified model") }
        val damaged = contents.copyOf().apply { this[0] = (this[0] + 1).toByte() }
        try {
            writer(target).install(ByteArrayInputStream(damaged))
            fail("Damaged file must be rejected")
        } catch (_: IllegalStateException) { }
        assertEquals("previous verified model", target.readText())
        assertFalse(File(folder.root, "model.gguf.partial").exists())
    }

    @Test fun truncatedDownloadNeverBecomesReady() = runBlocking {
        val target = File(folder.root, "model.gguf")
        try {
            writer(target).install(ByteArrayInputStream(contents.copyOf(contents.size - 1)))
            fail("Incomplete file must be rejected")
        } catch (_: IllegalStateException) { }
        assertFalse(target.exists())
        assertFalse(File(folder.root, "model.gguf.partial").exists())
    }

    @Test fun oversizedDownloadIsRejectedAndCleaned() = runBlocking {
        val target = File(folder.root, "model.gguf")
        try {
            writer(target).install(ByteArrayInputStream(contents + byteArrayOf(0)))
            fail("Oversized file must be rejected")
        } catch (_: IllegalStateException) { }
        assertFalse(target.exists())
        assertFalse(File(folder.root, "model.gguf.partial").exists())
    }

    @Test fun cancellationPreservesExistingModelAndRemovesPartial() = runBlocking {
        val target = folder.newFile("model.gguf").apply { writeText("previous verified model") }
        try {
            writer(target).install(ByteArrayInputStream(contents)) { throw CancellationException("test cancellation") }
            fail("Cancelled file must not be installed")
        } catch (_: CancellationException) { }
        assertEquals("previous verified model", target.readText())
        assertFalse(File(folder.root, "model.gguf.partial").exists())
    }

    @Test fun retryReclaimsPartialFileFromInterruptedAttempt() = runBlocking {
        val target = File(folder.root, "model.gguf")
        File(folder.root, "model.gguf.partial").writeText("unfinished previous download")
        writer(target).install(ByteArrayInputStream(contents))
        assertArrayEquals(contents, target.readBytes())
        assertFalse(File(folder.root, "model.gguf.partial").exists())
    }
}
