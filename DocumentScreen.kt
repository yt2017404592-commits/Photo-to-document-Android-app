package com.photodocpro.app.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photodocpro.app.data.DocFormat
import com.photodocpro.app.data.DocRecord
import com.photodocpro.app.format.DocumentContent
import com.photodocpro.app.ui.components.ConfirmDeleteDialog
import com.photodocpro.app.ui.components.DocumentPaper
import com.photodocpro.app.ui.components.EmptyState
import com.photodocpro.app.ui.components.InfoBanner
import com.photodocpro.app.ui.components.LoadingBox
import com.photodocpro.app.ui.components.PdfPreview
import com.photodocpro.app.ui.components.RenameDialog
import com.photodocpro.app.util.DocumentIntents
import com.photodocpro.app.util.FileUtils
import com.photodocpro.app.viewmodel.HistoryViewModel
import com.photodocpro.app.viewmodel.ScanViewModel
import kotlinx.coroutines.launch

/** "Create document" picker that accepts a mime type and suggested file name at launch time. */
private class CreateDocumentWithType : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.first)
            .putExtra(Intent.EXTRA_TITLE, input.second)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentScreen(
    recordId: String,
    historyVm: HistoryViewModel,
    scanVm: ScanViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by historyVm.records.collectAsStateWithLifecycle()
    val loaded by historyVm.loaded.collectAsStateWithLifecycle()
    val record = records.firstOrNull { it.id == recordId }

    var menuOpen by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val saveCopyLauncher = rememberLauncherForActivityResult(CreateDocumentWithType()) { uri ->
        val target = historyVm.records.value.firstOrNull { it.id == recordId }
        if (uri != null && target != null) historyVm.saveCopy(target, uri)
    }

    fun showMessage(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun share(r: DocRecord) {
        if (!DocumentIntents.share(context, historyVm.fileOf(r), r.format.mime, r.name)) {
            showMessage("The share sheet could not be opened.")
        }
    }

    fun openExternally(r: DocRecord) {
        if (!DocumentIntents.open(context, historyVm.fileOf(r), r.format.mime)) {
            showMessage("No app on this device can open ${r.format.label} files. Try Share instead.")
        }
    }

    fun saveCopy(r: DocRecord) {
        try {
            saveCopyLauncher.launch(r.format.mime to r.fileName)
        } catch (e: ActivityNotFoundException) {
            showMessage("No file manager is available to choose a location.")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            record?.name ?: "Document",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (record != null) {
                            Text(
                                "${record.format.label} · ${FileUtils.formatSize(record.sizeBytes)} · " +
                                    FileUtils.formatDateTime(record.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (record != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "More actions")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    onClick = {
                                        menuOpen = false
                                        showRename = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Save a copy…") },
                                    onClick = {
                                        menuOpen = false
                                        saveCopy(record)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete") },
                                    onClick = {
                                        menuOpen = false
                                        showDelete = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (record != null) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(onClick = { share(record) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Text("  Share")
                        }
                        FilledTonalButton(onClick = { openExternally(record) }, modifier = Modifier.weight(1f)) {
                            Text("Open")
                        }
                        OutlinedButton(
                            onClick = { scanVm.openForEditing(record.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                            Text("  Edit")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when {
            !loaded -> LoadingBox("Loading…", Modifier.padding(innerPadding))
            record == null -> EmptyState(
                icon = Icons.Filled.Description,
                title = "Document not found",
                message = "It may have been deleted or renamed.",
                modifier = Modifier.padding(innerPadding),
                actionLabel = "Back",
                onAction = onBack
            )
            record.format == DocFormat.PDF -> PdfPreview(
                file = historyVm.fileOf(record),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            else -> TextPreview(
                record = record,
                historyVm = historyVm,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }

    if (showRename && record != null) {
        RenameDialog(
            initialName = record.name,
            onConfirm = { newName ->
                historyVm.rename(record.id, newName)
                showRename = false
            },
            onDismiss = { showRename = false }
        )
    }

    if (showDelete && record != null) {
        ConfirmDeleteDialog(
            name = record.name,
            onConfirm = {
                showDelete = false
                historyVm.delete(record.id)
                onBack()
            },
            onDismiss = { showDelete = false }
        )
    }
}

/** Preview for DOCX / TXT files, rendered from the structured text saved with the document. */
@Composable
private fun TextPreview(record: DocRecord, historyVm: HistoryViewModel, modifier: Modifier) {
    var content by remember(record.id) { mutableStateOf<DocumentContent?>(null) }
    var missing by remember(record.id) { mutableStateOf(false) }

    LaunchedEffect(record.id) {
        val loadedContent = historyVm.contentOf(record.id)
        if (loadedContent == null) missing = true else content = loadedContent
    }

    val shown = content
    when {
        shown != null -> Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InfoBanner(
                "Preview of the text in this ${record.format.label} file. Tap Open to view the real file in another app."
            )
            DocumentPaper(content = shown)
        }
        missing -> EmptyState(
            icon = Icons.Filled.Description,
            title = "Preview unavailable",
            message = "The saved text for this document is missing. Tap Open to view the file in another app.",
            modifier = modifier
        )
        else -> LoadingBox("Loading preview…", modifier)
    }
}
