package com.confluxdata.storyshelf

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream

/** A user-granted, on-device Documents folder, retained independently of app uninstall. */
class SharedModelFolder(private val resolver: ContentResolver, private val tree: Uri,
    private val kind: ModelKind = ModelKind.ENGLISH) : ModelArchive {
    private val rootId = DocumentsContract.getTreeDocumentId(tree)
    private val root = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)

    fun label(): String = resolver.query(root, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
        check(it.moveToFirst()) { "The chosen folder is unavailable. Choose it again." }
        it.getString(0)
    } ?: error("The chosen folder is unavailable. Choose it again.")

    private fun find(name: String): Uri? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
        val result = checkNotNull(resolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)) {
            "Cannot read the selected folder. Choose it again."
        }
        return result.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == name) {
                    return@use DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
                }
            }
            null
        }
    }

    override fun openModel(): InputStream? = find(kind.fileName)?.let {
        checkNotNull(resolver.openInputStream(it)) { "Cannot open the saved model. Choose the folder again." }
    }

    override suspend fun saveModel(file: File) {
        val existing = find(kind.fileName)
        if (existing != null) {
            val correct = checkNotNull(resolver.openInputStream(existing)).use { verifiesModel(it, kind.bytes, kind.sha256) }
            check(correct) { "The selected folder contains a different or damaged model. Choose another folder or remove that file yourself." }
            return
        }
        val temp = checkNotNull(DocumentsContract.createDocument(resolver, root, "application/octet-stream",
            "${kind.fileName}.${java.util.UUID.randomUUID()}.partial")) { "Cannot create a model file in this folder." }
        var published = false
        try {
            file.inputStream().use { input ->
                checkNotNull(resolver.openOutputStream(temp, "w")).use { output ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                    }
                }
            }
            check(checkNotNull(resolver.openInputStream(temp)).use { verifiesModel(it, kind.bytes, kind.sha256) }) { "The reusable model copy could not be verified. Retry saving it." }
            currentCoroutineContext().ensureActive()
            checkNotNull(DocumentsContract.renameDocument(resolver, temp, kind.fileName)) { "This folder cannot publish the reusable model. Choose another folder." }
            published = true
        } finally {
            if (!published) runCatching { DocumentsContract.deleteDocument(resolver, temp) }
        }
    }
}
