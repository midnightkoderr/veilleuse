package com.veilleuse.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.veilleuse.R
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.LedSettings
import com.veilleuse.data.BackupFile
import com.veilleuse.data.BackupFolderLostException
import com.veilleuse.data.NewerBackupException
import com.veilleuse.data.NotABackupException
import java.io.IOException
import kotlinx.coroutines.launch

/** What to go on with once the user has picked a folder. */
private enum class FolderTask { BACK_UP, RESTORE }

/** Some file managers don't know JSON files and give them one of the other types. */
private val JsonTypes = arrayOf("application/json", "application/octet-stream", "text/*")

@Composable
fun BackupScreen(app: VeilleuseApp, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val folder by app.settings.backupFolderChanges.collectAsStateWithLifecycle(null)
    var waiting by rememberSaveable { mutableStateOf<FolderTask?>(null) }
    var files by remember { mutableStateOf<List<BackupFile>?>(null) }
    var restored by remember { mutableStateOf<LedSettings?>(null) }

    /** Runs [block] and explains a failure. Returns false if the folder has to be picked again. */
    suspend fun attempt(block: suspend () -> Unit): Boolean {
        try {
            block()
        } catch (_: BackupFolderLostException) {
            return false
        } catch (_: NotABackupException) {
            context.toast(context.getString(R.string.not_a_backup))
        } catch (_: NewerBackupException) {
            context.toast(context.getString(R.string.newer_backup))
        } catch (_: IOException) {
            context.toast(context.getString(R.string.backup_failed))
        }
        return true
    }

    suspend fun run(task: FolderTask): Boolean = attempt {
        when (task) {
            FolderTask.BACK_UP -> {
                val name = app.backups.backUp()
                context.toast(context.getString(R.string.backed_up, name))
            }
            FolderTask.RESTORE -> files = app.backups.list()
        }
    }

    fun read(file: Uri) {
        scope.launch { attempt { restored = app.backups.read(file) } }
    }

    val folderPicker = rememberLauncherForActivityResult(OpenDocumentTree()) { picked ->
        val task = waiting
        waiting = null
        if (picked != null) {
            scope.launch {
                var accepted = false
                attempt {
                    app.backups.useFolder(picked)
                    accepted = true
                }
                // Without the check, a failure would back up into the previous folder.
                if (accepted && task != null && !run(task)) context.toast(context.getString(R.string.backup_failed))
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(OpenDocument()) { if (it != null) read(it) }

    fun open(picker: () -> Unit) = try {
        picker()
    } catch (_: ActivityNotFoundException) {
        context.toast(context.getString(R.string.no_such_screen))
    }

    fun start(task: FolderTask) {
        scope.launch {
            if (run(task)) return@launch
            if (folder != null) context.toast(context.getString(R.string.backup_folder_lost))
            waiting = task
            open { folderPicker.launch(folder) }
        }
    }

    Page(R.string.backup, onBack) {
        Section {
            ActionRow(R.string.backup_folder, folder?.folderName() ?: stringResource(R.string.backup_folder_none)) {
                waiting = null
                open { folderPicker.launch(folder) }
            }
            ActionRow(R.string.back_up_now, stringResource(R.string.back_up_now_text)) { start(FolderTask.BACK_UP) }
            ActionRow(R.string.restore, stringResource(R.string.restore_text)) { start(FolderTask.RESTORE) }
            ActionRow(R.string.import_file, stringResource(R.string.import_file_text)) {
                open { filePicker.launch(JsonTypes) }
            }
        }
        Section(R.string.backup_privacy) { Note(R.string.backup_privacy_text) }
    }

    files?.let { found ->
        AlertDialog(
            onDismissRequest = { files = null },
            title = { Text(stringResource(R.string.restore)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (found.isEmpty()) Text(stringResource(R.string.no_backups))
                    for (file in found) {
                        BasicRow(
                            file.name,
                            modifier = Modifier.clickable {
                                files = null
                                read(file.uri)
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { files = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    restored?.let { settings ->
        AlertDialog(
            onDismissRequest = { restored = null },
            title = { Text(stringResource(R.string.replace_title)) },
            text = {
                Text(stringResource(R.string.replace_text, settings.appRules.size, settings.keywordRules.size))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        app.settings.edit { settings }
                        restored = null
                        context.toast(context.getString(R.string.restored))
                    },
                ) { Text(stringResource(R.string.replace)) }
            },
            dismissButton = { TextButton(onClick = { restored = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The readable end of an ID such as "primary:Documents/Veilleuse". Asking the provider is slow. */
private fun Uri.folderName(): String {
    val id = DocumentsContract.getTreeDocumentId(this)
    return id.substringAfter(':').ifEmpty { id }
}
