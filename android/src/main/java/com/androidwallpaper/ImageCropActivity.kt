package com.androidwallpaper

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import com.canhub.cropper.CropImageView
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Hands the cropped bitmap to the preview. It must not travel in fragment arguments: those are
 * written to saved instance state, which has a size limit far below a screen-sized bitmap.
 */
internal class CroppedImageViewModel : ViewModel() {
  var bitmap: Bitmap? = null
}

internal class ImageCropActivity : AppCompatActivity() {
  private val croppedImage: CroppedImageViewModel by viewModels()
  private lateinit var cropImageView: CropImageView
  private lateinit var screen: WallpaperScreenType
  private var loadingAnimator: ObjectAnimator? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    val imageUrl = intent.getStringExtra(EXTRA_IMAGE_URL)
    val requestedScreen = WallpaperScreenType.fromName(intent.getStringExtra(EXTRA_SCREEN))
    if (imageUrl == null || requestedScreen == null) {
      finish()
      return
    }
    screen = requestedScreen

    setContentView(R.layout.activity_image_crop)
    cropImageView = findViewById(R.id.cropImageView)
    val previewButton = findViewById<Button>(R.id.previewCroppedButton)
    val backButton = findViewById<ImageButton>(R.id.backButton)

    cropImageView.addSystemBarPadding()
    backButton.addSystemBarMargins()
    previewButton.addSystemBarMargins()

    val size = displaySize()
    cropImageView.setFixedAspectRatio(true)
    cropImageView.setAspectRatio(size.x, size.y)

    backButton.setOnClickListener { finish() }
    previewButton.setOnClickListener { showPreview() }

    // Android 16 no longer calls onBackPressed() for apps targeting SDK 36.
    onBackPressedDispatcher.addCallback(this) {
      if (!closePreview()) finish()
    }

    loadImage(imageUrl, previewButton)
  }

  private fun loadImage(imageUrl: String, previewButton: Button) {
    startLoadingAnimation()
    lifecycleScope.launch {
      try {
        val bitmap = withContext(Dispatchers.IO) {
          ImageLoader.load(applicationContext, imageUrl)
        }
        cropImageView.setImageBitmap(bitmap)
        previewButton.isEnabled = true
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Image failed to load", e)
        showError("Image failed to load, try again!")
      } catch (e: OutOfMemoryError) {
        Log.w(TAG, "Image is too large", e)
        showError("Image is too large!")
      } finally {
        stopLoadingAnimation()
      }
    }
  }

  private fun showPreview() {
    val bitmap = cropImageView.getCroppedImage()
    if (bitmap == null) {
      showError("Something wrong happened, try later please!")
      return
    }
    croppedImage.bitmap = bitmap
    supportFragmentManager.beginTransaction()
      .setCustomAnimations(android.R.animator.fade_in, android.R.animator.fade_out)
      .replace(R.id.previewFragment, ImagePreviewFragment.newInstance(screen))
      .commit()
  }

  private fun closePreview(): Boolean {
    val preview = supportFragmentManager.findFragmentById(R.id.previewFragment) ?: return false
    supportFragmentManager.beginTransaction().remove(preview).commit()
    return true
  }

  private fun showError(message: String) {
    Snackbar.make(findViewById(R.id.screen_layout), message, Snackbar.LENGTH_LONG)
      .setTextColor(Color.RED)
      .show()
  }

  private fun startLoadingAnimation() {
    loadingAnimator =
      ObjectAnimator.ofFloat(cropImageView, View.ALPHA, .2f, .9f, .4f, .8f, .2f).apply {
        duration = 3000
        repeatCount = ValueAnimator.INFINITE
        start()
      }
  }

  private fun stopLoadingAnimation() {
    loadingAnimator?.cancel()
    loadingAnimator = null
    cropImageView.alpha = 1f
  }

  @Suppress("DEPRECATION") // The replacement needs API 30.
  private fun displaySize(): Point = Point().also { windowManager.defaultDisplay.getRealSize(it) }

  companion object {
    private const val TAG = "AndroidWallpaper"
    private const val EXTRA_IMAGE_URL = "imageUrl"
    private const val EXTRA_SCREEN = "whichScreen"

    fun createIntent(context: Context, imageUrl: String, whichScreen: String): Intent =
      Intent(context, ImageCropActivity::class.java)
        .putExtra(EXTRA_IMAGE_URL, imageUrl)
        .putExtra(EXTRA_SCREEN, whichScreen)
  }
}
