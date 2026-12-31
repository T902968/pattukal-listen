package echo.music.iad1tya.ui.player

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.PlayerHorizontalPadding
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.utils.makeTimeString
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/*
 * Vinyl Turntable player style.
 *
 * What is drawn: a big black record whose label is the current song's artwork, a platter ring with strobe dots,
 * a soft shadow, a static glossy reflection and a tonearm. Everything is wired to the one existing player:
 *  - the record spins at 33 1/3 rpm (clockwise) while that player is playing and eases to a stop when it pauses;
 *  - the tonearm rests off the record while paused and swings onto the groove area when playing, then creeps
 *    towards the label as the song progresses (it follows the real playback position);
 *  - turning the record with a finger seeks the real player: clockwise forwards, anticlockwise backwards.
 *
 * Nothing here owns audio. All it does is read isPlaying / position / duration and call player.seekTo().
 * Spinning and the arm are drawn from graphics layers and draw lambdas, so nothing recomposes per frame.
 */

/** Pure geometry and seek maths. No Android or Compose types, so it can be unit-tested on a plain JVM. */
internal object VinylMath {
  /** The record turns at 33 1/3 rpm = 200 degrees per second. */
  const val SPIN_DEG_PER_SEC = 200f

  /** A finger has to travel this far around the record before seeking starts; smaller moves are ignored. */
  const val DEAD_ZONE_DEG = 8f

  /** One full turn of the record seeks this much (scaled by song length, see [msPerRevolution]). */
  const val MIN_MS_PER_REV = 20_000f
  const val MAX_MS_PER_REV = 120_000f

  /** Seeking stops this far before the end so a scrub can never skip the song by accident. */
  const val END_GUARD_MS = 1_000L

  // Layout, as fractions of the deck's side. The record is slightly left of centre and the tonearm pivot sits
  // at the top right, like a real turntable seen from above.
  const val CX = 0.43f
  const val CY = 0.57f
  const val RECORD_R = 0.415f
  const val PLATTER_R = 0.446f
  const val PIVOT_X = 0.915f
  const val PIVOT_Y = 0.19f
  const val ARM_LEN = 0.52f

  /** Where the needle lands on the record, as fractions of the record radius: outer groove to inner groove. */
  const val GROOVE_OUTER = 0.95f
  const val GROOVE_INNER = 0.70f

  /** How far the arm swings out beyond the outer groove when it rests. */
  const val REST_EXTRA_DEG = 20f

  private val pivotToCentre = hypot(CX - PIVOT_X, CY - PIVOT_Y)
  private val baseAngleDeg = Math.toDegrees(atan2(CY - PIVOT_Y, CX - PIVOT_X).toDouble()).toFloat()

  /** Angle of ([x], [y]) around ([cx], [cy]) in degrees. Increases clockwise on screen (y points down). */
  fun angleDeg(x: Float, y: Float, cx: Float, cy: Float): Float =
    Math.toDegrees(atan2(y - cy, x - cx).toDouble()).toFloat()

  /** Signed shortest step from [fromDeg] to [toDeg], so a finger crossing 0/360 does not jump a full turn. */
  fun angleStep(fromDeg: Float, toDeg: Float): Float {
    var d = (toDeg - fromDeg) % 360f
    if (d > 180f) d -= 360f else if (d < -180f) d += 360f
    return d
  }

  /** Milliseconds of playback per full turn: 20 s for normal songs, up to 120 s for very long audio. */
  fun msPerRevolution(durationMs: Long): Float =
    (durationMs / 10f).coerceIn(MIN_MS_PER_REV, MAX_MS_PER_REV)

  /** Playback change for a finger step of [stepDeg] degrees (positive = clockwise = forwards). */
  fun seekDeltaMs(stepDeg: Float, durationMs: Long): Float =
    stepDeg / 360f * msPerRevolution(durationMs)

  fun maxSeekMs(durationMs: Long): Float = max(0L, durationMs - END_GUARD_MS).toFloat()

