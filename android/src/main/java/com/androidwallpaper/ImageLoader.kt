package com.androidwallpaper

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.security.NetworkSecurityPolicy
import androidx.annotation.WorkerThread
import androidx.exifinterface.media.ExifInterface
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URL

/** Trying again cannot help: the URL is wrong or the file is not a usable image. */
internal class PermanentImageException(message: String?, cause: Throwable? = null) :
  IOException(message, cause)

internal object ImageLoader {
  private const val CONNECT_TIMEOUT_MS = 15_000
  private const val READ_TIMEOUT_MS = 30_000
  private const val HTTP_TOO_MANY_REQUESTS = 429

  /**
   * Loads an http(s)://, file:// or content:// image, downsampled so that a very large source
   * cannot exhaust memory.
   *
   * @throws PermanentImageException if this image can never be loaded
   * @throws IOException if loading may work later, for example after a network error
   */
  @WorkerThread
  fun load(context: Context, imageUrl: String): Bitmap {
    val bytes = readBytes(context, imageUrl)

    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) {
      throw PermanentImageException("The file is not a supported image")
    }

    val metrics = context.resources.displayMetrics
    // Twice the longest screen side keeps detail for cropping.
    val maxSide = maxOf(metrics.widthPixels, metrics.heightPixels) * 2
    options.inSampleSize = sampleSize(maxOf(options.outWidth, options.outHeight), maxSide)
    options.inJustDecodeBounds = false

    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
      ?: throw PermanentImageException("The image could not be decoded")
    return applyExifRotation(bitmap, bytes)
  }

  private fun sampleSize(longestSide: Int, maxSide: Int): Int {
    var sample = 1
    while (longestSide / sample > maxSide) {
      sample *= 2
    }
    return sample
  }

  /** Returns the original file, with the same exceptions as [load]. */
  @WorkerThread
  fun readBytes(context: Context, imageUrl: String): ByteArray {
    val uri = Uri.parse(imageUrl)
    return when (uri.scheme?.lowercase()) {
      "http", "https" -> GlideDiskCache.read(context, imageUrl) ?: download(imageUrl)
      ContentResolver.SCHEME_FILE, ContentResolver.SCHEME_CONTENT -> readLocal(context, uri)
      else ->
        throw PermanentImageException("Unsupported image URL, use http(s)://, file:// or content://")
    }
  }

  private fun readLocal(context: Context, uri: Uri): ByteArray {
    val stream = try {
      context.contentResolver.openInputStream(uri)
    } catch (e: FileNotFoundException) {
      throw PermanentImageException(e.message, e)
    }
    return stream?.use { it.readBytes() }
      ?: throw PermanentImageException("The image could not be opened")
  }

  private fun download(imageUrl: String): ByteArray {
    val url = try {
      URL(imageUrl)
    } catch (e: MalformedURLException) {
      throw PermanentImageException(e.message, e)
    }
    // Android reports blocked http:// as a plain IOException, which looks like a network error.
    if (url.protocol == "http" &&
      !NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted(url.host)
    ) {
      throw PermanentImageException("Cleartext HTTP traffic to ${url.host} not permitted")
    }

    val connection = url.openConnection() as HttpURLConnection
    try {
      connection.connectTimeout = CONNECT_TIMEOUT_MS
      connection.readTimeout = READ_TIMEOUT_MS
      val status = connection.responseCode
      if (status !in 200..299) {
        val message = "Image download failed with HTTP status $status"
        throw if (isTemporary(status)) IOException(message) else PermanentImageException(message)
      }
      return connection.inputStream.use { it.readBytes() }
    } finally {
      connection.disconnect()
    }
  }

  private fun isTemporary(status: Int): Boolean =
    status == HttpURLConnection.HTTP_CLIENT_TIMEOUT ||
      status == HTTP_TOO_MANY_REQUESTS ||
      status >= 500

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
