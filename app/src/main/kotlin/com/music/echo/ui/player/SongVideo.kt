package echo.music.iad1tya.ui.player

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.utils.InnerTubeXResolver
import echo.music.iad1tya.utils.isInternetAvailable
import echo.music.iad1tya.utils.rememberLitePerformance
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface VideoState {
  data object Loading : VideoState
  data class Found(val videoId: String) : VideoState
  data object NotFound : VideoState
  data object Offline : VideoState
  data object Failed : VideoState
}

/** How the picture sits in the stage. None of them stretch the video. */
internal enum class VideoFit {
  /** The whole video is visible, letterboxed when its shape differs from the stage. */
  FIT,
  /** Edge to edge: scaled uniformly until the stage is covered, cropping the overflow. */
  FILL,
  /** Fit, plus the viewer's own pinch zoom and pan. */
  ZOOM,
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
  val wantedTitle = norm(title)
  if (wantedTitle.isBlank()) return null
  val wantedArtists = artists.map(::norm).filter { it.isNotBlank() && it != "unknown artist" }

  return items
    .filterIsInstance<SongItem>()
    .mapNotNull { video ->
      val rawTitle = video.title.lowercase()
      // Do not require OMV: genuine song videos and distributor uploads may lack that label.
      if (REJECT_WORDS.any { Regex("""\\b${Regex.escape(it)}\\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawTitle) }) {
        return@mapNotNull null
      }

      val videoTitle = norm(video.title)
      if (videoTitle.isBlank()) return@mapNotNull null
      val exactTitle = videoTitle == wantedTitle
      val titleMatch = exactTitle ||
        videoTitle.startsWith("$wantedTitle ") ||
        videoTitle.endsWith(" $wantedTitle") ||
        videoTitle.contains(" $wantedTitle ") ||
        wantedTitle.contains(" $videoTitle ")
      if (!titleMatch) return@mapNotNull null

      val videoArtists = video.artists.map { norm(it.name) }.filter(String::isNotBlank)
      val artistMatch = wantedArtists.isEmpty() || videoArtists.isEmpty() || wantedArtists.any { wanted ->
        videoArtists.any { actual -> actual == wanted || actual.contains(wanted) || wanted.contains(actual) }
      }
      if (!artistMatch) return@mapNotNull null

      val videoDuration = video.duration
      val durationDiff = if (durationSec > 0 && videoDuration != null) abs(videoDuration - durationSec) else 45
      if (durationSec > 0 && videoDuration != null && durationDiff > 60) return@mapNotNull null

      // Prefer exact title, matching artist and duration; official/OMV hints rank higher.
      val officialHint = listOf("official", "music video", "video song", "full video").any { it in rawTitle }
      val omvHint = video.musicVideoType?.endsWith("_OMV") == true
      val score =
        (if (exactTitle) 0 else 12) +
          (if (videoArtists.isNotEmpty() && artistMatch) 0 else 10) +
          durationDiff +
          (if (officialHint) -15 else 0) +
          (if (omvHint) -25 else 0)
      video to score
    }
    .minByOrNull { it.second }
    ?.first
}

// Adapted video-player architecture from BitChord (GPL-3.0): https://github.com/kushagrasinghx/BitChord
/**
 * Everything Cinema mode's Video stage needs: one silent, video-only Media3 ExoPlayer plus the
 * state around it. It never touches Pattukal's music player: the music keeps its own queue,
 * timeline, sound and play state while this plays the picture on its own clock. The session lives
 * above the stage in the tree, so moving the stage between inline and fullscreen keeps playing.
 */
@Stable
internal class CinemaVideoSession(val player: ExoPlayer) {
  var lookup by mutableStateOf<VideoState>(VideoState.Loading)
  var stream by mutableStateOf<InnerTubeXResolver.VideoStream?>(null)

  /** [AUTO], or a height the source really offers (taken from [InnerTubeXResolver.VideoStream.availableHeights]). */
  var requestedHeight by mutableIntStateOf(AUTO)
  /** Auto never goes above this; lowered when Auto has to back off after errors or stalls. */
  var autoCeiling by mutableIntStateOf(Int.MAX_VALUE)
  var retryNonce by mutableIntStateOf(0)

  var fit by mutableStateOf(VideoFit.FIT)
  var loading by mutableStateOf(true)
  var buffering by mutableStateOf(false)
  var isPlaying by mutableStateOf(false)
  var wantsPlay by mutableStateOf(true)
  var ended by mutableStateOf(false)
  var errorMessage by mutableStateOf<String?>(null)
  var notice by mutableStateOf<String?>(null)

  /** Display size of the picture actually being decoded; 0 until the first frame size is known. */
  var videoWidth by mutableIntStateOf(0)
  var videoHeight by mutableIntStateOf(0)

  internal var loadedVideoId: String? = null
  private var userPaused = false
  private var hasPlayedOnce = false
  private var fallbackCount = 0
  private var lastSeekAt = 0L
  private var rebufferTimes = listOf<Long>()

  fun resetForNewSong() {
    player.stop()
    player.clearMediaItems()
    lookup = VideoState.Loading
    stream = null
    requestedHeight = AUTO
    autoCeiling = Int.MAX_VALUE
    loading = true
    buffering = false
    ended = false
    errorMessage = null
    notice = null
    videoWidth = 0
    videoHeight = 0
    loadedVideoId = null
    userPaused = false
    hasPlayedOnce = false
    fallbackCount = 0
    rebufferTimes = emptyList()
  }

  fun togglePlay() {
    when {
      ended -> {
        userPaused = false
        player.seekTo(0L)
        player.play()
      }
      player.playWhenReady -> {
        userPaused = true
        player.pause()
      }
      else -> {
        userPaused = false
        player.play()
      }
    }
  }

  fun seekBy(deltaMs: Long) {
    val end = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
    seekTo((player.currentPosition + deltaMs).coerceIn(0L, end))
  }

  fun seekTo(positionMs: Long) {
    lastSeekAt = SystemClock.elapsedRealtime()
    player.seekTo(positionMs.coerceAtLeast(0L))
  }

  fun retry() {
    errorMessage = null
    fallbackCount = 0
    retryNonce++
  }

  internal fun applyUserPause() {
    player.playWhenReady = !userPaused
  }

  internal fun onPlayerStateChanged(playbackState: Int) {
    buffering = playbackState == Player.STATE_BUFFERING
    ended = playbackState == Player.STATE_ENDED
    if (playbackState == Player.STATE_READY) loading = false
    if (playbackState == Player.STATE_BUFFERING && hasPlayedOnce) noteRebuffer()
  }

  internal fun onPlayingChanged(playing: Boolean) {
    isPlaying = playing
    if (playing) hasPlayedOnce = true
  }

  internal fun onVideoSize(size: VideoSize) {
    if (size.width > 0 && size.height > 0) {
      // Anamorphic sources report a pixel ratio; the picture's real shape needs it.
      videoWidth = (size.width * size.pixelWidthHeightRatio).toInt().coerceAtLeast(1)
      videoHeight = size.height
    }
  }

  /** The source refused or failed: step Auto down to the next real height before giving up. */
  internal fun onPlayerFailure(error: PlaybackException) {
    InnerTubeXResolver.onVideoRefused()
    val current = stream?.height ?: 0
    val lower = stream?.availableHeights?.filter { it < current }?.maxOrNull()
    when {
      requestedHeight != AUTO -> {
        notice = "${requestedHeight}p couldn't be played. Back to Auto."
        requestedHeight = AUTO
        if (lower != null) autoCeiling = lower
      }
      lower != null && fallbackCount < 3 -> {
        fallbackCount++
        autoCeiling = lower
      }
      else -> {
        loading = false
        errorMessage = "Video playback failed (${error.errorCodeName})."
      }
    }
  }

  /** Three stalls inside 45 s (seeks excluded) mean the connection can't carry this height. */
  private fun noteRebuffer() {
    val now = SystemClock.elapsedRealtime()
    if (now - lastSeekAt < 3_000L) return
    rebufferTimes = (rebufferTimes + now).filter { now - it <= 45_000L }
    if (requestedHeight != AUTO || rebufferTimes.size < 3) return
    val current = stream?.height ?: return
    val lower = stream?.availableHeights?.filter { it < current }?.maxOrNull() ?: return
    rebufferTimes = emptyList()
    notice = "Connection is slow — Auto moved to ${lower}p."
    autoCeiling = lower
  }

  internal suspend fun load(videoId: String, autoCap: Int) {
    loading = true
    errorMessage = null
    ended = false
    val resumeAt = if (loadedVideoId == videoId) player.currentPosition.coerceAtLeast(0L) else 0L
    val cap = if (requestedHeight != AUTO) requestedHeight else minOf(autoCap, autoCeiling)
    val resolved =
      try {
        withContext(Dispatchers.IO) { InnerTubeXResolver.extractVideo(videoId, cap) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        errorMessage = e.message?.takeIf { it.isNotBlank() } ?: "Unable to load this video."
        loading = false
        return
      }
    if (resolved == null) {
      errorMessage = "No playable video stream is available for this video."
      loading = false
      return
    }
    stream = resolved
    val dataSourceFactory = DefaultHttpDataSource.Factory().setDefaultRequestProperties(resolved.headers)
    val mediaItem =
      MediaItem.Builder()
        .setUri(resolved.url)
        .apply { if (resolved.mimeType.isNotBlank()) setMimeType(resolved.mimeType) }
        .build()
    // Re-buffering caused by switching quality is not a connection stall.
    lastSeekAt = SystemClock.elapsedRealtime()
    player.setMediaSource(ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem), resumeAt)
    player.prepare()
    applyUserPause()
    loadedVideoId = videoId
  }

  companion object {
    const val AUTO = 0
  }
}

/** Auto never asks for more than this: what the connection and the device can carry steadily. */
private fun autoCap(context: Context, lite: Boolean): Int {
  val activityManager = context.getSystemService(ActivityManager::class.java)
  val connectivity = context.getSystemService(ConnectivityManager::class.java)
  val metered = connectivity?.isActiveNetworkMetered ?: false
  return when {
    lite || activityManager?.isLowRamDevice == true -> 480
    metered -> 720
    else -> 1080
  }
}

/**
 * Creates the video session for Cinema mode's Video stage and owns its lifetime: the player is
 * built here, paused when the app stops, and released as soon as this leaves composition.
 */
@Composable
internal fun rememberCinemaVideoSession(mediaMetadata: MediaMetadata?): CinemaVideoSession {
  val context = LocalContext.current
  val lite = rememberLitePerformance()
  val session =
    remember {
      val loadControl =
        if (lite) DefaultLoadControl.Builder().setBufferDurationsMs(5_000, 15_000, 1_500, 3_000).build()
        else DefaultLoadControl()
      val player =
        ExoPlayer.Builder(context.applicationContext).setLoadControl(loadControl).build().apply {
          volume = 0f // video-only; sound is the music player's job
          playWhenReady = true
        }
      CinemaVideoSession(player)
    }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(session, lifecycleOwner) {
    val player = session.player
    val listener =
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) = session.onPlayerStateChanged(playbackState)

        override fun onIsPlayingChanged(isPlaying: Boolean) = session.onPlayingChanged(isPlaying)

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          session.wantsPlay = playWhenReady
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) = session.onVideoSize(videoSize)

        override fun onPlayerError(error: PlaybackException) = session.onPlayerFailure(error)
      }
    player.addListener(listener)

    // Leaving the app pauses the picture instead of decoding in the background.
    var resumeOnStart = false
    fun onLifecycle(event: Lifecycle.Event) {
      if (event == Lifecycle.Event.ON_STOP) {
        resumeOnStart = player.isPlaying
        player.pause()
      } else if (event == Lifecycle.Event.ON_START && resumeOnStart) {
        resumeOnStart = false
        player.play()
      }
    }
    val observer = LifecycleEventObserver { _, event -> onLifecycle(event) }
    lifecycleOwner.lifecycle.addObserver(observer)

    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      player.removeListener(listener)
      player.release()
    }
  }

  // Find the video for the current song; a new song starts a fresh lookup and a fresh zoom.
  LaunchedEffect(mediaMetadata?.id) {
    session.resetForNewSong()
    val metadata = mediaMetadata
    if (metadata == null) {
      session.lookup = VideoState.NotFound
      return@LaunchedEffect
    }
    if (!isInternetAvailable(context)) {
      session.lookup = VideoState.Offline
      return@LaunchedEffect
    }
    val artists = metadata.artists.map { it.name }
    val baseQuery = (metadata.title + " " + artists.firstOrNull().orEmpty()).trim()
    // Search broadly because many genuine song videos are not tagged as OMV.
    val queries = listOf(
      "$baseQuery official music video",
      "$baseQuery music video",
      "$baseQuery video song",
      "$baseQuery full video",
      baseQuery,
    ).distinct()
    val candidates = linkedMapOf<String, com.music.innertube.models.YTItem>()
    var searchSucceeded = false
    for (query in queries) {
      YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO).onSuccess { page ->
        searchSucceeded = true
        page.items.forEach { item -> candidates.putIfAbsent(item.id, item) }
      }
    }
    val match = pickMatchingVideo(candidates.values.toList(), metadata.title, artists, metadata.duration)
    session.lookup = when {
      match != null -> VideoState.Found(match.id)
      searchSucceeded -> VideoState.NotFound
      else -> VideoState.Failed
    }
  }

  // (Re)load the stream when the video, the chosen quality or Auto's ceiling changes.
  val videoId = (session.lookup as? VideoState.Found)?.videoId
  LaunchedEffect(videoId, session.requestedHeight, session.autoCeiling, session.retryNonce) {
    if (videoId != null) session.load(videoId, autoCap(context, lite))
  }

  return session
}
