package com.androidwallpaper

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.WorkerThread
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Copies of upcoming images, so that later changes work offline. A new schedule keeps the ones it
 * needs too, so that they are not downloaded again.
 */
internal object ScheduledImages {
  private const val DIRECTORY = "scheduled_wallpapers"

  /** Loads the stored copy, or downloads the image if there is none. */
  @WorkerThread
  fun load(context: Context, url: String): Bitmap {
    val file = file(context, url)
    if (file.exists()) {
      try {
        return ImageLoader.load(context, Uri.fromFile(file).toString())
      } catch (_: IOException) {
        // The copy is damaged, which says nothing about the original.
        file.delete()
      }
    }
    return ImageLoader.load(context, url)
  }

  @WorkerThread
  fun prefetch(context: Context, url: String) {
    val file = file(context, url)
    if (file.exists() || Uri.parse(url).scheme.equals("file", ignoreCase = true)) return

    val bytes = ImageLoader.readBytes(context, url)
    // Renamed only when complete, so that a killed download never looks like an image.
    val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
    val temporary = File.createTempFile(file.name, ".tmp", directory)
    try {
      temporary.writeBytes(bytes)
      WallpaperScheduler.runIfWaiting(context, url) {
        if (!temporary.renameTo(file)) throw IOException("The image could not be saved")
      }
    } finally {
      temporary.delete()
    }
  }

  fun deleteAllExcept(context: Context, urls: List<String>) {
    val keep = urls.map { file(context, it) }.toSet()
    File(context.filesDir, DIRECTORY).listFiles()?.forEach {
      // A temporary file may be a download that is still running, unless nothing is left to come.
      val isDownloading = it.extension == "tmp" && urls.isNotEmpty()
      if (it !in keep && !isDownloading) it.delete()
    }
  }

  /** Named by a hash, because a URL can be too long for a file name. */
  private fun file(context: Context, url: String): File {
    val hash = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
    val name = hash.joinToString("") { "%02x".format(it) }
    return File(File(context.filesDir, DIRECTORY), name)
  }
}
