// NEW: app/src/main/java/com/mywardrobe/app/ui/HsvColorPickerDialog.kt
package com.mywardrobe.app.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.*

private enum class DragZone { NONE, RING, TRIANGLE }

@Composable
fun HsvColorPickerDialog(
    initialColorRgb: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val initHsv = remember(initialColorRgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColorRgb, it) }
    }
    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var sat by remember { mutableFloatStateOf(initHsv[1]) }
    var value by remember { mutableFloatStateOf(initHsv[2]) }

    val selectedRgb = remember(hue, sat, value) {
        AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
    }
    val previewColor = Color(selectedRgb)

    val triangleBitmap = remember(hue) {
        renderSvTriangleBitmap(hue = hue, sizePx = 220)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick Colour (HSV)") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(previewColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                    )
                    Column {
                        Text(
                            "RGB(${AndroidColor.red(selectedRgb)}, ${AndroidColor.green(selectedRgb)}, ${AndroidColor.blue(selectedRgb)})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "H: ${hue.toInt()}°  S: ${(sat * 100).toInt()}%  V: ${(value * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                var activeZone by remember { mutableStateOf(DragZone.NONE) }

                Canvas(
                    modifier = Modifier
                        .size(240.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val outerR = min(cx, cy)
                                val ringWidth = outerR * 0.16f
                                val innerR = outerR - ringWidth
                                val dist = hypot(pos.x - cx, pos.y - cy)

                                if (dist >= innerR * 0.92f) {
                                    hue = angleDegrees(pos.x - cx, pos.y - cy)
                                } else {
                                    val (ns, nv) = pointToSv(pos.x, pos.y, cx, cy, innerR * 0.92f, hue)
                                    sat = ns
                                    value = nv
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val outerR = min(cx, cy)
                                    val innerR = outerR - outerR * 0.16f
                                    val dist = hypot(start.x - cx, start.y - cy)
                                    activeZone = if (dist >= innerR * 0.92f) DragZone.RING else DragZone.TRIANGLE
                                },
                                onDragEnd = { activeZone = DragZone.NONE },
                                onDragCancel = { activeZone = DragZone.NONE },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val pos = change.position
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val outerR = min(cx, cy)
                                    val innerR = outerR - outerR * 0.16f
                                    when (activeZone) {
                                        DragZone.RING -> {
                                            hue = angleDegrees(pos.x - cx, pos.y - cy)
                                        }
                                        DragZone.TRIANGLE -> {
                                            val (ns, nv) = pointToSv(pos.x, pos.y, cx, cy, innerR * 0.92f, hue)
                                            sat = ns
                                            value = nv
                                        }
                                        DragZone.NONE -> Unit
                                    }
                                }
                            )
                        }
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = min(cx, cy)
                    val ringWidth = outerR * 0.16f
                    val ringMidR = outerR - ringWidth / 2f
                    val triR = (outerR - ringWidth) * 0.92f

                    val hueColors = listOf(
                        Color.Red, Color.Yellow, Color.Green,
                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                    )
                    drawCircle(
                        brush = Brush.sweepGradient(colors = hueColors, center = Offset(cx, cy)),
                        radius = ringMidR,
                        center = Offset(cx, cy),
                        style = Stroke(width = ringWidth)
                    )

                    val triSize = (triR * 2f).roundToInt()
                    drawImage(
                        image = triangleBitmap.asImageBitmap(),
                        dstOffset = IntOffset((cx - triR).roundToInt(), (cy - triR).roundToInt()),
                        dstSize = IntSize(triSize, triSize)
                    )

                    val hueRad = Math.toRadians(hue.toDouble())
                    val ringDot = Offset(
                        x = cx + (ringMidR * cos(hueRad)).toFloat(),
                        y = cy + (ringMidR * sin(hueRad)).toFloat()
                    )
                    drawCircle(Color.White, radius = ringWidth * 0.42f, center = ringDot, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black, radius = ringWidth * 0.42f + 1.5.dp.toPx(), center = ringDot, style = Stroke(1.dp.toPx()))

                    val (vh, vw, vk) = triangleVertices(cx, cy, triR, hue)
                    val wH = value * sat
                    val wW = value * (1f - sat)
                    val wK = 1f - value
                    val svDot = Offset(
                        x = wH * vh.x + wW * vw.x + wK * vk.x,
                        y = wH * vh.y + wW * vw.y + wK * vk.y
                    )
                    drawCircle(previewColor, radius = 8.dp.toPx(), center = svDot)
                    drawCircle(Color.White, radius = 8.dp.toPx(), center = svDot, style = Stroke(2.5.dp.toPx()))
                    drawCircle(Color.Black, radius = 9.dp.toPx(), center = svDot, style = Stroke(1.dp.toPx()))
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSelect(selectedRgb) }) { Text("Select") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun angleDegrees(dx: Float, dy: Float): Float {
    return ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
}

private fun triangleVertices(cx: Float, cy: Float, radius: Float, hueDeg: Float): Triple<Offset, Offset, Offset> {
    val aH = Math.toRadians(hueDeg.toDouble())
    val aW = Math.toRadians((hueDeg + 120.0))
    val aK = Math.toRadians((hueDeg + 240.0))
    return Triple(
        Offset(cx + (radius * cos(aH)).toFloat(), cy + (radius * sin(aH)).toFloat()),
        Offset(cx + (radius * cos(aW)).toFloat(), cy + (radius * sin(aW)).toFloat()),
        Offset(cx + (radius * cos(aK)).toFloat(), cy + (radius * sin(aK)).toFloat())
    )
}

private fun pointToSv(px: Float, py: Float, cx: Float, cy: Float, radius: Float, hueDeg: Float): Pair<Float, Float> {
    val (vh, vw, vk) = triangleVertices(cx, cy, radius, hueDeg)
    val denom = (vw.y - vk.y) * (vh.x - vk.x) + (vk.x - vw.x) * (vh.y - vk.y)
    if (abs(denom) < 1e-6f) return 0f to 0f

    var wH = ((vw.y - vk.y) * (px - vk.x) + (vk.x - vw.x) * (py - vk.y)) / denom
    var wW = ((vk.y - vh.y) * (px - vk.x) + (vh.x - vk.x) * (py - vk.y)) / denom
    var wK = 1f - wH - wW

    wH = wH.coerceAtLeast(0f)
    wW = wW.coerceAtLeast(0f)
    wK = wK.coerceAtLeast(0f)
    val sum = (wH + wW + wK).coerceAtLeast(1e-6f)
    wH /= sum
    wW /= sum

    val v = (wH + wW).coerceIn(0f, 1f)
    val s = if (v > 0.0001f) (wH / v).coerceIn(0f, 1f) else 0f
    return s to v
}

private fun renderSvTriangleBitmap(hue: Float, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(sizePx * sizePx)
    val half = sizePx / 2f
    val (vh, vw, vk) = triangleVertices(half, half, half - 1f, hue)
    val denom = (vw.y - vk.y) * (vh.x - vk.x) + (vk.x - vw.x) * (vh.y - vk.y)

    val pureHueColor = AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))
    val hR = AndroidColor.red(pureHueColor)
    val hG = AndroidColor.green(pureHueColor)
    val hB = AndroidColor.blue(pureHueColor)

    for (y in 0 until sizePx) {
        val py = y.toFloat()
        for (x in 0 until sizePx) {
            val px = x.toFloat()
            val wH = ((vw.y - vk.y) * (px - vk.x) + (vk.x - vw.x) * (py - vk.y)) / denom
            val wW = ((vk.y - vh.y) * (px - vk.x) + (vh.x - vk.x) * (py - vk.y)) / denom
            val wK = 1f - wH - wW
            if (wH >= -0.003f && wW >= -0.003f && wK >= -0.003f) {
                val cH = wH.coerceIn(0f, 1f)
                val cW = wW.coerceIn(0f, 1f)
                val r = (cH * hR + cW * 255f).roundToInt().coerceIn(0, 255)
                val g = (cH * hG + cW * 255f).roundToInt().coerceIn(0, 255)
                val b = (cH * hB + cW * 255f).roundToInt().coerceIn(0, 255)
                pixels[y * sizePx + x] = AndroidColor.rgb(r, g, b)
            }
        }
    }
    bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    return bmp
}
