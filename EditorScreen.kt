package com.photodocpro.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photodocpro.app.ui.components.DocumentPaper
import com.photodocpro.app.ui.components.EmptyState
import com.photodocpro.app.ui.components.ErrorDialog
import com.photodocpro.app.ui.components.ExportDialog
import com.photodocpro.app.ui.components.InfoBanner
import com.photodocpro.app.viewmodel.ExportState
import com.photodocpro.app.viewmodel.ScanViewModel

private enum class LineStyle { PLAIN, HEADING, BULLET, NUMBERED }

private val headingPrefix = Regex("^\\s*#{1,3}\\s+")
private val bulletPrefix = Regex("^\\s*[-*\\u2022]\\s+")
private val numberPrefix = Regex("^\\s*\\d{1,3}[.)]\\s+")

/** Applies (or toggles off) a heading / bullet / numbered style on every line touched by the selection. */
private fun restyleLine(line: String, style: LineStyle, number: Int): String {
    val existing = when {
        headingPrefix.containsMatchIn(line) -> LineStyle.HEADING
        bulletPrefix.containsMatchIn(line) -> LineStyle.BULLET
        numberPrefix.containsMatchIn(line) -> LineStyle.NUMBERED
        else -> LineStyle.PLAIN
    }
    val plain = line
        .replace(headingPrefix, "")
        .replace(bulletPrefix, "")
        .replace(numberPrefix, "")
        .trimStart()
    val target = if (existing == style) LineStyle.PLAIN else style
    return when (target) {
        LineStyle.PLAIN -> plain
        LineStyle.HEADING -> "## $plain"
        LineStyle.BULLET -> "- $plain"
        LineStyle.NUMBERED -> "$number. $plain"
    }
}

private fun applyStyle(value: TextFieldValue, style: LineStyle): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(0, text.length)
    val lineStart = if (start == 0) 0 else text.lastIndexOf('\n', start - 1) + 1
    val lineEnd = text.indexOf('\n', end).let { if (it < 0) text.length else it }

    val segment = text.substring(lineStart, lineEnd)
    val newSegment = segment.split('\n')
        .mapIndexed { index, line -> restyleLine(line, style, index + 1) }
        .joinToString("\n")
    val newText = text.substring(0, lineStart) + newSegment + text.substring(lineEnd)
    return TextFieldValue(newText, TextRange(lineStart + newSegment.length))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    scanVm: ScanViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    val draft by scanVm.draft.collectAsStateWithLifecycle()
    val exportState by scanVm.exportState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showExport by rememberSaveable { mutableStateOf(false) }
    var showDiscard by rememberSaveable { mutableStateOf(false) }

    val current = draft
    val changed = current != null && current.content != current.original

    BackHandler(enabled = changed) { showDiscard = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review & edit", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (changed) showDiscard = true else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    onClick = { showExport = true },
                    enabled = current != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(52.dp)
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Export document", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    ) { innerPadding ->
        if (current == null) {
            EmptyState(
                icon = Icons.Filled.TextFields,
                title = "Nothing to edit",
                message = "Scan a page first, or open a saved document and choose Edit text.",
                modifier = Modifier.padding(innerPadding),
                actionLabel = "Go back",
                onAction = onBack
            )
        } else {
            // Local copies keep typing smooth; every change is mirrored into the ViewModel.
            var title by remember(current.revision) { mutableStateOf(current.content.title) }
            var date by remember(current.revision) { mutableStateOf(current.content.date) }
            var body by remember(current.revision) { mutableStateOf(TextFieldValue(current.content.body)) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            ) {
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Edit") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Preview") })
                }

                if (tab == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InfoBanner(current.sourceNote)

                        OutlinedTextField(
                            value = title,
                            onValueChange = {
                                title = it
                                scanVm.updateDraft(title = it)
                            },
                            label = { Text("Title") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = date,
                            onValueChange = {
                                date = it
                                scanVm.updateDraft(date = it)
                            },
                            label = { Text("Date / header") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            "Text",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StyleChip("Heading", Icons.Filled.Title) {
                                body = applyStyle(body, LineStyle.HEADING)
                                scanVm.updateDraft(body = body.text)
                            }
                            StyleChip("Bullet", Icons.Filled.FormatListBulleted) {
                                body = applyStyle(body, LineStyle.BULLET)
                                scanVm.updateDraft(body = body.text)
                            }
                            StyleChip("Number", Icons.Filled.FormatListNumbered) {
                                body = applyStyle(body, LineStyle.NUMBERED)
                                scanVm.updateDraft(body = body.text)
                            }
                            StyleChip("Plain", Icons.Filled.TextFields) {
                                body = applyStyle(body, LineStyle.PLAIN)
                                scanVm.updateDraft(body = body.text)
                            }
                        }
                        OutlinedTextField(
                            value = body,
                            onValueChange = {
                                body = it
                                scanVm.updateDraft(body = it.text)
                            },
                            label = { Text("Document text") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 300.dp)
                        )
                        Text(
                            "Tip: a blank line starts a new paragraph. Start a line with \"## \" for a heading, " +
                                "\"- \" for a bullet or \"1. \" for a numbered item. Fix any misread words here before exporting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (current.editingRecord == null) {
                            TextButton(
                                onClick = {
                                    scanVm.resetDraftToOcr()
                                }
                            ) { Text("Reset to scanned text") }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        DocumentPaper(content = current.content)
                    }
                }
            }
        }
    }

    if (showExport && current != null) {
        ExportDialog(
            initialName = scanVm.suggestedExportName(),
            initialFormats = scanVm.savedFormats,
            initialPageSize = scanVm.savedPageSize,
            editingRecord = current.editingRecord,
            isWorking = exportState is ExportState.Running,
            onConfirm = { name, formats, pageSize, replace ->
                scanVm.export(name, formats, pageSize, replace)
            },
            onDismiss = { showExport = false }
        )
    }

    val exportError = exportState as? ExportState.Error
    if (exportError != null) {
        ErrorDialog(
            title = "Export failed",
            message = exportError.message,
            onDismiss = scanVm::dismissExportError
        )
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text("Discard your edits?") },
            text = { Text("Your changes to this document have not been exported yet.") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    onBack()
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) { Text("Keep editing") }
            }
        )
    }
}

@Composable
private fun StyleChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    )
}
