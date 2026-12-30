package com.androidwallpaper

import android.app.WallpaperManager
import android.content.Intent
import android.util.Log
import android.widget.Toast
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.UiThreadUtil
import com.facebook.react.module.annotations.ReactModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive

@ReactModule(name = AndroidWallpaperModule.NAME)
class AndroidWallpaperModule(reactContext: ReactApplicationContext) :
  NativeAndroidWallpaperSpec(reactContext) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var wallpaperJob: Job? = null

  override fun getName(): String = NAME

  override fun multiply(a: Double, b: Double): Double = a * b

  override fun isSetWallpaperAllowed(): Boolean {
    val manager = WallpaperManager.getInstance(reactApplicationContext)
    return manager.isWallpaperSupported && manager.isSetWallpaperAllowed
  }

  override fun setWallpaper(imageUrl: String, whichScreen: String, promise: Promise) {
    val screen = WallpaperScreenType.fromName(whichScreen)
    if (screen == null) {
      promise.reject(E_INVALID_SCREEN, "whichScreen must be LOCK, HOME or BOTH")
      return
    }

    // The latest request wins.
    wallpaperJob?.cancel()
    val job = scope.async {
      val bitmap = ImageLoader.load(reactApplicationContext, imageUrl)
      ensureActive()
      WallpaperSetter.apply(reactApplicationContext, bitmap, screen)
    }
    wallpaperJob = job

    // Runs exactly once however the job ends, even if it is cancelled before it starts, so the
    // promise always settles.
    job.invokeOnCompletion { cause ->
      when (cause) {
        null -> {
          showToast("Wallpaper Applied!")
          promise.resolve("Wallpaper Applied!")
        }
        is CancellationException ->
          promise.reject(E_CANCELLED, "Replaced by a newer setWallpaper call", cause)
        else -> {
          showToast("Applying wallpaper failed!")
          promise.reject(E_SET_WALLPAPER, "Applying wallpaper failed! ${cause.message}", cause)
        }
      }
    }
  }

  override fun getCropSetWallpaper(imageUrl: String, whichScreen: String) {
    if (WallpaperScreenType.fromName(whichScreen) == null) {
      Log.w(NAME, "whichScreen must be LOCK, HOME or BOTH")
      return
    }
    val activity = reactApplicationContext.currentActivity
    val context = activity ?: reactApplicationContext
    val intent = ImageCropActivity.createIntent(context, imageUrl, whichScreen)
    if (activity == null) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }

  override fun invalidate() {
    scope.cancel()
    super.invalidate()
  }

  private fun showToast(message: String) {
    UiThreadUtil.runOnUiThread {
      Toast.makeText(reactApplicationContext, message, Toast.LENGTH_SHORT).show()
    }
  }

  companion object {
    const val NAME = "AndroidWallpaper"
    private const val E_INVALID_SCREEN = "E_INVALID_SCREEN"
    private const val E_CANCELLED = "E_CANCELLED"
    private const val E_SET_WALLPAPER = "E_SET_WALLPAPER"
  }
}
