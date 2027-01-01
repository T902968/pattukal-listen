package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.utils.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val INTRO_WORD = "PAATTUKAL"

/** Total length of the drawn animation; the startup screen keeps the intro up for about this long (5 s). */
const val BRAND_INTRO_MS = 4600

private class IntroLeaf(val step: Int, val side: Float, val len: Float)

private class IntroVine(
  val pts: List<Offset>,
  val start: Float,
  val dur: Float,
  val leaves: List<IntroLeaf>,
  val roses: List<Pair<Int, Float>>, // step index, radius
)

/**
 * Intro: the word in white serif on black, with white stems, leaves and roses growing out of its letters and then
 * withering away. Tap (handled by the startup screen) or a 5 s timeout opens the app. Procedural and seeded, so it is
 * identical on every launch; under reduce-motion a single grown frame is shown instead of the animation.
 */
@Composable
fun PattukalBrandIntro(modifier: Modifier = Modifier) {
  val reduce = rememberReduceMotion()
  val t = remember { Animatable(if (reduce) 0.55f else 0f) }
  LaunchedEffect(reduce) {
    if (!reduce) t.animateTo(1f, tween(BRAND_INTRO_MS, easing = LinearEasing))
  }
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  BoxWithConstraints(modifier.fillMaxSize()) {
    val wPx = with(density) { maxWidth.toPx() }
    val hPx = with(density) { maxHeight.toPx() }
    val scene = remember(wPx, hPx) { buildScene(measurer, wPx, hPx) }
    Canvas(Modifier.fillMaxSize()) { drawScene(scene, t.value) }
  }
}

private class IntroScene(val layout: TextLayoutResult, val origin: Offset, val vines: List<IntroVine>, val s: Float)

private fun buildScene(measurer: TextMeasurer, w: Float, h: Float): IntroScene {
  fun measure(sizeSp: Float) =
    measurer.measure(
      INTRO_WORD,
      TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = sizeSp.sp, color = Color.White),
    )
  val probe = measure(100f)
  val target = w * 0.80f
  val layout = measure(100f * target / probe.size.width.coerceAtLeast(1))
  val origin = Offset((w - layout.size.width) / 2f, (h - layout.size.height) / 2f)
  val s = layout.size.height.toFloat()
  val rnd = Random(7)
  val vines = ArrayList<IntroVine>()
  val count = 17
  for (k in 0 until count) {
    val idx = rnd.nextInt(INTRO_WORD.length)
    val box = layout.getBoundingBox(idx)
    val up = rnd.nextFloat() < 0.6f
    val sx = origin.x + box.left + box.width * (0.2f + 0.6f * rnd.nextFloat())
    val sy = origin.y + (if (up) box.top + box.height * 0.22f else box.bottom - box.height * 0.22f)
    val steps = 42
    val len = s * (0.55f + 0.9f * rnd.nextFloat())
    var a = (if (up) -PI / 2 else PI / 2).toFloat() + (rnd.nextFloat() - 0.5f) * 1.2f
    val wob = 0.5f + rnd.nextFloat() * 0.9f
    val ph = rnd.nextFloat() * 6.28f
    val freq = 0.12f + rnd.nextFloat() * 0.14f
    val pts = ArrayList<Offset>()
    var x = sx
    var y = sy
    pts += Offset(x, y)
    for (i in 1..steps) {
      a += (sin(i * freq * 3f + ph) * wob * 0.09f)
      x += cos(a) * len / steps
      y += sin(a) * len / steps
      pts += Offset(x, y)
    }
    val leaves = ArrayList<IntroLeaf>()
    var side = if (rnd.nextBoolean()) 1f else -1f
    var i = 5 + rnd.nextInt(3)
    while (i < steps - 2) {
      leaves += IntroLeaf(i, side, s * (0.07f + 0.06f * rnd.nextFloat()))
      side = -side
      i += 5 + rnd.nextInt(4)
    }
    val roses = ArrayList<Pair<Int, Float>>()
    if (rnd.nextFloat() < 0.85f) roses += steps to s * (0.09f + 0.07f * rnd.nextFloat())
    if (rnd.nextFloat() < 0.35f) roses += (steps / 2 + rnd.nextInt(8)) to s * (0.06f + 0.05f * rnd.nextFloat())
    vines += IntroVine(pts, 0.06f + 0.34f * rnd.nextFloat(), 0.22f + 0.12f * rnd.nextFloat(), leaves, roses)
  }
  return IntroScene(layout, origin, vines, s)
}

private fun smooth(x: Float): Float {
  val c = x.coerceIn(0f, 1f)
  return c * c * (3 - 2 * c)
}

