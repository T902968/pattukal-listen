package echo.music.iad1tya.ui.component

import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider

/**
 * Frosted "liquid glass" for popup sheets (three-dot menus, Ambience).
 *
 * BitChord builds its menu panel as a heavy blur (24 dp) of what is behind, under a charcoal slab at about 80%
 * opacity, so the page shows through as colour rather than as see-through tint. A Compose sheet lives in its own
 * window, so the blur-behind has to come from the window itself: on Android 12+ the sheet's window asks the
 * compositor to blur everything behind it ([WindowManager.LayoutParams.blurBehindRadius]). Where the system has
 * cross-window blur disabled (battery saver, low-end devices) or is older than Android 12, the slab becomes almost
 * opaque instead, so the text stays readable.
 */
@Composable
fun rememberCrossWindowBlur(): Boolean {
  val context = LocalContext.current
  return remember {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
      runCatching {
          (context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager)
            .isCrossWindowBlurEnabled
        }
        .getOrDefault(false)
  }
}

/** Put inside the sheet content: blurs the app behind the sheet's window while it is shown. */
@Composable
fun GlassWindowBlur(radius: Dp = 24.dp, active: Boolean = rememberCrossWindowBlur()) {
  if (!active || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
  val view = LocalView.current
  val px = with(androidx.compose.ui.platform.LocalDensity.current) { radius.roundToPx() }
  DisposableEffect(view, px) {
    val window = findDialogWindow(view)
    runCatching {
      window?.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
      window?.attributes = window?.attributes?.also { it.blurBehindRadius = px }
    }
    onDispose {
      runCatching {
        window?.attributes = window?.attributes?.also { it.blurBehindRadius = 0 }
      }
    }
  }
}

private fun findDialogWindow(view: View): android.view.Window? {
  var v: View? = view
  while (v != null) {
    (v as? DialogWindowProvider)?.let { return it.window }
    v = v.parent as? View
  }
  return null
}

/** Slab colour: translucent charcoal over the blur, near-opaque when nothing can be blurred. */
fun glassSlab(base: Color, blurActive: Boolean): Color =
  base.copy(alpha = if (blurActive) 0.74f else 0.95f)

/**
 * Light on top of the slab: a soft sheen falling from the top edge, a diagonal diffuse streak, and a rim that is
 * bright at the top-left and fades toward the bottom-right. Drawn over the content so it reads as the glass surface.
 */
fun Modifier.liquidGlassHighlights(shape: Shape): Modifier = drawWithContent {
  drawContent()
  val outline = shape.createOutline(size, layoutDirection, this)
  val sheenH = minOf(size.height, 220.dp.toPx())
  drawOutline(
    outline,
    Brush.verticalGradient(
      0f to Color.White.copy(alpha = 0.11f),
      1f to Color.Transparent,
      startY = 0f,
      endY = sheenH,
    ),
  )
  drawOutline(
    outline,
    Brush.linearGradient(
      0.00f to Color.Transparent,
      0.30f to Color.White.copy(alpha = 0.05f),
      0.42f to Color.Transparent,
      start = Offset.Zero,
      end = Offset(size.width, size.height * 0.5f),
    ),
  )
  drawOutline(
    outline,
    Brush.linearGradient(
      listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.22f)),
      start = Offset.Zero,
      end = Offset(size.width, size.height),
    ),
    style = Stroke(width = 1.dp.toPx()),
  )
}
