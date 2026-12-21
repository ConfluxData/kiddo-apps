package com.confluxdata.storyshelf

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

class ModelRecoveryTest {
    @get:Rule val folder = TemporaryFolder()
    private val data = "verified reusable model fixture".toByteArray()
    private val hash = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
    private class Archive(var contents: ByteArray?) : ModelArchive {
        var saves = 0
        override fun openModel() = contents?.let { ByteArrayInputStream(it) }
        override suspend fun saveModel(file: File) { contents = file.readBytes(); saves++ }
    }
    private fun recovery(file: File, archive: ModelArchive?) = ModelRecovery(file, archive, data.size.toLong(), hash)

    @Test fun startupRestoresExistingSharedModel() = runBlocking {
        val cache = File(folder.root, "model")
        val archive = Archive(data)
        assertTrue(recovery(cache, archive).recover())
        assertArrayEquals(data, cache.readBytes())
        assertEquals(0, archive.saves)
    }
    @Test fun verifiedPrivateModelIsSavedForReuse() = runBlocking {
        val cache = folder.newFile("model").apply { writeBytes(data) }
        val archive = Archive(null)
        assertTrue(recovery(cache, archive).recover())
        assertArrayEquals(data, archive.contents)
        assertEquals(1, archive.saves)
    }
    @Test fun noExistingModelNeedsExplicitSetup() = runBlocking {
        assertFalse(recovery(File(folder.root, "model"), Archive(null)).recover())
    }
    @Test fun corruptedCacheIsRepairedFromSavedCopy() = runBlocking {
        val cache = folder.newFile("model").apply { writeBytes(ByteArray(data.size)) }
        assertTrue(recovery(cache, Archive(data)).recover())
        assertArrayEquals(data, cache.readBytes())
    }
    @Test fun damagedSharedFileDoesNotReplaceVerifiedCache() = runBlocking {
        val cache = folder.newFile("model").apply { writeBytes(data) }
        val archive = Archive(ByteArray(data.size))
        try { recovery(cache, archive).recover(); fail("Damaged archive must be reported") }
        catch (_: IllegalStateException) { }
        assertArrayEquals(data, cache.readBytes())
        assertEquals(0, archive.saves)
    }
    @Test fun privateOnlyModelWorksBeforeFolderSelection() = runBlocking {
        val cache = folder.newFile("model").apply { writeBytes(data) }
        assertTrue(recovery(cache, null).recover())
    }
    @Test fun sameSizedCorruptPrivateFileIsNeverPublished() = runBlocking {
        val cache = folder.newFile("model").apply { writeBytes(ByteArray(data.size)) }
        val archive = Archive(null)
        assertFalse(recovery(cache, archive).recover())
        assertEquals(0, archive.saves)
    }
    @Test fun mediumIsDefaultAndInvalidSavedSettingsRecoverToMedium() {
        assertEquals(TokenSize.MEDIUM, TokenSize.fromSaved(null))
        assertEquals(TokenSize.MEDIUM, TokenSize.fromSaved("unknown"))
        assertEquals(20480, TokenSize.fromSaved(null).maxTokens)
    }
    @Test fun savedSizesUseRequestedOutputCeilings() {
        assertEquals(4096, TokenSize.fromSaved("SMALL").maxTokens)
        assertEquals(20480, TokenSize.fromSaved("MEDIUM").maxTokens)
        assertEquals(40960, TokenSize.fromSaved("LARGE").maxTokens)
        assertFalse(TokenSize.isAllowed(512))
    }
}
