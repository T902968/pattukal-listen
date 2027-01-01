package echo.music.iad1tya.ui.component

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import echo.music.iad1tya.R
import kotlinx.coroutines.delay

/** The intro is cut at this point so the app opens after about 5 s; the clip itself runs 5.9 s. */
private const val INTRO_CUT_MS = 4950L

/**
 * Startup intro: plays the supplied brand clip (PAATTUKAL with stems and roses growing out of the letters, then
 * withering) exactly as made, silent, on black. Tapping is handled by the startup screen; the clip ending or the
 * 5 s cut also opens the app. Stored as res/raw/startup_intro.mp4 (1080x1080, about 1.7 MB).
 */
@Composable
fun PattukalBrandIntro(modifier: Modifier = Modifier) {
  LaunchedEffect(Unit) {
    delay(INTRO_CUT_MS)
    PattukalStartup.skip.value = true
  }
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    AndroidView(
      modifier = Modifier.fillMaxWidth().aspectRatio(1f),
      factory = { ctx ->
        VideoView(ctx).apply {
          setVideoURI(Uri.parse("android.resource://${ctx.packageName}/${R.raw.startup_intro}"))
          setOnPreparedListener { mp ->
            mp.isLooping = false
            mp.setVolume(0f, 0f)
            start()
          }
          setOnCompletionListener { PattukalStartup.skip.value = true }
          setOnErrorListener { _, _, _ ->
            // A clip that can't play must never hold the app back.
            PattukalStartup.skip.value = true
            true
          }
        }
      },
      onRelease = { it.stopPlayback() },
    )
  }
}
