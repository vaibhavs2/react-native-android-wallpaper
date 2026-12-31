package com.androidwallpaper

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import java.io.IOException
import java.util.Calendar

internal enum class WallpaperFrequency(val days: Int) {
  DAILY(1),
  WEEKLY(7);

  companion object {
    fun fromName(name: String?): WallpaperFrequency? = entries.find { it.name == name }
  }
}

internal data class WallpaperSchedule(
  val id: String,
  /** URLs that still have to be set, the next one first. */
  val urls: List<String>,
  val frequency: WallpaperFrequency,
  val screen: WallpaperScreenType,
  val total: Int,
  /** 1-based position of the wallpaper set last, 0 before the first. */
  val current: Int,
  /** When the current wallpaper has had its turn. That is the end once [urls] is empty. */
  val nextChangeAt: Long,
) {
  val endsAt: Long
    get() = if (urls.isEmpty()) nextChangeAt else changeTimeAfter(nextChangeAt, urls.size)

  fun isActive(now: Long): Boolean = urls.isNotEmpty() || now < endsAt

  /** Removes the URL at [index], which was set, and the ones before it, which could not be. */
  fun afterChange(index: Int, now: Long): WallpaperSchedule = copy(
    urls = urls.drop(index + 1),
    current = total - urls.size + index + 1,
    nextChangeAt = changeTimeAfter(now),
  )

  /** For when none of the images can ever be set. */
  fun withoutUrls(): WallpaperSchedule = copy(urls = emptyList())

  /** Keeps the URLs and tries them again at the next change time. */
  fun postponed(now: Long): WallpaperSchedule = copy(nextChangeAt = changeTimeAfter(now))

  /**
   * The next 1 AM on the phone's clock, or for a weekly schedule the one six days after that.
   * Counts from when a change really ran, so changes never come in a burst after the phone was off.
   *
   * Works with calendar days, because a day with a clock change does not have 24 hours.
   */
  private fun changeTimeAfter(time: Long, changes: Int = 1): Long =
    Calendar.getInstance().run {
      timeInMillis = time
      val daysUntilNext = if (get(Calendar.HOUR_OF_DAY) < CHANGE_HOUR) 0 else 1
      add(Calendar.DAY_OF_MONTH, daysUntilNext + changes * frequency.days - 1)
      set(Calendar.HOUR_OF_DAY, CHANGE_HOUR)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      timeInMillis
    }

  private companion object {
    const val CHANGE_HOUR = 1
  }
}

/** Not synchronized: [WallpaperScheduler] is the only one that writes. */
internal object ScheduleStore {
  private const val FILE = "com.androidwallpaper.schedule"
  private const val ID = "id"
  private const val URLS = "urls"
  private const val FREQUENCY = "frequency"
  private const val SCREEN = "screen"
  private const val TOTAL = "total"
  private const val CURRENT = "current"
  private const val NEXT_CHANGE_AT = "nextChangeAt"

  fun read(context: Context): WallpaperSchedule? {
    val prefs = prefs(context)
    val urls = JSONArray(prefs.getString(URLS, null) ?: return null)
    return WallpaperSchedule(
      id = prefs.getString(ID, null) ?: return null,
      urls = List(urls.length()) { urls.getString(it) },
      frequency = WallpaperFrequency.fromName(prefs.getString(FREQUENCY, null)) ?: return null,
      screen = WallpaperScreenType.fromName(prefs.getString(SCREEN, null)) ?: return null,
      total = prefs.getInt(TOTAL, 0),
      current = prefs.getInt(CURRENT, 0),
      nextChangeAt = prefs.getLong(NEXT_CHANGE_AT, 0),
    )
  }

  fun write(context: Context, schedule: WallpaperSchedule) = commit(context) {
    putString(ID, schedule.id)
    putString(URLS, JSONArray(schedule.urls).toString())
    putString(FREQUENCY, schedule.frequency.name)
    putString(SCREEN, schedule.screen.name)
    putInt(TOTAL, schedule.total)
    putInt(CURRENT, schedule.current)
    putLong(NEXT_CHANGE_AT, schedule.nextChangeAt)
  }

  fun clear(context: Context) = commit(context) { clear() }

  /** commit() instead of apply(), because the process can be killed right after a change. */
  private fun commit(context: Context, edit: SharedPreferences.Editor.() -> Unit) {
    if (!prefs(context).edit().apply(edit).commit()) {
      throw IOException("The wallpaper schedule could not be saved")
    }
  }

  private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
