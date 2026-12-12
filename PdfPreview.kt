package com.photodocpro.app.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Renders PDF pages to bitmaps on demand. Thread-safe; [close] is safe to call at any time. */
class PdfPageRenderer private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer
) {
    private val lock = Any()
    private var closed = false

    val pageCount: Int = renderer.pageCount

    /** Width / height of every page, read once up front so the list can reserve the right space. */
    val aspectRatios: List<Float> = (0 until pageCount).map { index ->
        val page = renderer.openPage(index)
        try {
            page.width.toFloat() / page.height.toFloat()
        } finally {
            page.close()
        }
    }

    suspend fun render(index: Int, targetWidth: Int): Bitmap? = withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (closed) {
                null
            } else {
                val page = renderer.openPage(index)
                try {
                    val width = targetWidth.coerceAtLeast(1)
                    val height = (width * page.height.toFloat() / page.width).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                } finally {
                    page.close()
                }
            }
        }
    }

    fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            runCatching { renderer.close() }
            runCatching { descriptor.close() }
        }
    }

    companion object {
        @Throws(IOException::class)
        fun open(file: File): PdfPageRenderer {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            return try {
                PdfPageRenderer(descriptor, PdfRenderer(descriptor))
            } catch (e: Exception) {
                runCatching { descriptor.close() }
                throw IOException("This PDF could not be opened.", e)
            }
        }
    }
}

private sealed interface PdfLoad {
    data object Loading : PdfLoad
    data class Ready(val renderer: PdfPageRenderer) : PdfLoad
    data class Failed(val message: String) : PdfLoad
}

private val zoomLevels = listOf(1f, 1.5f, 2f)

/** Scrollable PDF viewer with simple zoom buttons (fit width, 150 %, 200 %). */
@Composable
fun PdfPreview(file: File, modifier: Modifier = Modifier) {
    val load by produceState<PdfLoad>(PdfLoad.Loading, file) {
        value = try {
            PdfLoad.Ready(withContext(Dispatchers.IO) { PdfPageRenderer.open(file) })
        } catch (e: IOException) {
            PdfLoad.Failed(e.message ?: "This PDF could not be opened.")
        } catch (e: SecurityException) {
            PdfLoad.Failed("This PDF could not be opened.")
        }
    }

    when (val state = load) {
        PdfLoad.Loading -> LoadingBox("Opening preview…", modifier)
        is PdfLoad.Failed -> EmptyState(
            icon = Icons.Filled.Warning,
            title = "Preview unavailable",
            message = state.message,
            modifier = modifier
        )
        is PdfLoad.Ready -> {
            DisposableEffect(state.renderer) {
                onDispose { state.renderer.close() }
            }
            PdfPages(state.renderer, modifier)
        }
    }
}

@Composable
private fun PdfPages(renderer: PdfPageRenderer, modifier: Modifier) {
    var zoomIndex by remember { mutableIntStateOf(0) }
    val zoom = zoomLevels[zoomIndex]
    val horizontalScroll = rememberScrollState()

    Column(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val density = LocalDensity.current
            val viewportPx = with(density) { maxWidth.toPx() }
            val pagePx = ((viewportPx - with(density) { 24.dp.toPx() }) * zoom).toInt().coerceAtLeast(200)
            val pageDp = with(density) { pagePx.toDp() }

            Box(modifier = Modifier.fillMaxSize().horizontalScroll(horizontalScroll)) {
                LazyColumn(
                    modifier = Modifier
                        .width(pageDp + 24.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items((0 until renderer.pageCount).toList(), key = { it }) { index ->
                        PdfPageItem(renderer, index, pagePx)
                    }
                }
            }
        }
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { if (zoomIndex > 0) zoomIndex-- },
                    enabled = zoomIndex > 0
                ) { Text("Zoom out") }
                FilledTonalButton(
                    onClick = { if (zoomIndex < zoomLevels.lastIndex) zoomIndex++ },
                    enabled = zoomIndex < zoomLevels.lastIndex
                ) { Text("Zoom in") }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${(zoom * 100).toInt()}% · ${renderer.pageCount} page" +
                        if (renderer.pageCount == 1) "" else "s",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PdfPageItem(renderer: PdfPageRenderer, index: Int, widthPx: Int) {
    val ratio = renderer.aspectRatios.getOrElse(index) { 0.707f }
    val bitmap by produceState<Bitmap?>(null, renderer, index, widthPx) {
        value = try {
            renderer.render(index, widthPx)
        } catch (e: IllegalStateException) {
            null
        }
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = "Page ${index + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        }
    }
}
