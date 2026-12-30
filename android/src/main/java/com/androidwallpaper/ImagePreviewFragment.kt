package com.androidwallpaper

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Public with an empty constructor because FragmentManager re-creates it by reflection.
class ImagePreviewFragment : Fragment(R.layout.fragment_image_preview) {
  private val croppedImage: CroppedImageViewModel by activityViewModels()

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    val bitmap = croppedImage.bitmap
    val screen = WallpaperScreenType.fromName(arguments?.getString(ARG_SCREEN))
    if (bitmap == null || screen == null) {
      // The process was killed and restored, so the crop is gone: go back to the crop screen.
      parentFragmentManager.beginTransaction().remove(this).commit()
      return
    }

    view.findViewById<ImageView>(R.id.previewImage).setImageBitmap(bitmap)

    val backButton = view.findViewById<ImageButton>(R.id.fragmentBackButton)
    backButton.addSystemBarMargins()
    backButton.setOnClickListener { requireActivity().onBackPressedDispatcher.onBackPressed() }

    val setButton = view.findViewById<Button>(R.id.setWallpaperButton)
    setButton.addSystemBarMargins()
    setButton.setOnClickListener {
      setButton.isEnabled = false
      val appContext = requireContext().applicationContext
      // Changing the wallpaper can make Android recreate this screen, so use a scope that survives it.
      croppedImage.viewModelScope.launch {
        try {
          withContext(Dispatchers.IO) { WallpaperSetter.apply(appContext, bitmap, screen) }
          Toast.makeText(appContext, "Wallpaper Applied!", Toast.LENGTH_SHORT).show()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w("AndroidWallpaper", "Applying wallpaper failed", e)
          Toast.makeText(appContext, "Applying wallpaper failed!", Toast.LENGTH_SHORT).show()
          setButton.isEnabled = true
        }
      }
    }
  }

  companion object {
    private const val ARG_SCREEN = "whereToSetWallpaper"

    internal fun newInstance(screen: WallpaperScreenType) = ImagePreviewFragment().apply {
      arguments = Bundle().apply { putString(ARG_SCREEN, screen.name) }
    }
  }
}
