package com.androidwallpaper

import android.content.Context
import android.util.Log
import androidx.annotation.WorkerThread
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import java.util.concurrent.TimeUnit

/**
 * Reads images that the app already downloaded through Glide, which is what
 * react-native-fast-image uses. Glide is a compileOnly dependency, so it may be missing at runtime.
 */
internal object GlideDiskCache {
  private const val TIMEOUT_SECONDS = 5L

  private val isGlideAvailable = try {
    Class.forName("com.bumptech.glide.Glide")
    true
  } catch (_: ClassNotFoundException) {
    false
  }

  /** Returns the original downloaded file's bytes, or null if Glide has not cached this URL. */
  @WorkerThread
  fun read(context: Context, imageUrl: String): ByteArray? =
    if (isGlideAvailable) readFromGlide(context.applicationContext, imageUrl) else null

  private fun readFromGlide(context: Context, imageUrl: String): ByteArray? {
    val glide = Glide.with(context)
    // The key has to be a GlideUrl, as in FastImage. asFile() finds the original, not a resized copy.
    val request = glide.asFile().load(GlideUrl(imageUrl)).onlyRetrieveFromCache(true).submit()
    return try {
      request.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).readBytes()
    } catch (e: Exception) {
      // A cache miss is reported as an exception too. Either way the caller downloads the image.
      Log.d("AndroidWallpaper", "Image is not in the Glide cache, downloading it")
      null
    } finally {
      glide.clear(request)
    }
  }
}
