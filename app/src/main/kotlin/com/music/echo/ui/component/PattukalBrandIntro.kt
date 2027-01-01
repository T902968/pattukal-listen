package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.utils.rememberReduceMotion

private const val BRAND_NAME = "Pattukal"
private val BrandEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Short brand intro on AMOLED black: the Malayalam name appears with a soft rise and a travelling highlight while a
 * thin ring draws itself around it, then the Latin wordmark fades in underneath. About 1.6 s of motion; the startup
 * screen holds it for roughly 3 s in total, and a tap skips it. Under reduce-motion it is shown static.
 *
 * The Malayalam word is revealed as a whole, never letter by letter, because Malayalam letters join into conjuncts
 * and splitting the string would break them.
 */
@Composable
fun PattukalBrandIntro(modifier: Modifier = Modifier) {
  val reduce = rememberReduceMotion()
  val reveal = remember { Animatable(if (reduce) 1f else 0f) }
  val ring = remember { Animatable(if (reduce) 1f else 0f) }
  LaunchedEffect(reduce) {
    if (reduce) return@LaunchedEffect
    reveal.animateTo(1f, tween(1300, easing = BrandEase))
  }
  LaunchedEffect(reduce) {
    if (reduce) return@LaunchedEffect
    ring.animateTo(1f, tween(1500, easing = BrandEase))
  }

  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Canvas(Modifier.size(270.dp)) {
      val core = 2.dp.toPx()
      val pad = 14.dp.toPx()
      val sweep = 360f * ring.value
      val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
      // Neon: wide soft halos under a thin bright white core.
      listOf(14.dp.toPx() to 0.05f, 9.dp.toPx() to 0.09f, 5.dp.toPx() to 0.16f, core to 0.95f).forEach { (w, a) ->
        drawArc(
          color = Color.White,
          startAngle = -90f,
          sweepAngle = sweep,
          useCenter = false,
          topLeft = Offset(pad, pad),
          size = arcSize,
          alpha = a,
          style = Stroke(width = w, cap = StrokeCap.Round),
        )
      }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      val shineStart = -300f + 900f * reveal.value
      BasicText(
        text = BRAND_NAME,
        style =
          TextStyle(
            brush =
              Brush.linearGradient(
                colors = listOf(Color(0xFFD9D9E2), Color.White, Color(0xFFD9D9E2)),
                start = Offset(shineStart, 0f),
                end = Offset(shineStart + 420f, 120f),
              ),
            fontSize = 40.sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Light,
            letterSpacing = (10f - 6f * reveal.value).sp,
            textAlign = TextAlign.Center,
          ),
        modifier =
          Modifier.graphicsLayer {
            alpha = reveal.value
            val sc = 0.92f + 0.08f * reveal.value
            scaleX = sc
            scaleY = sc
            translationY = (1f - reveal.value) * 14.dp.toPx()
          },
      )
    }
  }
}
