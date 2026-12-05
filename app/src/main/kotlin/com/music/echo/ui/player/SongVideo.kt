package echo.music.iad1tya.ui.player

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.utils.InnerTubeXResolver
import echo.music.iad1tya.utils.isInternetAvailable
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

private fun formatVideoTime(milliseconds: Long): String {
  val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
  return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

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
    // Only accept YouTube Music's official music-video catalog entries. Generic search
    // uploads do not carry enough ownership metadata to safely distinguish fan uploads.
    .filter { it.isVideoSong }
    .mapNotNull { v ->
      val vt = norm(v.title)
      if (vt.isBlank() || vt != t) return@mapNotNull null
      val lowerSong = title.lowercase()
      val lowerVideo = v.title.lowercase()
      if (REJECT_WORDS.any { lowerVideo.contains(it) && !lowerSong.contains(it) }) return@mapNotNull null
      if (wantedArtists.isEmpty()) return@mapNotNull null
      val officialArtistMatch = v.artists.any { artist -> norm(artist.name) in wantedArtists }
      if (!officialArtistMatch) return@mapNotNull null
      val videoDuration = v.duration ?: return@mapNotNull null
      if (durationSec <= 0 || abs(videoDuration - durationSec) > 15) return@mapNotNull null
      v to abs(videoDuration - durationSec)
    }
    .minByOrNull { it.second }
    ?.first
}

/**
 * Cinema Mode's inline video stage. It occupies the existing artwork area instead of opening
 * a separate dialog. Pattukal's existing audio player remains the playback authority.
 */
@Composable
fun CinemaSongVideo(mediaMetadata: MediaMetadata?, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val audioPlayer = LocalPlayerConnection.current?.player
  var state by remember(mediaMetadata?.id) { mutableStateOf<VideoState>(VideoState.Loading) }
  var fullscreen by remember(mediaMetadata?.id) { mutableStateOf(false) }

  LaunchedEffect(mediaMetadata?.id) {
    val metadata = mediaMetadata
    if (metadata == null) {
      state = VideoState.NotFound
      return@LaunchedEffect
    }
    state = VideoState.Loading
    if (!isInternetAvailable(context)) {
      state = VideoState.Offline
      return@LaunchedEffect
    }
    val artists = metadata.artists.map { it.name }
    val query = (metadata.title + " " + artists.firstOrNull().orEmpty()).trim()
    YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO)
      .onSuccess { result ->
        val match = pickMatchingVideo(result.items, metadata.title, artists, metadata.duration)
        state = if (match != null) VideoState.Found(match.id) else VideoState.NotFound
      }
      .onFailure { state = VideoState.Failed }
  }

  Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
    when (val current = state) {
      is VideoState.Found -> {
        if (!fullscreen) {
          NativeVideo(
            videoId = current.videoId,
            maxHeight = 1080,
            audioPlayer = audioPlayer,
            modifier = Modifier.fillMaxSize(),
          )
          TextButton(
            onClick = { fullscreen = true },
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
          ) {
            Text("Fullscreen", color = Color.White)
          }
        }
      }
      is VideoState.Loading -> CircularProgressIndicator(color = Color.White)
      else -> {
        val message = when (current) {
          is VideoState.Offline -> "Video needs an internet connection."
          is VideoState.NotFound -> "No official matching music video found."
          is VideoState.Failed -> "Couldn't check for an official video."
          else -> "Video unavailable."
        }
        Text(message, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
      }
    }
  }
  if (fullscreen && mediaMetadata != null) {
    SongVideoDialog(mediaMetadata = mediaMetadata, onDismiss = { fullscreen = false })
  }
}

// Adapted video-player architecture from BitChord (GPL-3.0): https://github.com/kushagrasinghx/BitChord
/**
 * Native video-only playback. Pattukal's existing player continues to provide audio;
 * this ExoPlayer follows its position and play state without replacing the music engine.
 */
@Composable
fun SongVideoDialog(mediaMetadata: MediaMetadata, onDismiss: () -> Unit) {
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current
  var state by remember { mutableStateOf<VideoState>(VideoState.Loading) }
  var quality by remember { mutableIntStateOf(1080) }
  var qualityMenu by remember { mutableStateOf(false) }
  var fullscreen by remember { mutableStateOf(false) }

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
      Modifier
        .then(if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
        .background(Color.Black)
        .padding(bottom = 8.dp),
    ) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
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
        Box {
          TextButton(onClick = { qualityMenu = true }) { Text("${quality}p") }
          DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
            listOf(480, 720, 1080, 1440).forEach { height ->
              DropdownMenuItem(
                text = { Text("${height}p") },
                onClick = { quality = height; qualityMenu = false },
              )
            }
          }
        }
        TextButton(onClick = { fullscreen = !fullscreen }) {
          Text(if (fullscreen) "Fit" else "Expand")
        }
        TextButton(onClick = onDismiss) { Text("Close") }
      }

      when (val current = state) {
        is VideoState.Found ->
          NativeVideo(
            videoId = current.videoId,
            maxHeight = quality,
            audioPlayer = playerConnection?.player,
            modifier = Modifier
              .fillMaxWidth()
              .then(if (fullscreen) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f)),
          )
        is VideoState.Loading ->
          Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        else -> {
          val message = when (current) {
            is VideoState.Offline -> "No internet connection. Connect and try again."
            is VideoState.NotFound -> "No matching music video was found for this song."
            is VideoState.Failed -> "Couldn't find the video. Please try again."
            else -> "The video is unavailable."
          }
          Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).padding(24.dp), contentAlignment = Alignment.Center) {
            Text(message, color = Color.White, textAlign = TextAlign.Center)
          }
        }
      }
    }
  }
}