private fun DrawScope.drawScene(sc: IntroScene, t: Float) {
  val wither = smooth((t - 0.76f) / 0.22f)
  val textAlpha = smooth(t / 0.07f)
  drawText(sc.layout, color = Color.White, topLeft = sc.origin, alpha = textAlpha)

  val stem = Color(0xFFBDBDBD)
  val leafC = Color(0xFF8A8A8A)
  val sw = (sc.s * 0.014f).coerceAtLeast(1.2f)
  for (v in sc.vines) {
    val g = smooth((t - v.start) / v.dur) * (1f - wither)
    if (g <= 0.001f) continue
    val n = g * (v.pts.size - 1)
    val whole = n.toInt()
    val path = Path()
    path.moveTo(v.pts[0].x, v.pts[0].y)
    for (i in 1..whole) path.lineTo(v.pts[i].x, v.pts[i].y)
    var tip = v.pts[whole]
    if (whole < v.pts.size - 1) {
      val f = n - whole
      val a = v.pts[whole]
      val b = v.pts[whole + 1]
      tip = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
      path.lineTo(tip.x, tip.y)
    }
    drawPath(path, stem.copy(alpha = 0.85f), style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    for (l in v.leaves) {
      if (l.step > n) continue
      val grow = smooth((n - l.step) / 5f)
      if (grow <= 0f) continue
      val p = v.pts[l.step]
      val q = v.pts[(l.step + 1).coerceAtMost(v.pts.size - 1)]
      val ang = kotlin.math.atan2(q.y - p.y, q.x - p.x) + l.side * 0.95f
      val len = l.len * grow
      val ex = p.x + cos(ang) * len
      val ey = p.y + sin(ang) * len
      val nx = -sin(ang) * len * 0.32f
      val ny = cos(ang) * len * 0.32f
      val leaf = Path()
      leaf.moveTo(p.x, p.y)
      leaf.quadraticBezierTo((p.x + ex) / 2 + nx, (p.y + ey) / 2 + ny, ex, ey)
      leaf.quadraticBezierTo((p.x + ex) / 2 - nx, (p.y + ey) / 2 - ny, p.x, p.y)
      drawPath(leaf, leafC.copy(alpha = 0.8f))
    }
    for ((step, r) in v.roses) {
      if (step > n + 0.5f) continue
      val pop = smooth((n - step + 2f) / 4f) * (1f - wither)
      if (pop <= 0f) continue
      drawRose(v.pts[step.coerceAtMost(v.pts.size - 1)], r * pop)
    }
  }
  // Petals drifting off as the garden withers.
  if (wither > 0f && wither < 1f) {
    val a = (wither * (1f - wither) * 4f).coerceIn(0f, 1f)
    var k = 0
    for (v in sc.vines) {
      for ((step, r) in v.roses) {
        val c = v.pts[step.coerceAtMost(v.pts.size - 1)]
        for (j in 0 until 3) {
          val ang = (k * 2.4f + j * 2.1f)
          val d = wither * sc.s * (0.12f + 0.05f * j)
          drawCircle(Color.White.copy(alpha = a * 0.8f), r * 0.13f, Offset(c.x + cos(ang) * d, c.y + sin(ang) * d - wither * sc.s * 0.06f))
        }
        k++
      }
    }
  }
}

private fun DrawScope.drawRose(c: Offset, r: Float) {
  drawCircle(Color.White, r, c)
  val line = Color.Black.copy(alpha = 0.85f)
  val sw = (r * 0.09f).coerceAtLeast(0.8f)
  val spiral = Path()
  val turns = 3.6f * PI.toFloat()
  var first = true
  var a = 0f
  while (a <= turns) {
    val rad = r * 0.9f * (a / turns) * (1f + 0.08f * sin(a * 2.3f))
    val x = c.x + cos(a) * rad
    val y = c.y + sin(a) * rad
    if (first) { spiral.moveTo(x, y); first = false } else spiral.lineTo(x, y)
    a += 0.25f
  }
  drawPath(spiral, line, style = Stroke(sw, cap = StrokeCap.Round))
  // Outer petal edges.
  for (j in 0 until 3) {
    val s0 = j * 2.1f + 0.4f
    val p = Path()
    p.moveTo(c.x + cos(s0) * r * 0.98f, c.y + sin(s0) * r * 0.98f)
    p.quadraticBezierTo(c.x + cos(s0 + 0.6f) * r * 0.55f, c.y + sin(s0 + 0.6f) * r * 0.55f, c.x + cos(s0 + 1.3f) * r * 0.98f, c.y + sin(s0 + 1.3f) * r * 0.98f)
    drawPath(p, line.copy(alpha = 0.6f), style = Stroke(sw * 0.8f, cap = StrokeCap.Round))
  }
}
