package ru.sk48.poster.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Prepares a picture for VK: shrinks it, bakes EXIF orientation into pixels
 * (VK ignores EXIF, so portraits would otherwise upload sideways) and saves JPEG.
 */
object ImagePrep {

    private const val MAX_SIDE = 1920
    internal fun limit(forAI: Boolean) = if (forAI) 1920 else MAX_SIDE
    internal fun quality(forAI: Boolean) = if (forAI) 90 else 88
    internal fun sampleSize(longest: Int, forAI: Boolean): Int {
        var sample = 1
        while (longest / sample / 2 >= limit(forAI)) sample *= 2
        return sample
    }

    suspend fun prepare(context: Context, uri: Uri, index: Int, forAI: Boolean = false): File = withContext(Dispatchers.IO) {
        val maxSide = limit(forAI)
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val sourceWidth = bounds.outWidth
        val sourceHeight = bounds.outHeight
        if (sourceWidth <= 0 || sourceHeight <= 0) throw IOException("Не удалось прочитать изображение")

        val sample = sampleSize(maxOf(sourceWidth, sourceHeight), forAI)

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Не удалось декодировать изображение")

        var bitmap: Bitmap = decoded
        try {
            val orientation = try {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (e: Exception) {
                // No EXIF or unreadable stream: keep orientation as is.
                ExifInterface.ORIENTATION_NORMAL
            }

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            }
            if (!matrix.isIdentity) {
                val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                if (rotated != bitmap) {
                    bitmap.recycle()
                    bitmap = rotated
                }
            }

            val longest = maxOf(bitmap.width, bitmap.height)
            if (longest > maxSide) {
                val ratio = maxSide.toFloat() / longest
                val targetWidth = if (bitmap.width == longest) maxSide else (bitmap.width * ratio).toInt().coerceAtLeast(1)
                val targetHeight = if (bitmap.height == longest) maxSide else (bitmap.height * ratio).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
                if (scaled != bitmap) {
                    bitmap.recycle()
                    bitmap = scaled
                }
            }

            val dir = File(context.cacheDir, "upload").apply { mkdirs() }
            val outFile = File(dir, "photo_${System.currentTimeMillis()}_$index.jpg")
            FileOutputStream(outFile).use { fos ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality(forAI), fos)) {
                    throw IOException("Не удалось сохранить изображение в JPEG")
                }
            }
            outFile
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }
}
