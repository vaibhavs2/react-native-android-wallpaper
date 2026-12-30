package com.androidwallpaper

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.annotation.WorkerThread
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal object ImageLoader {
  private const val CONNECT_TIMEOUT_MS = 15_000
  private const val READ_TIMEOUT_MS = 30_000

  /**
   * Loads an http(s)://, file:// or content:// image, downsampled so that a very large source
   * cannot exhaust memory.
   *
   * @throws IOException if the image cannot be read or decoded
   */
  @WorkerThread
  fun load(context: Context, imageUrl: String): Bitmap {
    val bytes = readBytes(context, imageUrl)

    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) {
      throw IOException("The file is not a supported image")
    }

    val metrics = context.resources.displayMetrics
    // Twice the longest screen side keeps detail for cropping.
    val maxSide = maxOf(metrics.widthPixels, metrics.heightPixels) * 2
    options.inSampleSize = sampleSize(maxOf(options.outWidth, options.outHeight), maxSide)
    options.inJustDecodeBounds = false

    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
      ?: throw IOException("The image could not be decoded")
    return applyExifRotation(bitmap, bytes)
  }

  private fun sampleSize(longestSide: Int, maxSide: Int): Int {
    var sample = 1
    while (longestSide / sample > maxSide) {
      sample *= 2
    }
    return sample
  }

  private fun readBytes(context: Context, imageUrl: String): ByteArray {
    val uri = Uri.parse(imageUrl)
    return when (uri.scheme?.lowercase()) {
      "http", "https" -> GlideDiskCache.read(context, imageUrl) ?: download(imageUrl)
      ContentResolver.SCHEME_FILE, ContentResolver.SCHEME_CONTENT ->
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
          ?: throw IOException("The image could not be opened")
      else -> throw IOException("Unsupported image URL, use http(s)://, file:// or content://")
    }
  }

  private fun download(imageUrl: String): ByteArray {
    val connection = URL(imageUrl).openConnection() as HttpURLConnection
    try {
      connection.connectTimeout = CONNECT_TIMEOUT_MS
      connection.readTimeout = READ_TIMEOUT_MS
      val status = connection.responseCode
      if (status !in 200..299) {
        throw IOException("Image download failed with HTTP status $status")
      }
      return connection.inputStream.use { it.readBytes() }
    } finally {
      connection.disconnect()
    }
  }

  private fun applyExifRotation(bitmap: Bitmap, bytes: ByteArray): Bitmap {
    val degrees = try {
      ExifInterface(bytes.inputStream()).rotationDegrees
    } catch (_: IOException) {
      0
    }
    if (degrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }
}
