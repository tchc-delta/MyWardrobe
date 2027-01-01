package com.mywardrobe.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object ImageStorageHelper {

  private const val MAX_FULL_IMAGE_BYTES = 500 * 1024 // 500 KB

  suspend fun decodeSampledBitmap(
    context: Context,
    sourceUri: Uri,
    maxDimPx: Int = 1280
  ): Bitmap? = withContext(Dispatchers.IO) {
    // Strategy 1: ImageDecoder on Android 9+ (handles Photo Picker URIs, EXIF rotation, large JPGs)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val decoded = runCatching {
        val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
          decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
          val w = info.size.width
          val h = info.size.height
          val longest = max(w, h)
          if (longest > maxDimPx && longest > 0) {
            val ratio = maxDimPx.toFloat() / longest.toFloat()
            decoder.setTargetSize(
              (w * ratio).roundToInt().coerceAtLeast(1),
              (h * ratio).roundToInt().coerceAtLeast(1)
            )
          }
        }
      }.getOrNull()
      if (decoded != null) return@withContext decoded
    }

    // Strategy 2: Copy URI stream once to a temp file, then decode safely with BitmapFactory
    var tempFile: File? = null
    try {
      tempFile = File.createTempFile("wardrobe_decode_", ".tmp", context.cacheDir)
      context.contentResolver.openInputStream(sourceUri)?.use { input ->
        FileOutputStream(tempFile).use { output ->
          input.copyTo(output)
        }
      } ?: return@withContext null

      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(tempFile.absolutePath, bounds)

      var sampleSize = 1
      val longest = max(bounds.outWidth, bounds.outHeight)
      if (longest > 0) {
        while (longest / (sampleSize * 2) >= maxDimPx) {
          sampleSize *= 2
        }
      }

      val opts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val bmp = BitmapFactory.decodeFile(tempFile.absolutePath, opts) ?: return@withContext null
      val bmpLongest = max(bmp.width, bmp.height)
      if (bmpLongest > maxDimPx) {
        val ratio = maxDimPx.toFloat() / bmpLongest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
          bmp,
          (bmp.width * ratio).roundToInt().coerceAtLeast(1),
          (bmp.height * ratio).roundToInt().coerceAtLeast(1),
          true
        )
        if (scaled !== bmp) bmp.recycle()
        scaled
      } else {
        bmp
      }
    } catch (e: Exception) {
      null
    } finally {
      tempFile?.delete()
    }
  }

  suspend fun saveCroppedSquareJpeg(
    context: Context,
    croppedBitmap: Bitmap,
    subDir: String,
    targetSizePx: Int = 256
  ): String? = withContext(Dispatchers.IO) {
    try {
      val scaled = if (croppedBitmap.width != targetSizePx || croppedBitmap.height != targetSizePx) {
        Bitmap.createScaledBitmap(croppedBitmap, targetSizePx, targetSizePx, true)
      } else {
        croppedBitmap
      }

      val dir = File(context.filesDir, subDir).apply { mkdirs() }
      val outFile = File(dir, "${subDir}_${UUID.randomUUID()}.jpg")

      FileOutputStream(outFile).use { fos ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
      }

      if (scaled !== croppedBitmap) scaled.recycle()
      outFile.absolutePath
    } catch (e: Exception) {
      null
    }
  }

  suspend fun saveFullImageUnder500Kb(
    context: Context,
    sourceUri: Uri
  ): String? = withContext(Dispatchers.IO) {
    var workingBitmap: Bitmap? = null
    try {
      val decodedBitmap = decodeSampledBitmap(context, sourceUri, maxDimPx = 2048)
        ?: return@withContext null
      workingBitmap = decodedBitmap

      val baos = ByteArrayOutputStream()
      var current: Bitmap = decodedBitmap
      var quality = 90

      while (true) {
        baos.reset()
        current.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        if (baos.size() <= MAX_FULL_IMAGE_BYTES) break

        if (quality > 45) {
          quality -= 10
        } else {
          val newW = (current.width * 0.8f).roundToInt().coerceAtLeast(256)
          val newH = (current.height * 0.8f).roundToInt().coerceAtLeast(256)
          if (newW == current.width && newH == current.height) break
          val resized = Bitmap.createScaledBitmap(current, newW, newH, true)
          if (current !== decodedBitmap) current.recycle()
          current = resized
          quality = 80
        }
      }

      val dir = File(context.filesDir, "clothing_full").apply { mkdirs() }
      val outFile = File(dir, "full_${UUID.randomUUID()}.jpg")
      FileOutputStream(outFile).use { fos ->
        fos.write(baos.toByteArray())
      }

      if (current !== decodedBitmap) current.recycle()
      decodedBitmap.recycle()
      outFile.absolutePath
    } catch (e: Exception) {
      workingBitmap?.recycle()
      null
    }
  }

  suspend fun saveCompressedSwatchJpeg(context: Context, sourceUri: Uri): String? =
    withContext(Dispatchers.IO) {
      try {
        val original = decodeSampledBitmap(context, sourceUri, 512) ?: return@withContext null
        val minDim = minOf(original.width, original.height)
        val startX = (original.width - minDim) / 2
        val startY = (original.height - minDim) / 2
        val square = Bitmap.createBitmap(original, startX, startY, minDim, minDim)
        val path = saveCroppedSquareJpeg(context, square, "swatches", 256)
        if (square !== original) square.recycle()
        original.recycle()
        path
      } catch (e: Exception) {
        null
      }
    }
}