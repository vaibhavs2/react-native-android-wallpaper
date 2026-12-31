package com.androidwallpaper

import android.app.WallpaperManager
import android.content.Intent
import android.util.Log
import android.widget.Toast
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReadableArray
import com.facebook.react.bridge.UiThreadUtil
import com.facebook.react.bridge.WritableMap
import com.facebook.react.module.annotations.ReactModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

@ReactModule(name = AndroidWallpaperModule.NAME)
class AndroidWallpaperModule(reactContext: ReactApplicationContext) :
  NativeAndroidWallpaperSpec(reactContext) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var wallpaperJob: Job? = null

  // One at a time, so that scheduling and then cancelling happens in the order JS called it.
  @OptIn(ExperimentalCoroutinesApi::class)
  private val scheduleDispatcher = Dispatchers.IO.limitedParallelism(1)

  init {
    // Force-stopping the app or a crash at the wrong moment can leave a schedule without a plan.
    scope.launch(scheduleDispatcher) {
      try {
        WallpaperScheduler.repair(reactApplicationContext)
      } catch (e: Exception) {
        Log.w(NAME, "The wallpaper schedule could not be checked", e)
      }
    }
  }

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

  override fun scheduleWallpapers(
    urls: ReadableArray,
    frequency: String,
    whichScreen: String,
    promise: Promise,
  ) {
    val interval = WallpaperFrequency.fromName(frequency)
    val screen = WallpaperScreenType.fromName(whichScreen)
    when {
      urls.size() == 0 -> promise.reject(E_EMPTY_LIST, "urls must contain at least one image URL")
      interval == null ->
        promise.reject(E_INVALID_FREQUENCY, "frequency must be DAILY or WEEKLY")
      screen == null ->
        promise.reject(E_INVALID_SCREEN, "whichScreen must be LOCK, HOME or BOTH")
      !isSetWallpaperAllowed() ->
        promise.reject(E_NOT_ALLOWED, "This device does not allow changing the wallpaper")
      else -> settleSchedule(promise) {
        val list = List(urls.size()) { urls.getString(it) ?: "" }
        toMap(WallpaperScheduler.start(reactApplicationContext, list, interval, screen))
      }
    }
  }

  override fun cancelScheduledWallpapers(promise: Promise) = settleSchedule(promise) {
    WallpaperScheduler.cancel(reactApplicationContext)
    null
  }

  override fun getScheduleStatus(promise: Promise) = settleSchedule(promise) {
    ScheduleStore.read(reactApplicationContext)?.let { toMap(it) }
  }

  private fun settleSchedule(promise: Promise, block: () -> Any?) {
    scope.launch(scheduleDispatcher) {
      try {
        promise.resolve(block())
      } catch (e: Exception) {
        promise.reject(E_SCHEDULE, "The wallpaper schedule failed: ${e.message}", e)
      }
    }
  }

  private fun toMap(schedule: WallpaperSchedule): WritableMap = Arguments.createMap().apply {
    putBoolean("active", schedule.isActive(System.currentTimeMillis()))
    putInt("current", schedule.current)
    putInt("remaining", schedule.urls.size)
    putInt("total", schedule.total)
    if (schedule.urls.isEmpty()) {
      putNull("nextChangeAt")
    } else {
      putDouble("nextChangeAt", schedule.nextChangeAt.toDouble())
    }
    putDouble("endsAt", schedule.endsAt.toDouble())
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
    private const val E_EMPTY_LIST = "E_EMPTY_LIST"
    private const val E_INVALID_FREQUENCY = "E_INVALID_FREQUENCY"
    private const val E_NOT_ALLOWED = "E_NOT_ALLOWED"
    private const val E_SCHEDULE = "E_SCHEDULE"
  }
}
