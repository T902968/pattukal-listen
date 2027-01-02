package echo.music.iad1tya.ui.component

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import echo.music.iad1tya.R
import kotlinx.coroutines.delay

/** The intro is cut at this point so the app opens after about 5 s; the clip itself runs 5.9 s. */
private const val INTRO_CUT_MS = 5000L

/** Safety net only: if the clip never starts, the app still opens. */
private const val INTRO_FALLBACK_MS = 7000L

/**
 * Startup intro: plays the supplied brand clip (PAATTUKAL with stems and roses growing out of the letters, then
 * withering) exactly as made, silent, on black. Tapping is handled by the startup screen; the clip ending or the
 * 5 s cut also opens the app. Stored as res/raw/startup_intro.mp4 (1080x1920, about 1 MB, silent).
 */
@Composable
fun PattukalBrandIntro(modifier: Modifier = Modifier) {
  LaunchedEffect(Unit) {
    delay(INTRO_FALLBACK_MS)
    PattukalStartup.skip.value = true
  }
  IntroImmersive()
  // The clip is 1080x1920. It is scaled to cover the whole screen (centre-crop, never stretched): on a taller phone
  // only a sliver of black at the sides is cropped, and the word and flowers stay inside the visible area.
  BoxWithConstraints(modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black), contentAlignment = Alignment.Center) {
    val scale = maxOf(maxWidth.value / 1080f, maxHeight.value / 1920f)
    AndroidView(
      modifier = Modifier.requiredWidth((1080f * scale).dp).requiredHeight((1920f * scale).dp),
      factory = { ctx -> IntroTextureView(ctx) },
      onRelease = { it.release() },
    )
  }
}

/**
 * Plays the clip on a TextureView rather than a VideoView. A VideoView draws on its own surface, which disappears
 * when an ancestor is drawn with an alpha layer (the startup screen fades out that way), so the clip never showed.
 */
private class IntroTextureView(context: android.content.Context) :
  android.view.TextureView(context), android.view.TextureView.SurfaceTextureListener {
  private var player: android.media.MediaPlayer? = null

  init {
    surfaceTextureListener = this
    isOpaque = true
  }

  override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
    runCatching {
      val mp = android.media.MediaPlayer()
      player = mp
      val afd = resources.openRawResourceFd(R.raw.startup_intro)
      mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
      afd.close()
      mp.setSurface(android.view.Surface(st))
      mp.setVolume(0f, 0f)
      mp.isLooping = false
      mp.setOnPreparedListener {
        it.start()
        // The 5 s runs from the first frame, not from when the screen opened, so the whole clip is seen.
        postDelayed({ PattukalStartup.skip.value = true }, INTRO_CUT_MS)
      }
      mp.setOnCompletionListener { PattukalStartup.skip.value = true }
      mp.setOnErrorListener { _, _, _ ->
        // A clip that can't play must never hold the app back.
        PattukalStartup.skip.value = true
        true
      }
      mp.prepareAsync()
    }.onFailure { PattukalStartup.skip.value = true }
  }

  override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {}

  override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
    release()
    return true
  }

  override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}

  fun release() {
    runCatching { player?.release() }
    player = null
  }
}

/** Hides the status and navigation bars while the intro is up, so it really covers the whole screen. */
@Composable
private fun IntroImmersive() {
  val view = androidx.compose.ui.platform.LocalView.current
  androidx.compose.runtime.DisposableEffect(view) {
    var ctx = view.context
    while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) ctx = ctx.baseContext
    val window = (ctx as? android.app.Activity)?.window
    val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
    controller?.systemBarsBehavior =
      androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
    // Draw into the camera-cutout area too, so no strip is left at the top or sides in landscape.
    val oldCutout = if (Build.VERSION.SDK_INT >= 28) window?.attributes?.layoutInDisplayCutoutMode else null
    if (Build.VERSION.SDK_INT >= 28 && window != null) {
      window.attributes = window.attributes.also { it.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
    }
    onDispose {
      controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
      if (Build.VERSION.SDK_INT >= 28 && window != null && oldCutout != null) {
        window.attributes = window.attributes.also { it.layoutInDisplayCutoutMode = oldCutout }
      }
    }
  }
}
