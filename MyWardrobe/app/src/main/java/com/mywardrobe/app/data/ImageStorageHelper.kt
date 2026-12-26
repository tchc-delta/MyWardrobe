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
  
  /**
  * Downscales and center-crops a picked image to a small 256x256 JPEG
  * inside internal app storage (context.filesDir/swatches) and returns its path.
  */
  suspend fun saveCompressedSwatchJpeg(context: Context, sourceUri: Uri): String? =
    withContext(Dispatchers.IO) {
      try {
        // 1. Read image dimensions only (no pixel allocation)
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use {
          BitmapFactory.decodeStream(it, null, boundsOptions)
        } ?: return@withContext null
  
        // 2. Compute power-of-2 downsampling factor targeting ~256px
        var sampleSize = 1
        val minSourceDim = minOf(boundsOptions.outWidth, boundsOptions.outHeight)
        while (minSourceDim / (sampleSize * 2) >= 256) {
          sampleSize *= 2
        }
  
        // 3. Decode downsampled bitmap safely
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val original = context.contentResolver.openInputStream(sourceUri)?.use {
          BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: return@withContext null
  
        val minDim = minOf(original.width, original.height)
        val startX = (original.width - minDim) / 2
        val startY = (original.height - minDim) / 2
        val square = Bitmap.createBitmap(original, startX, startY, minDim, minDim)
        val scaled = Bitmap.createScaledBitmap(square, 256, 256, true)
  
        val swatchDir = File(context.filesDir, "swatches").apply { mkdirs() }
        val outFile = File(swatchDir, "swatch_${UUID.randomUUID()}.jpg")
  
        FileOutputStream(outFile).use { fos ->
          scaled.compress(Bitmap.CompressFormat.JPEG, 80, fos)
        }
  
        // Safely recycle distinct bitmap instances only
        if (scaled !== square && scaled !== original) scaled.recycle()
        if (square !== original) square.recycle()
        original.recycle()
  
        outFile.absolutePath
      } catch (e: Exception) {
        null
      }
    }

}