@Composable
private fun NativeVideo(
  videoId: String,
  maxHeight: Int,
  audioPlayer: Player?,
  modifier: Modifier,
) {
  val context = LocalContext.current
  val videoPlayer = remember(context) {
    ExoPlayer.Builder(context.applicationContext).build().apply { volume = 0f }
  }
  var loading by remember(videoId, maxHeight) { mutableStateOf(true) }
  var errorMessage by remember(videoId, maxHeight) { mutableStateOf<String?>(null) }
  var currentPosition by remember(videoId) { mutableLongStateOf(0L) }
  var duration by remember(videoId) { mutableLongStateOf(0L) }
  var isVideoPlaying by remember(videoId) { mutableStateOf(false) }
  var userPaused by remember(videoId) { mutableStateOf(false) }

  DisposableEffect(videoPlayer) {
    val listener = object : Player.Listener {
      override fun onPlayerError(error: PlaybackException) {
        errorMessage = "Video playback failed: ${error.errorCodeName}"
      }
    }
    videoPlayer.addListener(listener)
    onDispose {
      videoPlayer.removeListener(listener)
      videoPlayer.release()
    }
  }

  LaunchedEffect(videoId, maxHeight, videoPlayer) {
    loading = true
    errorMessage = null
    try {
      val stream = withContext(Dispatchers.IO) {
        InnerTubeXResolver.extractVideo(videoId, maxHeight)
      }
      if (stream == null) {
        errorMessage = "No playable video stream is available for this video."
      } else {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
          .setDefaultRequestProperties(stream.headers)
        val mediaItem = MediaItem.Builder()
          .setUri(stream.url)
          .apply { if (stream.mimeType.isNotBlank()) setMimeType(stream.mimeType) }
          .build()
        val source = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem)
        videoPlayer.setMediaSource(source)
        videoPlayer.prepare()
        videoPlayer.seekTo(audioPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L)
      }
    } catch (error: Exception) {
      errorMessage = error.message?.takeIf { it.isNotBlank() } ?: "Unable to load this video."
    } finally {
      loading = false
    }
  }

  LaunchedEffect(videoPlayer, audioPlayer) {
    while (isActive) {
      val audio = audioPlayer
      if (audio == null) {
        if (!userPaused && videoPlayer.playbackState != Player.STATE_IDLE) videoPlayer.play()
      } else if (!audio.isPlaying || userPaused) {
        videoPlayer.pause()
        if (!userPaused && videoPlayer.playbackState != Player.STATE_IDLE &&
          abs(videoPlayer.currentPosition - audio.currentPosition) > 80L
        ) videoPlayer.seekTo(audio.currentPosition.coerceAtLeast(0L))
      } else if (videoPlayer.playbackState != Player.STATE_IDLE) {
        if (videoPlayer.playbackState != Player.STATE_BUFFERING) {
          val drift = videoPlayer.currentPosition - audio.currentPosition
          if (abs(drift) > 450L) videoPlayer.seekTo(audio.currentPosition.coerceAtLeast(0L))
          val speed = audio.playbackParameters.speed
          if (abs(videoPlayer.playbackParameters.speed - speed) > 0.02f) {
            videoPlayer.playbackParameters = PlaybackParameters(speed)
          }
        }
        videoPlayer.playWhenReady = true
      }
      currentPosition = videoPlayer.currentPosition.coerceAtLeast(0L)
      duration = videoPlayer.duration.takeIf { it > 0L } ?: 0L
      isVideoPlaying = videoPlayer.isPlaying
      delay(250L)
    }
  }

  Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
    AndroidView(
      modifier = Modifier.fillMaxSize(),
      factory = { viewContext ->
        PlayerView(viewContext).apply {
          player = videoPlayer
          useController = false
          resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
          setShutterBackgroundColor(android.graphics.Color.BLACK)
        }
      },
      update = { it.player = videoPlayer },
    )
    if (loading) CircularProgressIndicator()
    errorMessage?.let {
      Text(it, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
    }

    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
        .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
      Slider(
        value = currentPosition.toFloat().coerceIn(0f, duration.coerceAtLeast(1L).toFloat()),
        onValueChange = { requested ->
          val target = requested.toLong().coerceAtLeast(0L)
          videoPlayer.seekTo(target)
          audioPlayer?.seekTo(target)
          currentPosition = target
        },
        valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
        enabled = duration > 0L,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(formatVideoTime(currentPosition), color = Color.White)
        TextButton(onClick = {
          val target = (videoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
          videoPlayer.seekTo(target)
          audioPlayer?.seekTo(target)
        }) { Text("−10s", color = Color.White) }
        TextButton(onClick = {
          if (videoPlayer.isPlaying) {
            userPaused = true
            audioPlayer?.pause()
            videoPlayer.pause()
          } else {
            userPaused = false
            if (audioPlayer != null) audioPlayer.play() else videoPlayer.play()
          }
        }) { Text(if (isVideoPlaying) "Pause" else "Play", color = Color.White) }
        TextButton(onClick = {
          val end = duration.takeIf { it > 0L } ?: Long.MAX_VALUE
          val target = (videoPlayer.currentPosition + 10_000L).coerceAtMost(end)
          videoPlayer.seekTo(target)
          audioPlayer?.seekTo(target)
        }) { Text("+10s", color = Color.White) }
        Text(formatVideoTime(duration), color = Color.White)
      }
    }
  }
}
