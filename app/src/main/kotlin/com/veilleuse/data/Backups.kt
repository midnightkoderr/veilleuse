package com.veilleuse.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.veilleuse.core.LedSettings
import java.io.IOException
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The folder was deleted, or the app may no longer use it. */
class BackupFolderLostException : IOException("The backup folder can't be used")

data class BackupFile(val uri: Uri, val name: String)

/**
 * Writes and reads settings backups through the system's file picker, so no storage permission is
 * needed. Every function throws [IOException] if it fails.
 */
class Backups(context: Context, private val settings: SettingsRepository) {

    private val resolver = context.contentResolver

    /** Keeps access to [folder] after a restart and gives up the previous one. */
    suspend fun useFolder(folder: Uri) = withContext(Dispatchers.IO) {
        val previous = settings.backupFolder()
        checked { resolver.takePersistableUriPermission(folder, ACCESS) }
        settings.setBackupFolder(folder)
        if (previous != null && previous != folder && hasAccess(previous)) {
            checked { resolver.releasePersistableUriPermission(previous, ACCESS) }
        }
    }

    /** Creates a new file and returns its name. The storage renames it if the name is taken. */
    suspend fun backUp(): String = withContext(Dispatchers.IO) {
        val folder = usableFolder()
        val text = settings.current().toBackup()
        val name = backupName(LocalDateTime.now())
        checked {
            val file = DocumentsContract.createDocument(resolver, documentOf(folder), "application/json", name)
                ?: throw IOException("Can't create $name")
            try {
                val output = resolver.openOutputStream(file) ?: throw IOException("Can't write $name")
                output.use { it.write(text.toByteArray()) }
            } catch (e: Exception) {
                // Half a backup is worse than none. The first error is the one worth reporting.
                val _ = runCatching { DocumentsContract.deleteDocument(resolver, file) }
                throw e
            }
        }
        name
    }

    /** The backups in the folder, newest first. The name has the date, which survives copying. */
    suspend fun list(): List<BackupFile> = withContext(Dispatchers.IO) {
        val folder = usableFolder()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            folder,
            DocumentsContract.getTreeDocumentId(folder),
        )
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME)
        val files = checked {
            resolver.query(children, columns, null, null, null)?.use { rows ->
                buildList<BackupFile> {
                    while (rows.moveToNext()) {
                        val uri = DocumentsContract.buildDocumentUriUsingTree(folder, rows.getString(0))
                        add(BackupFile(uri, rows.getString(1).orEmpty()))
                    }
                }
            }
        } ?: throw BackupFolderLostException()
        files.filter { isBackupName(it.name) }.sortedByDescending { it.name }
    }

    /** Only reads and checks the file. Nothing changes until the user has confirmed. */
    suspend fun read(file: Uri): LedSettings = withContext(Dispatchers.IO) {
        val bytes = checked {
            val input = resolver.openInputStream(file) ?: throw IOException("Can't open the file")
            input.use { it.readNBytes(MAX_BYTES + 1) }
        }
        // Backups are small, so anything longer is some other file.
        if (bytes.size > MAX_BYTES) throw NotABackupException()
        ledSettingsFromBackup(String(bytes))
    }

    private suspend fun usableFolder(): Uri {
        val folder = settings.backupFolder() ?: throw BackupFolderLostException()
        if (!hasAccess(folder) || !exists(folder)) throw BackupFolderLostException()
        return folder
    }

    private fun hasAccess(folder: Uri) = resolver.persistedUriPermissions.any {
        it.uri == folder && it.isReadPermission && it.isWritePermission
    }

    private fun exists(folder: Uri): Boolean = try {
        resolver.query(documentOf(folder), arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)
            ?.use { it.count > 0 } ?: false
    } catch (_: RuntimeException) {
        false
    }

    private fun documentOf(folder: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))

    /** Storage providers are other apps and report problems with all kinds of exceptions. */
    private inline fun <T> checked(block: () -> T): T = try {
        block()
    } catch (e: RuntimeException) {
        throw IOException(e)
    }

    private companion object {
        const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        const val MAX_BYTES = 1_000_000
    }
}
