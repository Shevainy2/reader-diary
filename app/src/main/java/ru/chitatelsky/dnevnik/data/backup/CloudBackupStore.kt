package ru.chitatelsky.dnevnik.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cloud sync through Android's Storage Access Framework. The user grants access to one
 * folder in Google Drive (or any installed DocumentsProvider); no OAuth secrets are needed
 * and the app never gets access to the rest of the cloud drive.
 */
@Singleton
class CloudBackupStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupManager: BackupManager,
) {
    fun persistPermission(treeUri: Uri): Boolean = runCatching {
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        true
    }.getOrDefault(false)

    suspend fun save(treeUri: Uri) = withContext(Dispatchers.IO) {
        val document = findSyncDocument(treeUri) ?: createSyncDocument(treeUri)
        backupManager.exportZip(document)
    }

    suspend fun restore(treeUri: Uri, mode: RestoreMode): RestoreReport = withContext(Dispatchers.IO) {
        val document = findSyncDocument(treeUri)
            ?: throw IllegalStateException("В выбранной облачной папке пока нет копии $SYNC_FILE. Сначала сохраните копию.")
        backupManager.importZip(document, mode)
    }

    private fun findSyncDocument(treeUri: Uri): Uri? {
        val parentId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (idColumn < 0 || nameColumn < 0) return null
            while (cursor.moveToNext()) {
                if (cursor.getString(nameColumn) == SYNC_FILE) {
                    val documentId = cursor.getString(idColumn) ?: continue
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                }
            }
        }
        return null
    }

    private fun createSyncDocument(treeUri: Uri): Uri {
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
        return DocumentsContract.createDocument(context.contentResolver, parentUri, "application/zip", SYNC_FILE)
            ?: throw BackupException(BackupFailure.IO_ERROR)
    }

    companion object {
        const val SYNC_FILE = "reader-diary-sync.zip"
        const val MIME_ZIP = "application/zip"
    }
}