  /** Arm swing (degrees away from the pivot-to-centre line) that puts the needle [needleRadius] from the centre. */
  private fun swingDeg(needleRadius: Float): Float {
    val d = pivotToCentre
    val l = ARM_LEN
    val c = ((d * d + l * l - needleRadius * needleRadius) / (2f * d * l)).coerceIn(-1f, 1f)
    return Math.toDegrees(acos(c).toDouble()).toFloat()
  }

  /**
   * Direction of the tonearm in degrees (0 = pointing right, clockwise positive).
   * [down] 0..1: 0 = resting beside the platter, 1 = needle in the groove.
   * [progress] 0..1: where in the song, which sets how far in the needle sits.
   */
  fun armAngleDeg(down: Float, progress: Float): Float {
    val start = swingDeg(RECORD_R * GROOVE_OUTER)
    val end = swingDeg(RECORD_R * GROOVE_INNER)
    val play = start + (end - start) * progress.coerceIn(0f, 1f)
    val rest = start + REST_EXTRA_DEG
    val swing = rest + (play - rest) * down.coerceIn(0f, 1f)
    return baseAngleDeg - swing
  }
}

/**
 * The turntable version of one slot in the Now Playing artwork carousel. The current song gets the full
 * turntable; the previous and next slots show their record without the arm while swiping. Double-tap behaves like
 * on the normal artwork (left/right = skip 10 s, centre = play/pause).
 */
@Composable
internal fun VinylTurntableItem(
  item: MediaItem,
  dimensions: ThumbnailDimensions,
  cropAlbumArt: Boolean,
  layoutDirection: LayoutDirection,
  onSeek: (String, Boolean) -> Unit,
  playerConnection: PlayerConnection,
  context: android.content.Context,
  lazyGridState: LazyGridState,
  isLandscape: Boolean,
  isListenTogetherGuest: Boolean,
  currentMediaId: String?,
  currentMediaThumbnail: String?,
  isPlayerExpanded: () -> Boolean,
  modifier: Modifier = Modifier,
) {
  val isCurrentItem = item.mediaId == currentMediaId
  val isPlaying by playerConnection.isPlaying.collectAsState()
  val expanded by remember(isPlayerExpanded) { derivedStateOf { isPlayerExpanded() } }

  DisposableEffect(isCurrentItem) {
    onDispose {
      if (isCurrentItem) echo.music.iad1tya.ui.buddy.BuddyStageAnchor.rect = null
    }
  }

  val artworkUrl =
    if (isCurrentItem && !currentMediaThumbnail.isNullOrBlank()) {
      currentMediaThumbnail
    } else {
      item.mediaMetadata.artworkUri?.toString()
    }
  val cropArtwork =
    cropAlbumArt ||
      (isCurrentItem && currentMediaThumbnail?.contains("ytimg.com", ignoreCase = true) == true)

  Box(
    modifier =
      modifier
        .then(
          if (isLandscape) {
            Modifier.size(dimensions.thumbnailSize + (PlayerHorizontalPadding * 2))
          } else {
            Modifier.width(dimensions.itemWidth).fillMaxSize()
          }
        )
        .padding(horizontal = PlayerHorizontalPadding)
        .graphicsLayer {
          // Same carousel falloff as the normal artwork: neighbours are smaller and fainter.
          val layoutInfo = lazyGridState.layoutInfo
          val itemKey = item.mediaId.ifEmpty { "unknown_${item.hashCode()}" }
          val visibleItem = layoutInfo.visibleItemsInfo.find { it.key == itemKey }
          if (visibleItem != null) {
            val center = layoutInfo.viewportEndOffset / 2f
            val itemCenter = visibleItem.offset.x + (visibleItem.size.width / 2f)
            val distance = abs(itemCenter - center)
            val fraction = (distance / visibleItem.size.width.toFloat()).coerceIn(0f, 1f)
            val targetScale = androidx.compose.ui.util.lerp(1f, 0.85f, fraction)
            scaleX = targetScale
            scaleY = targetScale
            alpha = androidx.compose.ui.util.lerp(1f, 0.3f, fraction)
          }
        }
        .pointerInput(Unit) {
          // Mirrors the double-tap handling of the normal artwork so the existing controls keep working.
          detectTapGestures(
            onDoubleTap = { offset ->
              if (isListenTogetherGuest) return@detectTapGestures
              val player = playerConnection.player
              val position = player.currentPosition
              val duration = player.duration
              val skipAmount = 10000
              val leftBound = size.width * 0.33f
              val rightBound = size.width * 0.66f
              val isLeftSide =
                (layoutDirection == LayoutDirection.Ltr && offset.x < leftBound) ||
                  (layoutDirection == LayoutDirection.Rtl && offset.x > rightBound)
              val isRightSide =
                (layoutDirection == LayoutDirection.Ltr && offset.x > rightBound) ||
                  (layoutDirection == LayoutDirection.Rtl && offset.x < leftBound)
              if (isLeftSide) {
                player.seekTo((position - skipAmount).coerceAtLeast(0))
                onSeek(context.getString(R.string.seek_backward_dynamic, skipAmount / 1000), true)
              } else if (isRightSide) {
                player.seekTo((position + skipAmount).coerceAtMost(duration))
                onSeek(context.getString(R.string.seek_forward_dynamic, skipAmount / 1000), true)
              } else {
                if (player.playWhenReady) player.pause() else player.play()
              }
            }
          )
        },
    contentAlignment = Alignment.Center,
  ) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      val side = if (maxWidth < maxHeight) maxWidth else maxHeight
      VinylDeck(
        side = side,
        artworkUrl = artworkUrl,
        cropArtwork = cropArtwork,
        isCurrent = isCurrentItem,
        isPlaying = isPlaying,
        active = expanded,
        seekEnabled = isCurrentItem && !isListenTogetherGuest,
        playerConnection = playerConnection,
        modifier =
          Modifier.onGloballyPositioned { c ->
            if (isCurrentItem) echo.music.iad1tya.ui.buddy.BuddyStageAnchor.rect = c.boundsInRoot()
          },
      )
    }
  }
}

