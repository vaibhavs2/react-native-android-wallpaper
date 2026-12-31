package com.androidwallpaper

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.io.IOException

private const val TAG = "AndroidWallpaper"

/** Sets the next wallpaper if it is due, and downloads it if that has not worked before. */
internal class ChangeWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
  override fun doWork(): Result {
    val schedule = ScheduleStore.read(applicationContext) ?: return Result.success()
    try {
      if (schedule.urls.isEmpty() || schedule.nextChangeAt > System.currentTimeMillis()) {
        WallpaperScheduler.planAgain(applicationContext, schedule)
      } else {
        setFirstUsable(schedule)
      }
      return Result.success()
    } catch (e: Throwable) {
      // Errors too, such as no memory to set the image. A failed worker would end the schedule.
      Log.w(TAG, "Scheduled wallpaper could not be set, attempt ${runAttemptCount + 1}", e)
      if (runAttemptCount + 1 < MAX_ATTEMPTS) return Result.retry()
      WallpaperScheduler.postpone(applicationContext, schedule)
      return Result.success()
    }
  }

  /**
   * Goes through the URLs until one works, so that a broken one does not cost a turn.
   *
   * @throws IOException if none works now but one may later. The list is kept then, because being
   * offline for a moment must not use up the whole schedule.
   */
  private fun setFirstUsable(schedule: WallpaperSchedule) {
    var temporaryFailure: IOException? = null
    schedule.urls.forEachIndexed { index, url ->
      if (isStopped) throw IOException("Android stopped the change")
      val bitmap = try {
        ScheduledImages.load(applicationContext, url)
      } catch (e: Throwable) {
        Log.w(TAG, "Scheduled wallpaper could not be loaded, trying the next one", e)
        // Anything else, such as no permission or an image that is too large, stays broken.
        if (e is IOException && e !is PermanentImageException) temporaryFailure = e
        null
      }
      if (bitmap != null) {
        WallpaperScheduler.change(applicationContext, schedule, index, bitmap)
        return
      }
    }
    temporaryFailure?.let { throw it }
    WallpaperScheduler.finish(applicationContext, schedule)
  }

  private companion object {
    // With exponential backoff from 30 seconds this keeps trying for about four hours.
    const val MAX_ATTEMPTS = 10
  }
}

/** Starts the change if the alarm did not, for example because the phone was restarted. */
internal class BackupWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
  override fun doWork(): Result {
    WallpaperScheduler.enqueueChange(applicationContext).result.get()
    return Result.success()
  }
}

/** Downloads the images that are still to come. */
internal class PrefetchWorker(context: Context, params: WorkerParameters) :
  Worker(context, params) {
  override fun doWork(): Result {
    val schedule = ScheduleStore.read(applicationContext) ?: return Result.success()
    // A change that is due is loading its own image at the same time.
    val isDue = schedule.nextChangeAt <= System.currentTimeMillis()
    for (url in if (isDue) schedule.urls.drop(1) else schedule.urls) {
      if (isStopped || ScheduleStore.read(applicationContext)?.id != schedule.id) break
      try {
        ScheduledImages.prefetch(applicationContext, url)
      } catch (e: Exception) {
        // Not worth a retry: the image is downloaded when it is needed.
        Log.d(TAG, "Scheduled wallpaper was not downloaded ahead of time: ${e.message}")
      }
    }
    return Result.success()
  }
}
