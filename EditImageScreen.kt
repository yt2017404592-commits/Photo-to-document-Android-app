package com.photodocpro.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photodocpro.app.ocr.OcrLanguage
import com.photodocpro.app.ui.components.CropImageView
import com.photodocpro.app.ui.components.EmptyState
import com.photodocpro.app.ui.components.ErrorDialog
import com.photodocpro.app.ui.components.ProgressDialog
import com.photodocpro.app.util.EnhanceMode
import com.photodocpro.app.util.ImageProcessor
import com.photodocpro.app.util.NormRect
import com.photodocpro.app.viewmodel.OcrState
import com.photodocpro.app.viewmodel.ScanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditImageScreen(
    scanVm: ScanViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    val preview by scanVm.preview.collectAsStateWithLifecycle()
    val params by scanVm.params.collectAsStateWithLifecycle()
    val levels by scanVm.levels.collectAsStateWithLifecycle()
    val language by scanVm.language.collectAsStateWithLifecycle()
    val ocrState by scanVm.ocrState.collectAsStateWithLifecycle()
    val processed by scanVm.processedPreview.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Prepare image", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    onClick = scanVm::startOcr,
                    enabled = preview != null && ocrState is OcrState.Idle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(52.dp)
                ) {
                    Icon(Icons.Filled.TextFields, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Extract text", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    ) { innerPadding ->
        val bitmap = preview
        if (bitmap == null) {
            EmptyState(
                icon = Icons.Filled.PhotoLibrary,
                title = "No image loaded",
                message = "Take a photo or choose one from your gallery to get started.",
                modifier = Modifier.padding(innerPadding),
                actionLabel = "Back to start",
                onAction = onBack
            )
        } else {
            Column(modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)) {
                val rotated = remember(bitmap, params.rotation) {
                    ImageProcessor.rotate(bitmap, params.rotation).asImageBitmap()
                }
                val colorFilter = remember(params.mode, params.contrast, params.brightness, levels) {
                    ColorFilter.colorMatrix(
                        ColorMatrix(ImageProcessor.buildPreviewMatrix(params, levels.first, levels.second))
                    )
                }

                CropImageView(
                    bitmap = rotated,
                    crop = params.crop,
                    onCropChange = scanVm::setCrop,
                    colorFilter = colorFilter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF0E1312))
                )

                Surface(tonalElevation = 2.dp) {
                    Column {
                        TabRow(selectedTabIndex = tab) {
                            listOf("Crop & rotate", "Enhance", "Language").forEachIndexed { index, label ->
                                Tab(
                                    selected = tab == index,
                                    onClick = { tab = index },
                                    text = { Text(label) }
                                )
                            }
                        }
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            when (tab) {
                                0 -> CropTab(
                                    onRotateLeft = { scanVm.rotate(-90) },
                                    onRotateRight = { scanVm.rotate(90) },
                                    onResetCrop = { scanVm.setCrop(NormRect.FULL) }
                                )
                                1 -> EnhanceTab(
                                    mode = params.mode,
                                    contrast = params.contrast,
                                    brightness = params.brightness,
                                    onMode = scanVm::setMode,
                                    onContrast = scanVm::setContrast,
                                    onBrightness = scanVm::setBrightness,
                                    onReset = {
                                        scanVm.setMode(EnhanceMode.ENHANCED)
                                        scanVm.setContrast(1f)
                                        scanVm.setBrightness(0f)
                                    },
                                    onPreview = scanVm::showProcessedPreview
                                )
                                else -> LanguageTab(selected = language, onSelect = scanVm::setLanguage)
                            }
                        }
                    }
                }
            }
        }
    }

    when (val state = ocrState) {
        OcrState.Idle -> Unit
        is OcrState.Running -> ProgressDialog(
            title = "Reading your document",
            message = state.message,
            onCancel = scanVm::cancelOcr
        )
        is OcrState.Downloading -> ProgressDialog(
            title = "Downloading language data",
            message = "One-time download, about ${(state.progress * 100).toInt()}% done. " +
                "Afterwards this language works offline.",
            progress = state.progress,
            onCancel = scanVm::cancelOcr
        )
        is OcrState.NeedsPack -> AlertDialog(
            onDismissRequest = scanVm::dismissOcrState,
            title = { Text("Language data needed") },
            text = {
                Text(
                    "Reading ${state.language.label} needs the Tesseract language pack " +
                        "(${state.missing.joinToString(", ")}). It is a one-time download of a few MB " +
                        "from the official Tesseract repository. After that it works fully offline.\n\n" +
                        "Prefer not to download? Choose \"English / Latin\" on the Language tab instead."
                )
            },
            confirmButton = {
                TextButton(onClick = scanVm::downloadLanguagePack) { Text("Download") }
            },
            dismissButton = {
                TextButton(onClick = scanVm::dismissOcrState) { Text("Cancel") }
            }
        )
        is OcrState.Error -> ErrorDialog(
            title = "Could not read the text",
            message = state.message,
            onDismiss = scanVm::dismissOcrState,
            retryLabel = "Try again",
            onRetry = {
                scanVm.dismissOcrState()
                scanVm.startOcr()
            }
        )
    }

    val processedBitmap = processed
    if (processedBitmap != null) {
        AlertDialog(
            onDismissRequest = scanVm::clearProcessedPreview,
            title = { Text("What the text reader will see") },
            text = {
                Image(
                    bitmap = processedBitmap.asImageBitmap(),
                    contentDescription = "Processed image preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .background(Color.White)
                )
            },
            confirmButton = {
                TextButton(onClick = scanVm::clearProcessedPreview) { Text("Close") }
            }
        )
    }
}

@Composable
private fun CropTab(
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onResetCrop: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onRotateLeft) {
                Icon(Icons.Filled.RotateLeft, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Left")
            }
            OutlinedButton(onClick = onRotateRight) {
                Icon(Icons.Filled.RotateRight, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Right")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onResetCrop) { Text("Reset crop") }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Drag the corners or edges of the frame to crop to the text. Rotate until the page is upright. " +
                "Rotating resets the frame.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EnhanceTab(
    mode: EnhanceMode,
    contrast: Float,
    brightness: Float,
    onMode: (EnhanceMode) -> Unit,
    onContrast: (Float) -> Unit,
    onBrightness: (Float) -> Unit,
    onReset: () -> Unit,
    onPreview: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EnhanceMode.entries.forEach { option ->
                FilterChip(
                    selected = option == mode,
                    onClick = { onMode(option) },
                    label = { Text(option.label) }
                )
            }
        }
        Text(
            mode.hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Contrast ${"%.1f".format(contrast)}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.width(96.dp)
            )
            Slider(
                value = contrast,
                onValueChange = onContrast,
                valueRange = 0.5f..2f,
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Brightness ${brightness.toInt()}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.width(96.dp)
            )
            Slider(
                value = brightness,
                onValueChange = onBrightness,
                valueRange = -60f..60f,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onReset) { Text("Reset") }
            OutlinedButton(onClick = onPreview) { Text("Preview result") }
        }
    }
}

@Composable
private fun LanguageTab(selected: OcrLanguage, onSelect: (OcrLanguage) -> Unit) {
    Column {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OcrLanguage.entries.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(option.label) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            selected.description,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Tamil uses an on-device Tesseract model. If it is not bundled in this build you will be " +
                "asked once to download it (about 2 MB).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
