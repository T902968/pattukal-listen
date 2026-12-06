package echo.music.iad1tya.ui.immersive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.view.TextureView
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.player.CinemaVideoSession
import echo.music.iad1tya.ui.player.VideoFit
import echo.music.iad1tya.ui.player.VideoState
import echo.music.iad1tya.utils.rememberLitePerformance
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Cinema mode's Video stage. The picture comes from [CinemaVideoSession] (a silent, independent
 * video-only player); everything drawn here is Pattukal's own overlay: temporary controls, a
 * blurred ambient backdrop, Fit / Fill / Zoom, double-tap seeking and the quality picker. It is
 * used both inline in Cinema mode and, in place, edge to edge when [fullscreen] is true.
 */
@Composable
internal fun CinemaVideoStage(
  session: CinemaVideoSession,
  mediaMetadata: MediaMetadata?,
  fullscreen: Boolean,
  onToggleFullscreen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val lite = rememberLitePerformance()
  val motion = rememberMotionSettings()
  val found = session.lookup as? VideoState.Found
  // mqdefault is a true 16:9 frame (hqdefault carries black bars), small enough for a cheap blur.
  val thumb = found?.let { "https://i.ytimg.com/vi/${it.videoId}/mqdefault.jpg" } ?: mediaMetadata?.thumbnailUrl
  val palette = rememberAlbumPalette(thumb)
  val blurOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !lite

  Box(modifier.background(Color.Black)) {
    AmbientBackdrop(thumb = thumb, palette = palette, blurOk = blurOk, calm = motion.reduced || lite)

    when (val lookup = session.lookup) {
      is VideoState.Loading ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
      is VideoState.Found ->
        VideoPlayback(
          session = session,
          videoId = lookup.videoId,
          title = mediaMetadata?.title.orEmpty(),
          subtitle = mediaMetadata?.artists?.joinToString { it.name }.orEmpty(),
          fullscreen = fullscreen,
          onToggleFullscreen = onToggleFullscreen,
        )
      else ->
        Column(
          Modifier.fillMaxSize().padding(24.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            when (lookup) {
              is VideoState.Offline -> "Video needs an internet connection."
              is VideoState.NotFound -> "No matching video found."
              is VideoState.Failed -> "Couldn't check for a video."
              else -> "Video unavailable."
            },
            color = Color.White,
            textAlign = TextAlign.Center,
          )
          if (fullscreen) TextButton(onClick = onToggleFullscreen) { Text("Exit fullscreen") }
        }
    }
  }
}

/** Enlarged, blurred thumbnail with a slow colour glow; a palette gradient where blur is unavailable. */
@Composable
private fun AmbientBackdrop(thumb: String?, palette: AlbumPalette, blurOk: Boolean, calm: Boolean) {
  Box(Modifier.fillMaxSize().graphicsLayer { scaleX = 1.35f; scaleY = 1.35f }) {
    if (blurOk && thumb != null) {
      AsyncImage(
        model = thumb,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().blur(60.dp),
      )
    } else {
      Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(palette.a, palette.c))))
    }
  }
  val glow = Brush.radialGradient(listOf(palette.b, Color.Transparent))
  if (calm) {
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.35f }.background(glow))
  } else {
    val pulse =
      rememberInfiniteTransition(label = "videoGlow")
        .animateFloat(
          initialValue = 0.30f,
          targetValue = 0.50f,
          animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Reverse),
          label = "glow",
        )
    // Read inside the layer so the animation never recomposes the stage.
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = pulse.value }.background(glow))
  }
  Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
}