@Composable
internal fun VinylDeck(
  side: Dp,
  artworkUrl: String?,
  cropArtwork: Boolean,
  isCurrent: Boolean,
  isPlaying: Boolean,
  active: Boolean,
  seekEnabled: Boolean,
  playerConnection: PlayerConnection,
  modifier: Modifier = Modifier,
  showArm: Boolean = true,
  showPlatter: Boolean = true,
) {
  // Everything that changes every frame lives in these state holders and is only read from graphics layers and
  // draw lambdas, so the deck itself does not recompose while it spins or the arm moves.
  val angle = remember { mutableFloatStateOf(0f) }
  val spin = remember { Animatable(0f) }
  val grabbed = remember { mutableStateOf(false) }
  val scrubMs = remember { mutableLongStateOf(-1L) }
  val progress = remember { mutableFloatStateOf(0f) }
  val durationMs = remember { mutableLongStateOf(0L) }

  val playingNow = rememberUpdatedState(isCurrent && isPlaying)

  // Spin speed: ramps up when playback starts, coasts to a stop when it pauses. While a finger holds the
  // record the finger drives it, so the automatic spin is switched off.
  LaunchedEffect(isCurrent, isPlaying, grabbed.value) {
    if (grabbed.value) {
      spin.snapTo(0f)
    } else if (isCurrent && isPlaying) {
      spin.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    } else {
      spin.animateTo(0f, tween(1400, easing = FastOutSlowInEasing))
    }
  }

  // Frame clock: only runs while the player is expanded and the record is moving or about to move.
  LaunchedEffect(active) {
    if (!active) return@LaunchedEffect
    snapshotFlow { playingNow.value || spin.value > 0.001f }
      .distinctUntilChanged()
      .collectLatest { moving ->
        if (!moving) return@collectLatest
        var last = 0L
        while (true) {
          withFrameNanos { now ->
            if (last != 0L && !grabbed.value) {
              val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
              angle.floatValue =
                (angle.floatValue + spin.value * VinylMath.SPIN_DEG_PER_SEC * dt) % 360f
            }
            last = now
          }
        }
      }
  }

  // Playback position for the tonearm, four times a second, only for the current song while expanded.
  LaunchedEffect(isCurrent, active, playerConnection) {
    if (!isCurrent || !active) return@LaunchedEffect
    while (true) {
      val p = playerConnection.player
      val duration = p.duration
      val known = duration != C.TIME_UNSET && duration > 0L
      durationMs.longValue = if (known) duration else 0L
      progress.floatValue = if (known) (p.currentPosition.toFloat() / duration).coerceIn(0f, 1f) else 0f
      delay(250)
    }
  }

  // Arm: swings in when playing (or while a finger is turning the record), lifts and returns when paused.
  val armDown =
    animateFloatAsState(
      targetValue = if (isCurrent && (isPlaying || grabbed.value)) 1f else 0f,
      animationSpec = tween(900, easing = FastOutSlowInEasing),
      label = "vinylArmDown",
    )
  // Where the needle sits: the real position, or the scrub target while a finger is turning the record.
  val shownProgress = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    snapshotFlow {
        val scrub = scrubMs.longValue
        val duration = durationMs.longValue
        val target =
          if (scrub >= 0L && duration > 0L) scrub.toFloat() / duration else progress.floatValue
        target.coerceIn(0f, 1f) to grabbed.value
      }
      .collectLatest { (target, fast) ->
        shownProgress.animateTo(target, tween(if (fast) 70 else 280, easing = LinearEasing))
      }
  }

  val recordSize = side * (2f * VinylMath.RECORD_R)
  val platterSize = side * (2f * VinylMath.PLATTER_R)
  val label = "Vinyl record. Turn it to seek."

  Box(
    modifier
      .size(side)
      .semantics { contentDescription = label }
      .vinylJog(
        enabled = seekEnabled,
        playerConnection = playerConnection,
        angle = angle,
        onGrab = { grabbed.value = true },
        onScrub = { scrubMs.longValue = it },
        onRelease = {
          grabbed.value = false
          scrubMs.longValue = -1L
        },
      )
  ) {
    // soft shadow under the record, for depth
    Canvas(Modifier.fillMaxSize()) {
      val s = size.minDimension
      val c = Offset(s * VinylMath.CX + s * 0.012f, s * VinylMath.CY + s * 0.022f)
      val r = s * VinylMath.PLATTER_R * 1.10f
      drawCircle(
        brush =
          Brush.radialGradient(
            0.70f to Color.Black.copy(alpha = 0.75f),
            1.00f to Color.Transparent,
            center = c,
            radius = r,
          ),
        radius = r,
        center = c,
      )
    }

    // platter ring with strobe dots, and the record on top; both turn together
    Box(
      Modifier.size(platterSize)
        .offset(
          x = side * (VinylMath.CX - VinylMath.PLATTER_R),
          y = side * (VinylMath.CY - VinylMath.PLATTER_R),
        )
        .graphicsLayer { rotationZ = angle.floatValue },
      contentAlignment = Alignment.Center,
    ) {
      if (showPlatter) Canvas(Modifier.fillMaxSize()) { drawPlatter() }
      Box(Modifier.size(recordSize).clip(androidx.compose.foundation.shape.CircleShape)) {
        VinylDisc(
          rotationProvider = { angle.floatValue },
          image = {
            Crossfade(
              targetState = artworkUrl,
              animationSpec = tween(450),
              label = "vinylLabelArtwork",
            ) { url ->
              ThumbnailImage(artworkUri = url?.resize(1200, 1200), cropArtwork = cropArtwork)
            }
          },
        )
      }
    }

    // glossy reflection and rim light on the record; these stay put while the record turns
    Canvas(Modifier.fillMaxSize()) { drawRecordLight() }

    // tonearm: rest cradle, shadow on the record, counterweight, tube, headshell and needle
    if (showArm) Canvas(Modifier.fillMaxSize()) {
      drawTonearm(
        armDeg = VinylMath.armAngleDeg(armDown.value, shownProgress.value),
        down = armDown.value,
      )
    }

    AnimatedVisibility(
      visible = grabbed.value,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopStart).padding(start = side * 0.10f, top = side * 0.03f),
    ) {
      ScrubPill(scrubMs = scrubMs, durationMs = durationMs)
    }
  }
}

