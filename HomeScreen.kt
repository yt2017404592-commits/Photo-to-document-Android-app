package com.photodocpro.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photodocpro.app.ocr.OcrLanguage
import com.photodocpro.app.ui.components.DocumentCard
import com.photodocpro.app.ui.components.ErrorDialog
import com.photodocpro.app.ui.components.ProgressDialog
import com.photodocpro.app.util.DocumentIntents
import com.photodocpro.app.util.ImageLoader
import com.photodocpro.app.viewmodel.HistoryViewModel
import com.photodocpro.app.viewmodel.ImageState
import com.photodocpro.app.viewmodel.ScanViewModel
import java.io.File

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    scanVm: ScanViewModel,
    historyVm: HistoryViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenHistory: () -> Unit,
    onOpenDocument: (String) -> Unit
) {
    val context = LocalContext.current
    val imageState by scanVm.imageState.collectAsStateWithLifecycle()
    val language by scanVm.language.collectAsStateWithLifecycle()
    val records by historyVm.records.collectAsStateWithLifecycle()
    val historyLoaded by historyVm.loaded.collectAsStateWithLifecycle()

    var cameraGranted by remember { mutableStateOf(hasCameraPermission(context)) }
    var cameraDenied by remember { mutableStateOf(false) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var pendingCapturePath by rememberSaveable { mutableStateOf<String?>(null) }

    // The user may grant the permission from system settings and come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        cameraGranted = hasCameraPermission(context)
        if (cameraGranted) {
            cameraDenied = false
            permanentlyDenied = false
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) scanVm.loadImage(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCapturePath
        pendingCapturePath = null
        if (path != null) {
            if (success) {
                scanVm.loadImage(DocumentIntents.uriFor(context, File(path)))
            } else {
                File(path).delete()
            }
        }
    }

    fun launchCamera() {
        try {
            val file = ImageLoader.newCaptureFile(context)
            pendingCapturePath = file.absolutePath
            cameraLauncher.launch(DocumentIntents.uriFor(context, file))
        } catch (e: ActivityNotFoundException) {
            pendingCapturePath = null
            scanVm.postMessage("No camera app was found on this device.")
        } catch (e: IllegalArgumentException) {
            pendingCapturePath = null
            scanVm.postMessage("The camera could not be started.")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        if (granted) {
            cameraDenied = false
            permanentlyDenied = false
            launchCamera()
        } else {
            cameraDenied = true
            val activity = context.findActivity()
            permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        }
    }

    fun onTakePhoto() {
        if (cameraGranted || hasCameraPermission(context)) {
            cameraGranted = true
            launchCamera()
        } else if (permanentlyDenied) {
            showSettingsDialog = true
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            scanVm.postMessage("Open Settings > Apps > PhotoDoc Pro > Permissions to allow the camera.")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PhotoDoc Pro", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Filled.History, contentDescription = "My documents")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { HeroCard() }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onTakePhoto() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("Take Photo", style = MaterialTheme.typography.titleMedium)
                    }
                    FilledTonalButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("Choose from Gallery", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            item {
                LanguageCard(selected = language, onSelect = scanVm::setLanguage)
            }

            item {
                PermissionsCard(
                    cameraGranted = cameraGranted,
                    cameraDenied = cameraDenied,
                    permanentlyDenied = permanentlyDenied,
                    onAllowCamera = { onTakePhoto() },
                    onOpenSettings = { openAppSettings() }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Recent documents",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (records.isNotEmpty()) {
                        TextButton(onClick = onOpenHistory) { Text("View all") }
                    }
                }
            }

            when {
                !historyLoaded -> item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center
                    ) { CircularProgressIndicator() }
                }
                records.isEmpty() -> item { EmptyRecent() }
                else -> items(records.take(3), key = { it.id }) { record ->
                    DocumentCard(record = record, onClick = { onOpenDocument(record.id) })
                }
            }
        }
    }

    when (val state = imageState) {
        ImageState.Loading -> ProgressDialog(
            title = "Opening image",
            message = "Preparing your photo…"
        )
        is ImageState.Error -> ErrorDialog(
            title = "Could not open the image",
            message = state.message,
            onDismiss = scanVm::dismissImageError
        )
        else -> Unit
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            icon = { Icon(Icons.Filled.CameraAlt, contentDescription = null) },
            title = { Text("Camera permission is off") },
            text = {
                Text(
                    "PhotoDoc Pro only uses the camera to photograph pages you want to convert. " +
                        "Turn on the Camera permission in Settings, or use \"Choose from Gallery\" instead."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSettingsDialog = false
                    openAppSettings()
                }) { Text("Open settings") }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("Not now") }
            }
        )
    }
}

@Composable
private fun HeroCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.DocumentScanner,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    "Photo to document",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Snap or pick a page, clean it up, read the text on your phone and export a tidy PDF, Word or text file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun LanguageCard(selected: OcrLanguage, onSelect: (OcrLanguage) -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Text language",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.height(6.dp))
            Text(
                selected.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionsCard(
    cameraGranted: Boolean,
    cameraDenied: Boolean,
    permanentlyDenied: Boolean,
    onAllowCamera: () -> Unit,
    onOpenSettings: () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "Permissions & privacy",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            when {
                cameraGranted -> PermissionRow(
                    icon = Icons.Filled.CheckCircle,
                    ok = true,
                    title = "Camera",
                    detail = "Allowed. Used only when you tap Take Photo."
                )
                permanentlyDenied -> PermissionRow(
                    icon = Icons.Filled.Warning,
                    ok = false,
                    title = "Camera",
                    detail = "Blocked. Enable it in Settings, or use the gallery instead.",
                    actionLabel = "Settings",
                    onAction = onOpenSettings
                )
                cameraDenied -> PermissionRow(
                    icon = Icons.Filled.Warning,
                    ok = false,
                    title = "Camera",
                    detail = "Permission was denied. You can still choose photos from the gallery.",
                    actionLabel = "Allow",
                    onAction = onAllowCamera
                )
                else -> PermissionRow(
                    icon = Icons.Filled.Info,
                    ok = false,
                    title = "Camera",
                    detail = "Will be requested the first time you tap Take Photo.",
                    actionLabel = "Allow",
                    onAction = onAllowCamera
                )
            }
            PermissionRow(
                icon = Icons.Filled.CheckCircle,
                ok = true,
                title = "Photos & storage",
                detail = "No permission needed. The gallery uses the system photo picker and documents stay in the app. " +
                    "Use \"Save a copy\" to export to Downloads."
            )
            PermissionRow(
                icon = Icons.Filled.CheckCircle,
                ok = true,
                title = "Offline",
                detail = "Text is read on your device. Internet is used only to download the optional Tamil language pack once."
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    ok: Boolean,
    title: String,
    detail: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun EmptyRecent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.DocumentScanner,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier
                .size(44.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                .padding(10.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text("No documents yet", style = MaterialTheme.typography.titleSmall)
        Text(
            "Take a photo or pick one from your gallery to create your first document.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