@Composable
private fun VideoPlayback(
  session: CinemaVideoSession,
  videoId: String,
  title: String,
  subtitle: String,
  fullscreen: Boolean,
  onToggleFullscreen: () -> Unit,
) {
  val context = LocalContext.current
  val density = LocalDensity.current

  // Zoom and pan start fresh for every video.
  var zoom by remember(videoId) { mutableFloatStateOf(1f) }
  var pan by remember(videoId) { mutableStateOf(Offset.Zero) }

  var controlsVisible by remember(videoId) { mutableStateOf(true) }
  var interaction by remember { mutableIntStateOf(0) }
  var qualityOpen by remember(videoId) { mutableStateOf(false) }
  var scrubbing by remember { mutableStateOf(false) }
  var scrubValue by remember { mutableFloatStateOf(0f) }
  var seekToast by remember { mutableStateOf<String?>(null) }
  var position by remember(videoId) { mutableLongStateOf(0L) }
  var duration by remember(videoId) { mutableLongStateOf(0L) }

  // The clock is only read while the controls are on screen.
  LaunchedEffect(controlsVisible, videoId) {
    if (!controlsVisible) return@LaunchedEffect
    while (isActive) {
      if (!scrubbing) {
        position = session.player.currentPosition.coerceAtLeast(0L)
        duration = session.player.duration.takeIf { it > 0L } ?: 0L
      }
      delay(250)
    }
  }
  // Controls hide themselves after a short idle, but never while paused or being used.
  LaunchedEffect(controlsVisible, interaction, session.isPlaying, scrubbing, qualityOpen) {
    if (controlsVisible && session.isPlaying && !scrubbing && !qualityOpen) {
      delay(3000)
      controlsVisible = false
    }
  }
  LaunchedEffect(seekToast) {
    if (seekToast != null) {
      delay(700)
      seekToast = null
    }
  }
  LaunchedEffect(session.notice) {
    if (session.notice != null) {
      delay(3500)
      session.notice = null
    }
  }

  fun seek(deltaMs: Long) {
    session.seekBy(deltaMs)
    position = session.player.currentPosition.coerceAtLeast(0L)
    seekToast = if (deltaMs < 0) "−10s" else "+10s"
    interaction++
  }

  BoxWithConstraints(Modifier.fillMaxSize()) {
    val stageW = constraints.maxWidth.toFloat()
    val stageH = constraints.maxHeight.toFloat()
    if (stageW <= 0f || stageH <= 0f) return@BoxWithConstraints

    // The picture keeps its own shape (never stretched): Fit shows all of it, Fill scales it
    // uniformly until the stage is covered, Zoom is Fit plus the viewer's pinch and pan.
    val aspect =
      if (session.videoWidth > 0 && session.videoHeight > 0) session.videoWidth.toFloat() / session.videoHeight
      else 16f / 9f
    val fitW = if (stageW / stageH > aspect) stageH * aspect else stageW
    val fitH = fitW / aspect
    val fillScale = maxOf(stageW / fitW, stageH / fitH)
    val fit = session.fit
    val total = (if (fit == VideoFit.FILL) fillScale else 1f) * (if (fit == VideoFit.ZOOM) zoom else 1f)

    Box(
      Modifier.align(Alignment.Center)
        .size(with(density) { fitW.toDp() }, with(density) { fitH.toDp() })
        .graphicsLayer {
          scaleX = total
          scaleY = total
          translationX = pan.x
          translationY = pan.y
        }
    ) {
      AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx -> TextureView(ctx).also { session.player.setVideoTextureView(it) } },
        onRelease = { view -> runCatching { session.player.clearVideoTextureView(view) } },
      )
    }

    // ---- gesture layer: tap toggles controls, double-tap seeks 10 s, pinch/pan zooms ----
    Box(
      Modifier.fillMaxSize()
        .pointerInput(videoId) {
          detectTapGestures(
            onTap = {
              controlsVisible = !controlsVisible
              qualityOpen = false
            },
            onDoubleTap = { p ->
              controlsVisible = true
              seek(if (p.x < size.width / 2f) -10_000L else 10_000L)
            },
          )
        }
        .pointerInput(videoId, fitW, fitH, fillScale) {
          detectTransformGestures { _, panChange, zoomChange, _ ->
            if (zoomChange != 1f && session.fit != VideoFit.ZOOM) {
              // Continue from whatever is on screen so entering Zoom never jumps.
              zoom = if (session.fit == VideoFit.FILL) fillScale else 1f
              pan = Offset.Zero
              session.fit = VideoFit.ZOOM
            }
            if (session.fit == VideoFit.ZOOM) {
              zoom = (zoom * zoomChange).coerceIn(1f, 4f)
              val limX = ((fitW * zoom - size.width) / 2f).coerceAtLeast(0f)
              val limY = ((fitH * zoom - size.height) / 2f).coerceAtLeast(0f)
              pan =
                if (zoom > 1f) {
                  Offset((pan.x + panChange.x).coerceIn(-limX, limX), (pan.y + panChange.y).coerceIn(-limY, limY))
                } else {
                  Offset.Zero
                }
            }
          }
        }
    )

    // ---- status: error, buffering ----
    val errorText = session.errorMessage
    if (errorText != null) {
      Column(
        Modifier.align(Alignment.Center).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(errorText, color = Color.White, textAlign = TextAlign.Center, fontSize = 16.sp)
        Row {
          TextButton(onClick = { session.retry() }) { Text("Retry") }
          TextButton(
            onClick = {
              context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId"))
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            }
          ) {
            Text("Open in YouTube")
          }
        }
      }
    } else if (session.loading || session.buffering) {
      CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
    }

    session.notice?.let {
      Text(
        it,
        color = Color.White,
        fontSize = 13.sp,
        modifier =
          Modifier.align(Alignment.TopCenter)
            .padding(top = 64.dp, start = 24.dp, end = 24.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
      )
    }
    seekToast?.let {
      Text(
        it,
        color = Color.White,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier =
          Modifier.align(Alignment.Center)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 18.dp, vertical = 10.dp),
      )
    }

    // ---- controls: temporary, never a permanent bar ----
    AnimatedVisibility(
      visible = controlsVisible && errorText == null,
      enter = fadeIn(tween(180)),
      exit = fadeOut(tween(220)),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(Modifier.fillMaxSize()) {
        Box(
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.7f))
              )
            )
        )
        // Inline, Cinema mode's own chrome already respects the system bars; fullscreen only has cutouts.
        val insets = if (fullscreen) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier
        Column(Modifier.fillMaxSize().then(insets).padding(horizontal = 14.dp, vertical = 10.dp)) {
          Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (fullscreen) RoundIcon(R.drawable.fullscreen_exit, "Exit fullscreen") { onToggleFullscreen() }
            if (fullscreen) {
              Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            } else {
              Spacer(Modifier.weight(1f))
            }
            val stream = session.stream
            if (stream != null) {
              val label =
                if (session.requestedHeight == CinemaVideoSession.AUTO) "Auto · ${stream.height}p" else "${stream.height}p"
              GlassChip(label) {
                qualityOpen = !qualityOpen
                interaction++
              }
            }
            GlassChip(
              when (fit) {
                VideoFit.FIT -> "Fit"
                VideoFit.FILL -> "Fill"
                VideoFit.ZOOM -> "Zoom"
              }
            ) {
              session.fit =
                when (session.fit) {
                  VideoFit.FIT -> VideoFit.FILL
                  VideoFit.FILL -> VideoFit.ZOOM
                  VideoFit.ZOOM -> VideoFit.FIT
                }
              zoom = 1f
              pan = Offset.Zero
              if (session.fit == VideoFit.ZOOM) session.notice = "Pinch to zoom, drag to pan"
              interaction++
            }
            if (!fullscreen) RoundIcon(R.drawable.fullscreen, "Fullscreen") { onToggleFullscreen() }
          }

          // Only the heights the source really offers are listed; nothing is advertised that it lacks.
          val heights = session.stream?.availableHeights.orEmpty()
          if (qualityOpen && heights.isNotEmpty()) {
            Row(
              Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              GlassChip("Auto", selected = session.requestedHeight == CinemaVideoSession.AUTO) {
                session.autoCeiling = Int.MAX_VALUE
                session.requestedHeight = CinemaVideoSession.AUTO
                qualityOpen = false
              }
              heights.forEach { h ->
                GlassChip("${h}p", selected = session.requestedHeight == h) {
                  session.requestedHeight = h
                  qualityOpen = false
                }
              }
            }
          }

          Spacer(Modifier.weight(1f))

          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            if (session.loading || session.buffering) {
              Spacer(Modifier.size(64.dp)) // the spinner owns this spot while loading
            } else {
              val showPause = session.wantsPlay && !session.ended
              RoundIcon(
                if (showPause) R.drawable.pause else R.drawable.play,
                if (showPause) "Pause" else "Play",
                size = 64,
                filled = true,
              ) {
                session.togglePlay()
                interaction++
              }
            }
          }

          Spacer(Modifier.weight(1f))

          val frac = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
          Slider(
            value = if (scrubbing) scrubValue else frac,
            onValueChange = {
              scrubbing = true
              scrubValue = it
            },
            onValueChangeFinished = {
              if (duration > 0) {
                val target = (scrubValue * duration).toLong()
                session.seekTo(target)
                position = target
              }
              scrubbing = false
              interaction++
            },
            enabled = duration > 0,
            colors =
              SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                disabledThumbColor = Color.White.copy(alpha = 0.4f),
                disabledActiveTrackColor = Color.White.copy(alpha = 0.4f),
                disabledInactiveTrackColor = Color.White.copy(alpha = 0.15f),
              ),
          )
          Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              fmtMs(if (scrubbing) (scrubValue * duration).toLong() else position),
              color = Color.White.copy(alpha = 0.8f),
              fontSize = 12.sp,
            )
            Text(fmtMs(duration), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
          }
        }
      }
    }
  }
}

