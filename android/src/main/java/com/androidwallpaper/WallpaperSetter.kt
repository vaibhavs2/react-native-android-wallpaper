package com.androidwallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.WorkerThread
import java.io.IOException

internal object WallpaperSetter {
  /** Blocks while the system encodes and stores the bitmap, so never call it on the main thread. */
  @WorkerThread
  fun apply(context: Context, bitmap: Bitmap, screen: WallpaperScreenType) {
    val id = WallpaperManager.getInstance(context).setBitmap(bitmap, null, true, screen.flags)
    if (id == 0) {
      throw IOException("The system refused to set the wallpaper")
    }
  }
}