@Composable
private fun ScrubPill(
  scrubMs: androidx.compose.runtime.LongState,
  durationMs: androidx.compose.runtime.LongState,
) {
  Text(
    text = "${makeTimeString(scrubMs.longValue)} / ${makeTimeString(durationMs.longValue)}",
    color = Color.White,
    fontSize = 14.sp,
    fontWeight = FontWeight.Bold,
    modifier =
      Modifier.background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp),
  )
}

/**
 * Turning the record seeks the real player. A touch has to start on the record and move around it (not straight
 * across it), and nothing happens until the finger has travelled [VinylMath.DEAD_ZONE_DEG] around the centre, so
 * taps, double-taps, swipes that start elsewhere and the collapse gesture are not disturbed. The record follows
 * the finger; seeks are sent live (at most every 120 ms) and once more on release.
 */
private fun Modifier.vinylJog(
  enabled: Boolean,
  playerConnection: PlayerConnection,
  angle: MutableFloatState,
  onGrab: () -> Unit,
  onScrub: (Long) -> Unit,
  onRelease: () -> Unit,
): Modifier =
  if (!enabled) {
    this
  } else {
    pointerInput(playerConnection) {
      val slop = viewConfiguration.touchSlop
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val s = size.width.toFloat().coerceAtMost(size.height.toFloat())
        val cx = s * VinylMath.CX
        val cy = s * VinylMath.CY
        val radius = s * VinylMath.RECORD_R
        val start = down.position
        val dist = hypot(start.x - cx, start.y - cy)
        // must start on the record, but not on the spindle
        if (dist > radius * 1.04f || dist < radius * 0.10f) return@awaitEachGesture

        val player0 = playerConnection.player
        val duration = player0.duration
        if (duration == C.TIME_UNSET || duration <= 0L || !player0.isCurrentMediaItemSeekable) {
          return@awaitEachGesture
        }

        val rx = (start.x - cx) / dist
        val ry = (start.y - cy) / dist
        var lastDeg = VinylMath.angleDeg(start.x, start.y, cx, cy)
        var total = 0f
        var claimed = false
        var engaged = false
        var targetMs = player0.currentPosition.toFloat()
        var lastSeekAt = 0L

        try {
          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            if (!claimed && change.isConsumed) break

            val deg = VinylMath.angleDeg(change.position.x, change.position.y, cx, cy)
            val step = VinylMath.angleStep(lastDeg, deg)
            lastDeg = deg
            total += step

            if (!claimed) {
              val mx = change.position.x - start.x
              val my = change.position.y - start.y
              if (hypot(mx, my) < slop) continue
              // moving towards or away from the centre is not a turn: leave it to the other gestures
              val radial = abs(mx * rx + my * ry)
              val tangential = abs(mx * ry - my * rx)
              if (tangential < radial * 0.6f) break
              claimed = true
            }

            change.consume()

            if (!engaged) {
              if (abs(total) < VinylMath.DEAD_ZONE_DEG) continue
              engaged = true
              onGrab()
              continue
            }

            angle.floatValue = (angle.floatValue + step) % 360f
            targetMs =
              (targetMs + VinylMath.seekDeltaMs(step, duration))
                .coerceIn(0f, VinylMath.maxSeekMs(duration))
            onScrub(targetMs.toLong())
            val now = SystemClock.uptimeMillis()
            if (now - lastSeekAt >= SCRUB_SEEK_INTERVAL_MS) {
              lastSeekAt = now
              playerConnection.player.seekTo(targetMs.toLong())
            }
          }
        } finally {
          if (engaged) {
            playerConnection.player.seekTo(targetMs.toLong())
            onRelease()
          }
        }
      }
    }
  }

