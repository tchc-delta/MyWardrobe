package com.mywardrobe.app.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mywardrobe.app.data.ImageStorageHelper
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun SquareImageCropDialog(
	sourceUri: Uri,
	outputSizePx: Int = 512,
	onDismiss: () -> Unit,
	onCropped: (Bitmap) -> Unit
) {
	val context = LocalContext.current
	var bitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
	var isLoading by remember(sourceUri) { mutableStateOf(true) }

	var scale by remember(sourceUri) { mutableFloatStateOf(1f) }
	var offset by remember(sourceUri) { mutableStateOf(Offset.Zero) }
	var boxSize by remember { mutableStateOf(IntSize.Zero) }

	LaunchedEffect(sourceUri) {
		isLoading = true
		bitmap = ImageStorageHelper.decodeSampledBitmap(context, sourceUri, 1280)
		isLoading = false
	}

	fun clampOffset(raw: Offset, currentScale: Float, bmp: Bitmap, box: IntSize): Offset {
		if (box.width <= 0 || box.height <= 0) return Offset.Zero
		val baseScale = max(box.width.toFloat() / bmp.width, box.height.toFloat() / bmp.height)
		val dispW = bmp.width * baseScale * currentScale
		val dispH = bmp.height * baseScale * currentScale
		val maxX = max(0f, (dispW - box.width) / 2f)
		val maxY = max(0f, (dispH - box.height) / 2f)
		return Offset(raw.x.coerceIn(-maxX, maxX), raw.y.coerceIn(-maxY, maxY))
	}

	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text("Crop Image (Square)") },
		text = {
			Column(
				horizontalAlignment = Alignment.CenterHorizontally,
				verticalArrangement = Arrangement.spacedBy(10.dp)
			) {
				Box(
					modifier = Modifier
						.fillMaxWidth()
						.aspectRatio(1f)
						.clip(RoundedCornerShape(16.dp))
						.background(Color.Black)
						.onSizeChanged { boxSize = it }
						.pointerInput(bitmap, boxSize) {
							detectTransformGestures { _, pan, zoom, _ ->
								val bmp = bitmap ?: return@detectTransformGestures
								val newScale = (scale * zoom).coerceIn(1f, 4f)
								scale = newScale
								offset = clampOffset(offset + pan, newScale, bmp, boxSize)
							}
						},
					contentAlignment = Alignment.Center
				) {
					when {
						isLoading -> CircularProgressIndicator()
						bitmap == null -> Text("Unable to load image", color = Color.White)
						else -> {
							val bmp = bitmap!!
							Image(
								bitmap = bmp.asImageBitmap(),
								contentDescription = "Crop preview",
								contentScale = ContentScale.Crop,
								modifier = Modifier
									.fillMaxSize()
									.graphicsLayer {
										scaleX = scale
										scaleY = scale
										translationX = offset.x
										translationY = offset.y
									}
							)
							Canvas(modifier = Modifier.fillMaxSize()) {
								drawRoundRect(
									color = Color.White.copy(alpha = 0.85f),
									cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
									style = Stroke(width = 2.dp.toPx())
								)
							}
						}
					}
				}

				if (bitmap != null) {
					Row(
						verticalAlignment = Alignment.CenterVertically,
						horizontalArrangement = Arrangement.spacedBy(8.dp),
						modifier = Modifier.fillMaxWidth()
					) {
						Text("Zoom", style = MaterialTheme.typography.labelMedium)
						Slider(
							value = scale,
							onValueChange = { newScale ->
								scale = newScale
								bitmap?.let { bmp ->
									offset = clampOffset(offset, newScale, bmp, boxSize)
								}
							},
							valueRange = 1f..4f,
							modifier = Modifier.weight(1f)
						)
					}
				}
			}
		},
		confirmButton = {
			Button(
				enabled = bitmap != null && boxSize.width > 0,
				onClick = {
					val bmp = bitmap ?: return@Button
					val cropped = cropSquareBitmap(bmp, boxSize, scale, offset, outputSizePx)
					onCropped(cropped)
				}
			) {
				Text("Crop")
			}
		},
		dismissButton = {
			TextButton(onClick = onDismiss) { Text("Cancel") }
		}
	)
}

private fun cropSquareBitmap(
	source: Bitmap,
	boxSize: IntSize,
	scale: Float,
	offset: Offset,
	outputSizePx: Int
): Bitmap {
	val boxW = boxSize.width.toFloat().coerceAtLeast(1f)
	val boxH = boxSize.height.toFloat().coerceAtLeast(1f)
	val baseScale = max(boxW / source.width, boxH / source.height)
	val totalScale = baseScale * scale

	val visibleW = (boxW / totalScale).coerceAtMost(source.width.toFloat())
	val visibleH = (boxH / totalScale).coerceAtMost(source.height.toFloat())
	val side = min(visibleW, visibleH)

	val centerX = source.width / 2f - (offset.x / totalScale)
	val centerY = source.height / 2f - (offset.y / totalScale)

	val left = (centerX - side / 2f).roundToInt().coerceIn(0, max(0, source.width - 1))
	val top = (centerY - side / 2f).roundToInt().coerceIn(0, max(0, source.height - 1))
	val cropSide = side.roundToInt().coerceIn(1, min(source.width - left, source.height - top))

	val square = Bitmap.createBitmap(source, left, top, cropSide, cropSide)
	val scaled = Bitmap.createScaledBitmap(square, outputSizePx, outputSizePx, true)
	if (scaled !== square) square.recycle()
	return scaled
}
