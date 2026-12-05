package echo.music.iad1tya.ui.player

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.utils.isInternetAvailable
import kotlin.math.abs

/**
 * "Watch video" for the current song.
 *
 * The matching music video is found with a normal YouTube Music video search, then played with
 * YouTube's official embedded player (the IFrame API inside a WebView). No stream URLs are
 * extracted, so YouTube's own playback rules apply: if a video's owner disallows embedding, the
 * embed reports an error and we offer "Open in YouTube" instead of working around it.
 *
 * Pattukal's audio is paused while the video plays and resumed on close if it was playing.
 */
private sealed interface VideoState {
  data object Loading : VideoState
  data class Found(val videoId: String) : VideoState
  data object NotFound : VideoState
  data object Offline : VideoState
  data object Failed : VideoState
}

private val NOISE =
  Regex(
    "\\(.*?\\)|\\[.*?]|official|music video|lyric video|lyrics|audio|video song|full video|hd|4k|mv",
    RegexOption.IGNORE_CASE,
  )

private fun norm(s: String): String =
  s.replace(NOISE, " ").lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim().replace(Regex("\\s+"), " ")

private val REJECT_WORDS = listOf("cover", "karaoke", "reaction", "remix", "slowed", "reverb", "live", "instrumental")

/**
 * Picks the search result that is really this song's video, or null. A candidate must contain the
 * song title, mention one of the song's artists, and (when both lengths are known) be within 30 s of
 * the song's length. Covers, karaoke, remixes and live versions are rejected unless the song itself
 * is one. Returning null is deliberate: no video is better than the wrong video.
 */
internal fun pickMatchingVideo(
  items: List<com.music.innertube.models.YTItem>,
  title: String,
  artists: List<String>,
  durationSec: Int,
): SongItem? {
  val t = norm(title)
  if (t.isBlank()) return null
  val wantedArtists = artists.map { norm(it) }.filter { it.isNotBlank() && it != "unknown artist" }
  return items
    .filterIsInstance<SongItem>()
    .mapNotNull { v ->
      val vt = norm(v.title)
      if (!(vt.contains(t) || t.contains(vt)) || vt.isBlank()) return@mapNotNull null
      val lowerSong = title.lowercase()
      val lowerVideo = v.title.lowercase()
      if (REJECT_WORDS.any { lowerVideo.contains(it) && !lowerSong.contains(it) }) return@mapNotNull null
      if (wantedArtists.isNotEmpty()) {
        val haystack = vt + " " + v.artists.joinToString(" ") { norm(it.name) }
        if (wantedArtists.none { haystack.contains(it) }) return@mapNotNull null
      }
      val diff = if (durationSec > 0 && v.duration != null) abs(v.duration!! - durationSec) else 0
      if (diff > 30) return@mapNotNull null
      // Prefer real video entries, then the closest length.
      v to (diff + if (v.isVideoSong) 0 else 15)
    }
    .minByOrNull { it.second }
    ?.first
}

@Composable
fun SongVideoDialog(mediaMetadata: MediaMetadata, onDismiss: () -> Unit) {
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current
  var state by remember { mutableStateOf<VideoState>(VideoState.Loading) }
  var embedError by remember { mutableStateOf(false) }

  // Pause Pattukal while the video plays; resume afterwards only if it was playing.
  val wasPlaying = remember { playerConnection?.player?.isPlaying == true }
  LaunchedEffect(Unit) { if (wasPlaying) playerConnection?.player?.pause() }
  DisposableEffect(Unit) {
    onDispose { if (wasPlaying) playerConnection?.player?.play() }
  }

  LaunchedEffect(mediaMetadata.id) {
    state = VideoState.Loading
    if (!isInternetAvailable(context)) {
      state = VideoState.Offline
      return@LaunchedEffect
    }
    val artistNames = mediaMetadata.artists.map { it.name }
    val query = (mediaMetadata.title + " " + artistNames.firstOrNull().orEmpty()).trim()
    YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO)
      .onSuccess { result ->
        val match = pickMatchingVideo(result.items, mediaMetadata.title, artistNames, mediaMetadata.duration)
        state = if (match != null) VideoState.Found(match.id) else VideoState.NotFound
      }
      .onFailure { state = VideoState.Failed }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Column(
      Modifier.fillMaxWidth().background(Color.Black).padding(bottom = 12.dp),
    ) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          mediaMetadata.title,
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          maxLines = 1,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onDismiss) { Text("Close") }
      }

      val current = state
      when {
        current is VideoState.Found && !embedError ->
          EmbeddedVideo(
            videoId = current.videoId,
            onEmbedError = { embedError = true },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
          )
        current is VideoState.Loading ->
          Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        else -> {
          val message =
            when {
              current is VideoState.Offline -> "No internet connection. Connect and try again."
              current is VideoState.NotFound -> "No matching music video was found for this song."
              current is VideoState.Found -> "This video can't be played inside the app."
              else -> "Couldn't load the video. Please try again."
            }
          Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(message, color = Color.White, textAlign = TextAlign.Center)
            if (current is VideoState.Found) {
              Spacer(Modifier.height(8.dp))
              TextButton(
                onClick = {
                  context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${current.videoId}"))
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                }
              ) {
                Text("Open in YouTube")
              }
            }
          }
        }
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun EmbeddedVideo(videoId: String, onEmbedError: () -> Unit, modifier: Modifier) {
  val html =
    remember(videoId) {
      """
      <html><body style="margin:0;background:#000">
      <div id="p"></div>
      <script src="https://www.youtube.com/iframe_api"></script>
      <script>
        function onYouTubeIframeAPIReady() {
          new YT.Player('p', {
            width: '100%', height: '100%', videoId: '$videoId',
            playerVars: { autoplay: 1, playsinline: 1, rel: 0, modestbranding: 1 },
            events: { onError: function(e) { Android.onError(e.data); } }
          });
        }
      </script>
      </body></html>
      """.trimIndent()
    }

  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      WebView(ctx).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        setBackgroundColor(android.graphics.Color.BLACK)
        addJavascriptInterface(
          object {
            @JavascriptInterface
            fun onError(@Suppress("UNUSED_PARAMETER") code: Int) {
              post { onEmbedError() }
            }
          },
          "Android",
        )
        // Keep the embed on YouTube: no navigation anywhere else inside the app.
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
              val host = request.url.host.orEmpty()
              return !(host.endsWith("youtube.com") || host.endsWith("ytimg.com") || host.endsWith("youtube-nocookie.com"))
            }
          }
        loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null)
      }
    },
    onRelease = { it.destroy() },
  )
}