private const val SCRUB_SEEK_INTERVAL_MS = 120L

// ---------------------------------------------------------------------------------------------
// Drawing
// ---------------------------------------------------------------------------------------------

/** Metal platter ring around the record with strobe dots. Drawn once; the layer around it turns. */
private fun DrawScope.drawPlatter() {
  val s = size.minDimension
  val c = Offset(s / 2f, s / 2f)
  val r = s / 2f
  drawCircle(
    brush =
      Brush.sweepGradient(
        0.00f to Color(0xFF2A2C34),
        0.25f to Color(0xFF555866),
        0.50f to Color(0xFF23252C),
        0.75f to Color(0xFF555866),
        1.00f to Color(0xFF2A2C34),
        center = c,
      ),
    radius = r,
    center = c,
  )
  drawCircle(Color.Black.copy(alpha = 0.5f), radius = r, center = c, style = Stroke(width = s * 0.004f))
  val dotRadius = r * 0.955f
  val dot = s * 0.0045f
  for (i in 0 until 72) {
    val a = (i * 5.0) * PI / 180.0
    val bright = i % 6 == 0
    drawCircle(
      Color.White.copy(alpha = if (bright) 0.60f else 0.26f),
      radius = if (bright) dot * 1.3f else dot,
      center = Offset(c.x + (dotRadius * cos(a)).toFloat(), c.y + (dotRadius * sin(a)).toFloat()),
    )
  }
}

