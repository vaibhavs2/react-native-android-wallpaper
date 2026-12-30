package com.androidwallpaper

import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding

private val BAR_TYPES =
  WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()

/** Adds the system bar sizes to the margins set in the layout. */
internal fun View.addSystemBarMargins() {
  val params = layoutParams as ViewGroup.MarginLayoutParams
  val top = params.topMargin
  val bottom = params.bottomMargin
  onSystemBarInsets { bars ->
    updateLayoutParams<ViewGroup.MarginLayoutParams> {
      topMargin = top + bars.top
      bottomMargin = bottom + bars.bottom
    }
  }
}

internal fun View.addSystemBarPadding() {
  onSystemBarInsets { bars -> updatePadding(bars.left, bars.top, bars.right, bars.bottom) }
}

private fun View.onSystemBarInsets(apply: (Insets) -> Unit) {
  ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
    apply(insets.getInsets(BAR_TYPES))
    insets
  }
  // Views added after the first layout pass get no insets unless they ask.
  doOnAttach { ViewCompat.requestApplyInsets(it) }
}
