package echo.music.iad1tya.ui.screens.explore

import android.app.ActivityManager
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.utils.InnerTubeXResolver
import echo.music.iad1tya.utils.rememberLitePerformance
import echo.music.iad1tya.viewmodels.ExploreShort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** Length of the looped "best part" window. */
private const val WINDOW_MS = 25_000L

/** Where in the song the best part is assumed to start, as a fraction of its duration. */
private const val BEST_PART_FRACTION = 0.40

/**
 * Full-screen vertical music-video pager. A single ExoPlayer is reused for every page and released
 * when this leaves composition. [onUnavailable] is called for a video whose stream can't be
 * resolved or played so it can be removed from Explore.
 */
@Composable
fun ExploreShortsPlayer(
  shorts: List<ExploreShort>,
  startIndex: Int,
  musicPlayer: Player,
  onUnavailable: (String) -> Unit,
  onClose: () -> Unit,
) {
  Dialog(
    onDismissRequest = onClose,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
        dismissOnClickOutside = false,
      ),
  ) {
    ShortsPlayerContent(shorts, startIndex, musicPlayer, onUnavailable, onClose)
  }
}

@Composable
private fun ShortsPlayerContent(
  shorts: List<ExploreShort>,
  startIndex: Int,
  musicPlayer: Player,
  onUnavailable: (String) -> Unit,
  onClose: () -> Unit,
) {
  val context = LocalContext.current
  val lite = rememberLitePerformance()
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentShorts by rememberUpdatedState(shorts)
  val reportUnavailable by rememberUpdatedState(onUnavailable)

  val pagerState =
    rememberPagerState(initialPage = startIndex.coerceIn(0, (shorts.size - 1).coerceAtLeast(0))) {
      currentShorts.size
    }
  val current = shorts.getOrNull(pagerState.settledPage)
  val currentId by rememberUpdatedState(current?.id)

  var muted by remember { mutableStateOf(false) }
  var userPaused by remember { mutableStateOf(false) }
  var frameShown by remember { mutableStateOf(false) }
  var videoAspect by remember { mutableFloatStateOf(16f / 9f) }
  var windowStart by remember { mutableLongStateOf(-1L) }

  val player =
    remember {
      val loadControl = DefaultLoadControl.Builder().setBufferDurationsMs(4_000, 20_000, 1_000, 2_000).build()
      ExoPlayer.Builder(context.applicationContext).setLoadControl(loadControl).build().apply {
        playWhenReady = true
      }
    }

  if (shorts.isEmpty()) {
    LaunchedEffect(Unit) { onClose() }
  }

  LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }

  // The music player is paused while videos play, and resumed on exit if it was playing.
  DisposableEffect(Unit) {
    val musicWasPlaying = musicPlayer.playWhenReady
    if (musicWasPlaying) musicPlayer.pause()
    onDispose { if (musicWasPlaying) musicPlayer.play() }
  }

  DisposableEffect(player, lifecycleOwner) {
    val listener =
      object : Player.Listener {
        override fun onRenderedFirstFrame() {
          frameShown = true
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
          if (videoSize.width > 0 && videoSize.height > 0) {
            videoAspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_READY && windowStart < 0L) {
            // Duration was unknown up front: pick the best part now.
            val duration = player.duration
            if (duration > 0L) {
              windowStart = bestPartStart(duration)
              player.seekTo(windowStart)
            }
          }
          if (playbackState == Player.STATE_ENDED && windowStart >= 0L) {
            player.seekTo(windowStart)
            player.play()
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          InnerTubeXResolver.onVideoRefused()
          currentId?.let { reportUnavailable(it) }
        }
      }
    player.addListener(listener)

    var resumeOnStart = false
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) {
        resumeOnStart = player.isPlaying
        player.pause()
      } else if (event == Lifecycle.Event.ON_START && resumeOnStart) {
        resumeOnStart = false
        player.play()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)

    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      player.removeListener(listener)
      player.release()
    }
  }

  // Resolve and play whichever video the pager settled on; loop its best-part window.
  LaunchedEffect(current?.id) {
    val item = current ?: return@LaunchedEffect
    frameShown = false
    userPaused = false
    windowStart = -1L
    player.stop()
    player.clearMediaItems()

    val cap = if (lite || context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true) 360 else 480
    val stream =
      try {
        withContext(Dispatchers.IO) { InnerTubeXResolver.extractVideo(item.id, cap) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        null
      }
    if (stream == null) {
      reportUnavailable(item.id)
      return@LaunchedEffect
    }

    val startMs = item.durationSec?.takeIf { it > 0 }?.let { bestPartStart(it * 1000L) }
    if (startMs != null) windowStart = startMs
    val dataSourceFactory = DefaultHttpDataSource.Factory().setDefaultRequestProperties(stream.headers)
    val mediaItem =
      MediaItem.Builder()
        .setUri(stream.url)
        .apply { if (stream.mimeType.isNotBlank()) setMimeType(stream.mimeType) }
        .build()
    player.setMediaSource(ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem), startMs ?: 0L)
    player.prepare()
    player.playWhenReady = true

    while (isActive) {
      delay(400)
      val start = windowStart
      if (start >= 0L && player.playbackState == Player.STATE_READY && player.currentPosition >= start + WINDOW_MS) {
        player.seekTo(start)
      }
    }
  }

  Box(Modifier.fillMaxSize().background(Color.Black)) {
    VerticalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize(),
      key = { shorts.getOrNull(it)?.id ?: it },
    ) { page ->
      val item = shorts.getOrNull(page)
      if (item != null) {
        val isCurrent = page == pagerState.settledPage
        Box(
          Modifier.fillMaxSize().clickable(
            indication = null,
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
          ) {
            if (isCurrent) {
              userPaused = !userPaused
              player.playWhenReady = !userPaused
            }
          },
        ) {
          AsyncImage(
            model = item.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.35f),
          )
          if (isCurrent) {
            // Fit to screen by default: the whole video is visible at its own aspect ratio, never cropped or
            // force-zoomed. Pinch to zoom, drag to pan while zoomed, and tap "Fit" to go back.
            var zoom by remember(item.id) { androidx.compose.runtime.mutableFloatStateOf(1f) }
            var pan by remember(item.id) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
              val a = videoAspect.coerceIn(0.2f, 4f)
              val boxAspect = maxWidth / maxHeight
              val fitW = if (a > boxAspect) maxWidth else maxHeight * a
              val fitH = if (a > boxAspect) maxWidth / a else maxHeight
              Box(
                Modifier.size(fitW, fitH)
                  .align(Alignment.Center)
                  .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                  }
                  .pointerInput(item.id) {
                    awaitEachGesture {
                      awaitFirstDown(requireUnconsumed = false)
                      do {
                        val event = awaitPointerEvent()
                        val multi = event.changes.count { it.pressed } >= 2
                        // One finger at normal size is left alone so the pager can still swipe to the next video.
                        if (multi || zoom > 1.01f) {
                          zoom = (zoom * event.calculateZoom()).coerceIn(1f, 5f)
                          if (zoom <= 1.01f) {
                            zoom = 1f
                            pan = androidx.compose.ui.geometry.Offset.Zero
                          } else {
                            val limitX = size.width * (zoom - 1f) / 2f
                            val limitY = size.height * (zoom - 1f) / 2f
                            val p = pan + event.calculatePan()
                            pan = androidx.compose.ui.geometry.Offset(p.x.coerceIn(-limitX, limitX), p.y.coerceIn(-limitY, limitY))
                          }
                          event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                      } while (event.changes.any { it.pressed })
                    }
                  },
              ) {
                AsyncImage(
                  model = item.thumbnail,
                  contentDescription = null,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize(),
                )
                AndroidView(
                  modifier = Modifier.fillMaxSize().alpha(if (frameShown) 1f else 0f),
                  factory = { ctx -> TextureView(ctx).also { player.setVideoTextureView(it) } },
                  onRelease = { view -> runCatching { player.clearVideoTextureView(view) } },
                )
              }
              if (zoom > 1.01f) {
                Text(
                  "Fit",
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                  modifier =
                    Modifier.align(Alignment.TopEnd).padding(top = 72.dp, end = 16.dp)
                      .clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.55f))
                      .clickable {
                        zoom = 1f
                        pan = androidx.compose.ui.geometry.Offset.Zero
                      }
                      .padding(horizontal = 16.dp, vertical = 8.dp),
                )
              }
            }
            if (!frameShown) {
              CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            if (userPaused) {
              Icon(
                painterResource(R.drawable.play),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(72.dp),
              )
            }
          } else {
            AsyncImage(
              model = item.thumbnail,
              contentDescription = null,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).align(Alignment.Center),
            )
          }

          Box(
            Modifier.fillMaxWidth().height(260.dp).align(Alignment.BottomCenter)
              .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))),
          )
          Column(
            Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
          ) {
            Text(
              item.tag,
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              modifier =
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))
                  .padding(horizontal = 12.dp, vertical = 5.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
              item.title,
              color = Color.White,
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            if (item.artist.isNotBlank()) {
              Text(
                item.artist,
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    Row(
      Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
    ) {
      RoundIconButton(R.drawable.close, "Close", onClose)
      RoundIconButton(if (muted) R.drawable.volume_off else R.drawable.volume_up, if (muted) "Unmute" else "Mute") {
        muted = !muted
      }
    }
  }
}

@Composable
private fun RoundIconButton(icon: Int, description: String, onClick: () -> Unit) {
  Box(
    Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(painterResource(icon), contentDescription = description, tint = Color.White, modifier = Modifier.size(22.dp))
  }
}

/** Start of the looped window: ~40% into the song, kept far enough from the end for a full window. */
private fun bestPartStart(durationMs: Long): Long =
  (durationMs * BEST_PART_FRACTION).toLong().coerceAtMost((durationMs - WINDOW_MS - 2_000L).coerceAtLeast(0L))
