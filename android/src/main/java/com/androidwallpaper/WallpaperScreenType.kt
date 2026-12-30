package com.androidwallpaper

import android.app.WallpaperManager

internal enum class WallpaperScreenType(val flags: Int) {
  LOCK(WallpaperManager.FLAG_LOCK),
  HOME(WallpaperManager.FLAG_SYSTEM),
  BOTH(WallpaperManager.FLAG_LOCK or WallpaperManager.FLAG_SYSTEM);

  companion object {
    fun fromName(name: String?): WallpaperScreenType? = entries.find { it.name == name }
  }
}