/**
 * Landscape + hidden system bars while the stage is fullscreen, then everything restored exactly as
 * it was (orientation request, bars, screen-on flag). `SENSOR_LANDSCAPE` still follows the sensor
 * between the two landscape directions.
 */
@Composable
internal fun VideoFullscreenEffect(active: Boolean) {
  val context = LocalContext.current
  DisposableEffect(active) {
    val activity = context.findHostActivity()
    if (active && activity != null) {
      val originalOrientation = activity.requestedOrientation
      activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
      controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(WindowInsetsCompat.Type.systemBars())
      onDispose {
        activity.requestedOrientation = originalOrientation
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    } else {
      onDispose {}
    }
  }
}

private fun Context.findHostActivity(): Activity? {
  var c: Context? = this
  while (c is ContextWrapper) {
    if (c is Activity) return c
    c = c.baseContext
  }
  return null
}

private fun fmtMs(ms: Long): String {
  val s = (ms / 1000L).coerceAtLeast(0L)
  return if (s >= 3600L) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun GlassChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
  val shape = RoundedCornerShape(50)
  Text(
    label,
    color = if (selected) Color.Black else Color.White,
    fontSize = 12.sp,
    fontWeight = FontWeight.Medium,
    maxLines = 1,
    modifier =
      Modifier.clip(shape)
        .background(if (selected) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.14f))
        .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
        .clickable(onClickLabel = label, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp),
  )
}

@Composable
private fun RoundIcon(
  icon: Int,
  label: String,
  modifier: Modifier = Modifier,
  size: Int = 44,
  filled: Boolean = false,
  onClick: () -> Unit,
) {
  Box(
    modifier
      .size(size.dp)
      .clip(CircleShape)
      .background(if (filled) Color.White else Color.White.copy(alpha = 0.14f))
      .border(1.dp, Color.White.copy(alpha = if (filled) 0f else 0.25f), CircleShape)
      .clickable(onClickLabel = label, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painterResource(icon),
      contentDescription = label,
      tint = if (filled) Color.Black else Color.White,
      modifier = Modifier.size((size * 0.5f).dp),
    )
  }
}
