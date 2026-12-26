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
        val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
        val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
        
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
        
        if (square != original) square.recycle()
        if (scaled != square) scaled.recycle()
        original.recycle()
        
        outFile.absolutePath
      } catch (e: Exception) {
        null
      }
    }
}
