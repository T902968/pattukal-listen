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

private const val BRAND_MALAYALAM = "\u0D2A\u0D3E\u0D1F\u0D4D\u0D1F\u0D41\u0D15\u0D7E" // പാട്ടുകൾ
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
  val sub = remember { Animatable(if (reduce) 1f else 0f) }
  LaunchedEffect(reduce) {
    if (reduce) return@LaunchedEffect
    reveal.animateTo(1f, tween(1300, easing = BrandEase))
  }
  LaunchedEffect(reduce) {
    if (reduce) return@LaunchedEffect
    ring.animateTo(1f, tween(1500, easing = BrandEase))
  }
  LaunchedEffect(reduce) {
    if (reduce) return@LaunchedEffect
    kotlinx.coroutines.delay(800)
    sub.animateTo(1f, tween(700, easing = BrandEase))
  }

  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Canvas(Modifier.size(250.dp)) {
      val stroke = 1.5.dp.toPx()
      val inset = stroke
      val sweep = 360f * ring.value
      drawArc(
        brush =
          Brush.sweepGradient(
            listOf(Color(0x00FFFFFF), Color(0x66FFFFFF), Color(0xCCFFFFFF), Color(0x00FFFFFF)),
            center = center,
          ),
        startAngle = -90f,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2, size.height - inset * 2),
        alpha = 0.55f * (1f - 0.55f * ring.value),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      val shineStart = -300f + 900f * reveal.value
      BasicText(
        text = BRAND_MALAYALAM,
        style =
          TextStyle(
            brush =
              Brush.linearGradient(
                colors = listOf(Color(0xFFD9D9E2), Color.White, Color(0xFFD9D9E2)),
                start = Offset(shineStart, 0f),
                end = Offset(shineStart + 420f, 120f),
              ),
            fontSize = 46.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            letterSpacing = (4f - 3f * reveal.value).sp,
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
      Box(Modifier.height(14.dp))
      BasicText(
        text = "PATTUKAL",
        style =
          TextStyle(
            color = Color(0xFF9A9AA6),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 6.sp,
          ),
        modifier = Modifier.graphicsLayer { alpha = sub.value },
      )
    }
  }
}
