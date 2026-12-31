package com.androidwallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives the alarm. A receiver may only run for a few seconds, so the work happens elsewhere. */
internal class ScheduleReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    // Keeps the process alive until WorkManager has saved the request.
    val pending = goAsync()
    WallpaperScheduler.enqueueChange(context).result.addListener({ pending.finish() }, Runnable::run)
  }
}
