package com.androidwallpaper

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.WorkerThread
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.Operation
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkRequest
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Owns the saved schedule and plans the next change, never more than one.
 *
 * An alarm and a delayed backup job are set for the same time: Android can hold back a job for
 * hours, and alarms are lost when the phone restarts. Both only start [ChangeWorker], under its own
 * work name. That lets the change replace the backup job without cancelling itself.
 *
 * Every write happens under one lock and only if the schedule is still the one the caller read, so
 * two runs can never both change the wallpaper and a replaced schedule is never touched.
 */
internal object WallpaperScheduler {
  private const val CHANGE_WORK = "com.androidwallpaper.change"
  private const val BACKUP_WORK = "com.androidwallpaper.backup"
  private const val PREFETCH_WORK = "com.androidwallpaper.prefetch"

  /** Replaces any earlier schedule and starts the first change and the downloads. */
  @WorkerThread
  @Synchronized
  fun start(
    context: Context,
    urls: List<String>,
    frequency: WallpaperFrequency,
    screen: WallpaperScreenType,
  ): WallpaperSchedule {
    val schedule = WallpaperSchedule(
      id = UUID.randomUUID().toString(),
      urls = urls,
      frequency = frequency,
      screen = screen,
      total = urls.size,
      current = 0,
      nextChangeAt = System.currentTimeMillis(),
    )
    stopEverything(context)
    ScheduleStore.write(context, schedule)
    ScheduledImages.deleteAllExcept(context, urls)
    enqueueChange(context, ExistingWorkPolicy.REPLACE).await()
    // Now and not when an image is due, because the phone may be offline by then.
    if (urls.size > 1) enqueuePrefetch(context)
    return schedule
  }

  @WorkerThread
  @Synchronized
  fun cancel(context: Context) {
    // Cleared first: without a schedule, anything that is still running does nothing.
    ScheduleStore.clear(context)
    stopEverything(context)
    ScheduledImages.deleteAllExcept(context, emptyList())
  }

  /** Sets the image of the URL at [index] and plans the next change, unless [expected] is outdated. */
  @WorkerThread
  @Synchronized
  fun change(context: Context, expected: WallpaperSchedule, index: Int, bitmap: Bitmap) {
    if (ScheduleStore.read(context) != expected) return
    WallpaperSetter.apply(context, bitmap, expected.screen)
    save(context, expected.afterChange(index, System.currentTimeMillis()))
  }

  /** Ends a schedule that has no usable images left. */
  @WorkerThread
  @Synchronized
  fun finish(context: Context, expected: WallpaperSchedule) {
    if (ScheduleStore.read(context) == expected) save(context, expected.withoutUrls())
  }

  /** Gives up for now and tries the same images again at the next change time. */
  @WorkerThread
  @Synchronized
  fun postpone(context: Context, expected: WallpaperSchedule) {
    if (ScheduleStore.read(context) != expected) return
    save(context, expected.postponed(System.currentTimeMillis()))
  }

  /** Plans [expected] again, in case the process died between saving it and planning it. */
  @WorkerThread
  @Synchronized
  fun planAgain(context: Context, expected: WallpaperSchedule) {
    if (ScheduleStore.read(context) == expected) plan(context, expected)
  }

  /** Plans the next change if URLs are left. A change that is running or retrying plans it itself. */
  @WorkerThread
  @Synchronized
  fun repair(context: Context) {
    val schedule = ScheduleStore.read(context) ?: return
    if (schedule.urls.isEmpty()) return
    val changes = WorkManager.getInstance(context).getWorkInfosForUniqueWork(CHANGE_WORK).get()
    if (changes.all { it.state.isFinished }) plan(context, schedule)
  }

  /** Runs [block] if the image still has to be set. */
  @WorkerThread
  @Synchronized
  fun runIfWaiting(context: Context, url: String, block: () -> Unit) {
    if (ScheduleStore.read(context)?.urls?.contains(url) == true) block()
  }

  /**
   * Starts a change as soon as Android allows it. Appends by default, because a trigger must not
   * get lost while an earlier change is finishing. One too many does nothing.
   */
  fun enqueueChange(
    context: Context,
    policy: ExistingWorkPolicy = ExistingWorkPolicy.APPEND_OR_REPLACE,
  ): Operation {
    val request = OneTimeWorkRequest.Builder(ChangeWorker::class.java)
      .setBackoffCriteria(
        BackoffPolicy.EXPONENTIAL,
        WorkRequest.DEFAULT_BACKOFF_DELAY_MILLIS,
        TimeUnit.MILLISECONDS,
      )
    // Below API 31 expedited work is a foreground service, which needs a notification.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      request.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
    }
    return WorkManager.getInstance(context).enqueueUniqueWork(CHANGE_WORK, policy, request.build())
  }

  private fun save(context: Context, schedule: WallpaperSchedule) {
    ScheduleStore.write(context, schedule)
    ScheduledImages.deleteAllExcept(context, schedule.urls)
    plan(context, schedule)
    // Gets whatever could not be downloaded before.
    if (schedule.urls.isNotEmpty()) enqueuePrefetch(context)
  }

  private fun plan(context: Context, schedule: WallpaperSchedule) {
    if (schedule.urls.isEmpty()) {
      cancelPlannedChange(context)
      return
    }
    // No exact alarm, that needs a permission.
    alarmManager(context).setAndAllowWhileIdle(
      AlarmManager.RTC_WAKEUP,
      schedule.nextChangeAt,
      alarmIntent(context),
    )
    val delay = maxOf(0, schedule.nextChangeAt - System.currentTimeMillis())
    val backup = OneTimeWorkRequest.Builder(BackupWorker::class.java)
      .setInitialDelay(delay, TimeUnit.MILLISECONDS)
      .build()
    WorkManager.getInstance(context)
      .enqueueUniqueWork(BACKUP_WORK, ExistingWorkPolicy.REPLACE, backup)
      .await()
  }

  private fun enqueuePrefetch(context: Context) {
    val request = OneTimeWorkRequest.Builder(PrefetchWorker::class.java)
      .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
      .build()
    WorkManager.getInstance(context)
      .enqueueUniqueWork(PREFETCH_WORK, ExistingWorkPolicy.KEEP, request)
  }

  private fun stopEverything(context: Context) {
    WorkManager.getInstance(context).cancelUniqueWork(CHANGE_WORK).await()
    cancelPlannedChange(context)
  }

  private fun cancelPlannedChange(context: Context) {
    alarmManager(context).cancel(alarmIntent(context))
    val workManager = WorkManager.getInstance(context)
    workManager.cancelUniqueWork(BACKUP_WORK).await()
    workManager.cancelUniqueWork(PREFETCH_WORK).await()
  }

  private fun alarmManager(context: Context) =
    context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

  private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
    context,
    0,
    Intent(context, ScheduleReceiver::class.java),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
  )

  /** Waits until WorkManager has saved the request, so that it survives the process. */
  private fun Operation.await() {
    result.get()
  }
}
