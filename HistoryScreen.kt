package com.photodocpro.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photodocpro.app.data.DocRecord
import com.photodocpro.app.ui.components.ConfirmDeleteDialog
import com.photodocpro.app.ui.components.DocumentCard
import com.photodocpro.app.ui.components.EmptyState
import com.photodocpro.app.ui.components.LoadingBox
import com.photodocpro.app.ui.components.RenameDialog
import com.photodocpro.app.util.DocumentIntents
import com.photodocpro.app.viewmodel.HistoryViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    historyVm: HistoryViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onScanNew: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by historyVm.records.collectAsStateWithLifecycle()
    val loaded by historyVm.loaded.collectAsStateWithLifecycle()

    var menuFor by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<DocRecord?>(null) }
    var deleteTarget by remember { mutableStateOf<DocRecord?>(null) }

    fun openExternally(record: DocRecord) {
        val opened = DocumentIntents.open(context, historyVm.fileOf(record), record.format.mime)
        if (!opened) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "No app on this device can open ${record.format.label} files. Try Share instead."
                )
            }
        }
    }

    fun share(record: DocRecord) {
        val started = DocumentIntents.share(context, historyVm.fileOf(record), record.format.mime, record.name)
        if (!started) {
            scope.launch { snackbarHostState.showSnackbar("The share sheet could not be opened.") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My documents", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        when {
            !loaded -> LoadingBox("Loading your documents…", Modifier.padding(innerPadding))
            records.isEmpty() -> EmptyState(
                icon = Icons.Filled.Description,
                title = "No documents yet",
                message = "Documents you export appear here so you can preview, share, rename or edit them later.",
                modifier = Modifier.padding(innerPadding),
                actionLabel = "Scan a document",
                onAction = onScanNew
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(records, key = { it.id }) { record ->
                    DocumentCard(
                        record = record,
                        onClick = { onOpenDocument(record.id) },
                        trailing = {
                            Box {
                                IconButton(onClick = { menuFor = record.id }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "More actions")
                                }
                                DropdownMenu(
                                    expanded = menuFor == record.id,
                                    onDismissRequest = { menuFor = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Open") },
                                        onClick = {
                                            menuFor = null
                                            onOpenDocument(record.id)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open in another app") },
                                        onClick = {
                                            menuFor = null
                                            openExternally(record)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share") },
                                        onClick = {
                                            menuFor = null
                                            share(record)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        onClick = {
                                            menuFor = null
                                            renameTarget = record
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        onClick = {
                                            menuFor = null
                                            deleteTarget = record
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        RenameDialog(
            initialName = target.name,
            onConfirm = { newName ->
                historyVm.rename(target.id, newName)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            name = target.name,
            onConfirm = {
                historyVm.delete(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
