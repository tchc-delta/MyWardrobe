package com.mywardrobe.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageStorageHelper {

  suspend fun decodeSampledBitmap(
    context: Context,
    sourceUri: Uri,
    maxDimPx: Int = 1080
  ): Bitmap? = withContext(Dispatchers.IO) {
    try {
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(sourceUri)?.use {
        BitmapFactory.decodeStream(it, null, boundsOptions)
      } ?: return@withContext null

      var sampleSize = 1
      val maxSourceDim = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
      while (maxSourceDim / (sampleSize * 2) >= maxDimPx) {
        sampleSize *= 2
      }

      val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      context.contentResolver.openInputStream(sourceUri)?.use {
        BitmapFactory.decodeStream(it, null, decodeOptions)
      }
    } catch (e: Exception) {
      null
    }
  }

  suspend fun saveCroppedSquareJpeg(
    context: Context,
    croppedBitmap: Bitmap,
    subDir: String,
    targetSizePx: Int = 512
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
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
      }

      if (scaled !== croppedBitmap) scaled.recycle()
      outFile.absolutePath
    } catch (e: Exception) {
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
