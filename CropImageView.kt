package com.photodocpro.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.photodocpro.app.util.NormRect
import kotlin.math.abs

private enum class CropHandle { NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, LEFT, TOP, RIGHT, BOTTOM, MOVE }

private const val MIN_CROP_SIZE = 0.08f

/**
 * Shows [bitmap] fitted into the available space with a draggable crop frame on top.
 * Drag a corner or an edge to resize, or drag inside the frame to move it.
 * [crop] and the value passed to [onCropChange] are normalised (0..1) to the displayed image.
 */
@Composable
fun CropImageView(
    bitmap: ImageBitmap,
    crop: NormRect,
    onCropChange: (NormRect) -> Unit,
    colorFilter: ColorFilter?,
    modifier: Modifier = Modifier
) {
    val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
    val currentCrop by rememberUpdatedState(crop)
    val currentOnChange by rememberUpdatedState(onCropChange)
    val touchRadius = with(LocalDensity.current) { 26.dp.toPx() }
    val accent = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier.padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.aspectRatio(ratio)) {
            Image(
                bitmap = bitmap,
                contentDescription = "Photo to crop",
                contentScale = ContentScale.FillBounds,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var active = CropHandle.NONE
                        var latest = currentCrop
                        detectDragGestures(
                            onDragStart = { start ->
                                latest = currentCrop
                                active = hitTest(start, size, latest, touchRadius)
                            },
                            onDragEnd = { active = CropHandle.NONE },
                            onDragCancel = { active = CropHandle.NONE },
                            onDrag = { change, dragAmount ->
                                if (active != CropHandle.NONE && size.width > 0 && size.height > 0) {
                                    change.consume()
                                    latest = applyDrag(
                                        latest,
                                        active,
                                        dragAmount.x / size.width,
                                        dragAmount.y / size.height
                                    )
                                    currentOnChange(latest)
                                }
                            }
                        )
                    }
            ) {
                val l = crop.left * size.width
                val t = crop.top * size.height
                val r = crop.right * size.width
                val b = crop.bottom * size.height

                // Dim everything outside the crop frame.
                val dim = Color.Black.copy(alpha = 0.55f)
                drawRect(dim, Offset(0f, 0f), Size(size.width, t))
                drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
                drawRect(dim, Offset(0f, t), Size(l, b - t))
                drawRect(dim, Offset(r, t), Size(size.width - r, b - t))

                // Frame and rule-of-thirds grid.
                drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = Stroke(width = 1.5.dp.toPx()))
                val gridColor = Color.White.copy(alpha = 0.35f)
                for (i in 1..2) {
                    val x = l + (r - l) * i / 3f
                    val y = t + (b - t) * i / 3f
                    drawLine(gridColor, Offset(x, t), Offset(x, b), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(l, y), Offset(r, y), strokeWidth = 1.dp.toPx())
                }

                // Corner handles drawn as thick "L" shapes.
                val len = 24.dp.toPx()
                val sw = 4.dp.toPx()
                val half = sw / 2f
                drawLine(accent, Offset(l - half, t), Offset(l + len, t), strokeWidth = sw)
                drawLine(accent, Offset(l, t - half), Offset(l, t + len), strokeWidth = sw)
                drawLine(accent, Offset(r + half, t), Offset(r - len, t), strokeWidth = sw)
                drawLine(accent, Offset(r, t - half), Offset(r, t + len), strokeWidth = sw)
                drawLine(accent, Offset(l - half, b), Offset(l + len, b), strokeWidth = sw)
                drawLine(accent, Offset(l, b + half), Offset(l, b - len), strokeWidth = sw)
                drawLine(accent, Offset(r + half, b), Offset(r - len, b), strokeWidth = sw)
                drawLine(accent, Offset(r, b + half), Offset(r, b - len), strokeWidth = sw)
            }
        }
    }
}

private fun hitTest(point: Offset, size: IntSize, crop: NormRect, radius: Float): CropHandle {
    val l = crop.left * size.width
    val t = crop.top * size.height
    val r = crop.right * size.width
    val b = crop.bottom * size.height

    fun near(x: Float, y: Float) = abs(point.x - x) <= radius && abs(point.y - y) <= radius

    if (near(l, t)) return CropHandle.TOP_LEFT
    if (near(r, t)) return CropHandle.TOP_RIGHT
    if (near(l, b)) return CropHandle.BOTTOM_LEFT
    if (near(r, b)) return CropHandle.BOTTOM_RIGHT

    val edge = radius * 0.8f
    val withinY = point.y >= t - edge && point.y <= b + edge
    val withinX = point.x >= l - edge && point.x <= r + edge
    if (withinY && abs(point.x - l) <= edge) return CropHandle.LEFT
    if (withinY && abs(point.x - r) <= edge) return CropHandle.RIGHT
    if (withinX && abs(point.y - t) <= edge) return CropHandle.TOP
    if (withinX && abs(point.y - b) <= edge) return CropHandle.BOTTOM
    if (point.x in l..r && point.y in t..b) return CropHandle.MOVE
    return CropHandle.NONE
}

private fun applyDrag(c: NormRect, handle: CropHandle, dx: Float, dy: Float): NormRect {
    if (handle == CropHandle.NONE) return c
    if (handle == CropHandle.MOVE) {
        val w = c.right - c.left
        val h = c.bottom - c.top
        val left = (c.left + dx).coerceIn(0f, 1f - w)
        val top = (c.top + dy).coerceIn(0f, 1f - h)
        return NormRect(left, top, left + w, top + h)
    }

    val movesLeft = handle == CropHandle.TOP_LEFT || handle == CropHandle.BOTTOM_LEFT || handle == CropHandle.LEFT
    val movesRight = handle == CropHandle.TOP_RIGHT || handle == CropHandle.BOTTOM_RIGHT || handle == CropHandle.RIGHT
    val movesTop = handle == CropHandle.TOP_LEFT || handle == CropHandle.TOP_RIGHT || handle == CropHandle.TOP
    val movesBottom = handle == CropHandle.BOTTOM_LEFT || handle == CropHandle.BOTTOM_RIGHT || handle == CropHandle.BOTTOM

    var left = c.left
    var top = c.top
    var right = c.right
    var bottom = c.bottom
    if (movesLeft) left = (c.left + dx).coerceIn(0f, c.right - MIN_CROP_SIZE)
    if (movesRight) right = (c.right + dx).coerceIn(c.left + MIN_CROP_SIZE, 1f)
    if (movesTop) top = (c.top + dy).coerceIn(0f, c.bottom - MIN_CROP_SIZE)
    if (movesBottom) bottom = (c.bottom + dy).coerceIn(c.top + MIN_CROP_SIZE, 1f)
    return NormRect(left, top, right, bottom)
}