/** Fixed light on the record: a soft glossy patch top left and a bright/dark rim for thickness. */
private fun DrawScope.drawRecordLight() {
  val s = size.minDimension
  val c = Offset(s * VinylMath.CX, s * VinylMath.CY)
  val r = s * VinylMath.RECORD_R
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
        center = Offset(c.x - r * 0.35f, c.y - r * 0.45f),
        radius = r * 0.95f,
      ),
    radius = r,
    center = c,
  )
  val topLeft = Offset(c.x - r, c.y - r)
  val box = Size(r * 2f, r * 2f)
  drawArc(
    color = Color.White.copy(alpha = 0.22f),
    startAngle = 15f,
    sweepAngle = 150f,
    useCenter = false,
    topLeft = topLeft,
    size = box,
    style = Stroke(width = s * 0.005f),
  )
  drawArc(
    color = Color.Black.copy(alpha = 0.5f),
    startAngle = 195f,
    sweepAngle = 150f,
    useCenter = false,
    topLeft = topLeft,
    size = box,
    style = Stroke(width = s * 0.005f),
  )
}

private const val HEADSHELL_KINK_DEG = 18f

private fun DrawScope.drawTonearm(armDeg: Float, down: Float) {
  val s = size.minDimension
  val pivot = Offset(s * VinylMath.PIVOT_X, s * VinylMath.PIVOT_Y)
  val len = s * VinylMath.ARM_LEN
  val tube = s * 0.016f
  // 0 while resting or playing, 1 halfway through a swing: the arm is "in the air" and its shadow drifts away
  val air = sin(PI * down.coerceIn(0f, 1f)).toFloat()

  // cradle the arm rests in
  val restRad = Math.toRadians(VinylMath.armAngleDeg(0f, 0f).toDouble())
  val restTip = Offset(pivot.x + (len * cos(restRad)).toFloat(), pivot.y + (len * sin(restRad)).toFloat())
  drawCircle(Color(0xFF15161B), radius = s * 0.026f, center = restTip)
  drawCircle(
    Color.White.copy(alpha = 0.18f),
    radius = s * 0.026f,
    center = restTip,
    style = Stroke(width = s * 0.003f),
  )

  // shadow on the record and platter
  translate(left = s * (0.010f + 0.020f * air), top = s * (0.016f + 0.032f * air)) {
    rotate(armDeg, pivot) {
      drawRoundRect(
        color = Color.Black.copy(alpha = 0.32f),
        topLeft = Offset(pivot.x - s * 0.12f, pivot.y - tube * 0.7f),
        size = Size(len + s * 0.12f, tube * 1.4f),
        cornerRadius = CornerRadius(tube),
      )
    }
  }

  rotate(armDeg, pivot) {
    // counterweight behind the pivot
    drawRoundRect(
      brush =
        Brush.verticalGradient(
          0.0f to Color(0xFF3B3D47),
          0.5f to Color(0xFFB9BCC8),
          1.0f to Color(0xFF2C2E37),
          startY = pivot.y - s * 0.034f,
          endY = pivot.y + s * 0.034f,
        ),
      topLeft = Offset(pivot.x - s * 0.125f, pivot.y - s * 0.034f),
      size = Size(s * 0.095f, s * 0.068f),
      cornerRadius = CornerRadius(s * 0.014f),
    )
    drawRect(
      color = Color.Black.copy(alpha = 0.45f),
      topLeft = Offset(pivot.x - s * 0.075f, pivot.y - s * 0.034f),
      size = Size(s * 0.006f, s * 0.068f),
    )
    // tube: a vertical gradient across a horizontal bar reads as a round metal pipe
    drawRoundRect(
      brush =
        Brush.verticalGradient(
          0.0f to Color(0xFF5E616E),
          0.35f to Color(0xFFF1F2F8),
          0.7f to Color(0xFF8D91A0),
          1.0f to Color(0xFF30323B),
          startY = pivot.y - tube / 2f,
          endY = pivot.y + tube / 2f,
        ),
      topLeft = Offset(pivot.x, pivot.y - tube / 2f),
      size = Size(len, tube),
      cornerRadius = CornerRadius(tube / 2f),
    )
    // headshell: a slightly angled block at the end, needle tip exactly at the end of the arm
    val tip = Offset(pivot.x + len, pivot.y)
    rotate(HEADSHELL_KINK_DEG, tip) {
      drawRoundRect(
        brush =
          Brush.verticalGradient(
            0.0f to Color(0xFF3A3C46),
            0.4f to Color(0xFF14151A),
            1.0f to Color(0xFF0B0B0E),
            startY = tip.y - s * 0.02f,
            endY = tip.y + s * 0.02f,
          ),
        topLeft = Offset(tip.x - s * 0.06f, tip.y - s * 0.02f),
        size = Size(s * 0.075f, s * 0.04f),
        cornerRadius = CornerRadius(s * 0.008f),
      )
      drawRect(
        color = Color(0xFFE2C27A).copy(alpha = 0.85f),
        topLeft = Offset(tip.x - s * 0.055f, tip.y - s * 0.006f),
        size = Size(s * 0.05f, s * 0.004f),
      )
    }
    drawCircle(Color(0xFFE2C27A), radius = s * 0.0065f, center = tip)
  }

  // pivot base, drawn last so the arm appears to come out of it
  drawCircle(
    brush =
      Brush.radialGradient(
        0.0f to Color(0xFFB9BCC8),
        0.55f to Color(0xFF4A4D58),
        1.0f to Color(0xFF16171C),
        center = pivot,
        radius = s * 0.066f,
      ),
    radius = s * 0.066f,
    center = pivot,
  )
  drawCircle(Color.Black.copy(alpha = 0.5f), radius = s * 0.066f, center = pivot, style = Stroke(width = s * 0.004f))
  drawCircle(Color(0xFF0D0E12), radius = s * 0.028f, center = pivot)
  drawCircle(Color.White.copy(alpha = 0.3f), radius = s * 0.028f, center = pivot, style = Stroke(width = s * 0.003f))
}
