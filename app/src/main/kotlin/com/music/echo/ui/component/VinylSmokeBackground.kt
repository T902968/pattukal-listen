package echo.music.iad1tya.ui.component

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Background of the "Vinyl Turntable" player style: slow, dark liquid smoke on AMOLED black. Blue and cyan
 * wisps carry the scene, purple and magenta only show up as highlights, and a soft light shaft falls in from the
 * top left. The edges fade back to pure black so the record stays the brightest thing on screen.
 *
 * Android 13+ draws it with a small GPU shader (same approach as the Lava background). Older phones, or a
 * phone whose GPU driver rejects the shader, get a cheaper version made of drifting radial glows. Both run at
 * about 30 fps, use no blur and stop completely while the player is collapsed or when the system asks to
 * reduce motion.
 */
@Composable
fun VinylSmokeBackground(
  modifier: Modifier = Modifier.fillMaxSize(),
  running: Boolean = true,
  /** Optional artwork colours. When given, the smoke leans toward them; the base blue stays as the anchor. */
  tint: List<Color>? = null,
) {
  val time = rememberSmokeSeconds(running)
  val tints = tint?.takeIf { it.size >= 3 }
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    SmokeShaderLayer(modifier, time, tints)
  } else {
    SmokeGlowLayer(modifier, time, tints)
  }
}

/** Seconds on the smoke clock. Advances at ~30 fps only while [running]; frozen under reduce-motion. */
@Composable
private fun rememberSmokeSeconds(running: Boolean): State<Float> {
  val seconds = remember { mutableFloatStateOf(0f) }
  val reduce = echo.music.iad1tya.utils.rememberReduceMotion()
  LaunchedEffect(running, reduce) {
    if (!running || reduce) return@LaunchedEffect
    // Continue from where the clock stopped so collapsing and expanding the player does not jump.
    val start = withFrameNanos { it } - (seconds.floatValue * 1_000_000_000L).toLong()
    var last = 0L
    while (true) {
      withFrameNanos { now ->
        if (now - last >= 33_000_000L) {
          last = now
          seconds.floatValue = (((now - start) / 1_000_000L) % 3_600_000L) / 1000f
        }
      }
    }
  }
  return seconds
}

private const val SMOKE_SHADER =
  """
uniform float2 resolution;
uniform float time;
uniform float3 tintA;
uniform float3 tintB;
uniform float3 tintC;
uniform float tintAmt;

float hash(float2 p) { return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }
float noise(float2 p) {
  float2 i = floor(p);
  float2 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x),
             mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y);
}
float fbm(float2 p) {
  float v = 0.0;
  float a = 0.5;
  for (int i = 0; i < 3; i++) {
    v += a * noise(p);
    p = p * 2.03 + float2(17.3, 9.1);
    a *= 0.5;
  }
  return v;
}

half4 main(float2 fc) {
  float2 uv = fc / resolution;
  float2 p = float2(uv.x * resolution.x / resolution.y, uv.y) * 1.7;
  float t = time * 0.05;

  // two domain warps make the smoke fold over itself like liquid
  float2 q = float2(fbm(p + float2(0.0, t)), fbm(p + float2(5.2, 1.3) - float2(t * 0.6, 0.0)));
  float2 r = float2(fbm(p + 2.4 * q + float2(1.7, 9.2) + t * 0.5),
                    fbm(p + 2.4 * q + float2(8.3, 2.8) - t * 0.35));
  float f = fbm(p + 2.6 * r);

  float3 blue = mix(float3(0.03, 0.20, 0.85), tintA, tintAmt);
  float3 cyan = mix(float3(0.00, 0.80, 1.00), tintB, tintAmt);
  float3 purple = mix(float3(0.45, 0.10, 0.85), tintC, tintAmt);
  float3 magenta = mix(float3(0.95, 0.15, 0.65), tintB, tintAmt * 0.7);

  float3 col = float3(0.0, 0.0, 0.0);
  col = mix(col, blue, smoothstep(0.30, 0.62, f) * 0.80);
  col = mix(col, cyan, smoothstep(0.55, 0.85, f) * 0.60 * (0.35 + 0.65 * q.x));
  col = mix(col, purple, smoothstep(0.45, 0.80, r.y) * 0.55 * smoothstep(0.35, 0.70, f));

  // thin bright wisps where the smoke folds, tinted magenta
  float wisp = 1.0 - abs(2.0 * fract(f * 2.2 + r.x * 0.6) - 1.0);
  col += magenta * wisp * wisp * wisp * 0.24 * smoothstep(0.40, 0.80, r.x);

  // soft volumetric light shaft from the top left
  float shaft = max(0.0, 1.0 - length(uv - float2(0.2, -0.05)) * 1.05);
  col += float3(0.25, 0.45, 0.90) * shaft * shaft * 0.22;

  // fade to AMOLED black at the edges and keep the whole scene dim
  float2 c = (uv - 0.5) * float2(0.9, 1.15);
  float vig = 1.0 - smoothstep(0.25, 0.95, length(c));
  col *= vig * 0.58;
  return half4(half3(col), 1.0);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun SmokeShaderLayer(modifier: Modifier, time: State<Float>, tints: List<Color>?) {
  // A GPU that rejects the shader falls back to the glow version instead of crashing.
  val shader = remember { runCatching { RuntimeShader(SMOKE_SHADER) }.getOrNull() }
  if (shader == null) {
    SmokeGlowLayer(modifier, time, tints)
    return
  }
  val brush = remember(shader) { ShaderBrush(shader) }
  Canvas(modifier) {
    shader.setFloatUniform("resolution", size.width, size.height)
    shader.setFloatUniform("time", time.value)
    val ta = tints?.get(0) ?: Color.Black
    val tb = tints?.get(1) ?: Color.Black
    val tc = tints?.get(2) ?: Color.Black
    shader.setFloatUniform("tintA", ta.red, ta.green, ta.blue)
    shader.setFloatUniform("tintB", tb.red, tb.green, tb.blue)
    shader.setFloatUniform("tintC", tc.red, tc.green, tc.blue)
    // Subtle: artwork colour shifts the smoke, it never replaces the scene.
    shader.setFloatUniform("tintAmt", if (tints != null) 0.55f else 0f)
    drawRect(brush)
  }
}

private data class SmokeBlob(
  val color: Color,
  val cx: Float,
  val cy: Float,
  val radius: Float,
  val speed: Float,
  val phase: Float,
  val alpha: Float,
)

private val SMOKE_BLOBS =
  listOf(
    SmokeBlob(Color(0xFF0833D9), 0.30f, 0.30f, 0.85f, 0.050f, 0.0f, 0.55f),
    SmokeBlob(Color(0xFF00CCFF), 0.75f, 0.45f, 0.60f, 0.040f, 1.7f, 0.28f),
    SmokeBlob(Color(0xFF7319D9), 0.25f, 0.75f, 0.70f, 0.035f, 3.1f, 0.34f),
    SmokeBlob(Color(0xFFF226A6), 0.80f, 0.80f, 0.45f, 0.045f, 4.4f, 0.16f),
    SmokeBlob(Color(0xFF0A4DE0), 0.60f, 0.15f, 0.65f, 0.030f, 5.6f, 0.36f),
  )

@Composable
private fun SmokeGlowLayer(modifier: Modifier, time: State<Float>, tints: List<Color>?) {
  Canvas(modifier) {
    drawRect(Color.Black)
    val t = time.value
    val w = size.width
    val h = size.height
    val scale = max(w, h)
    for ((i, b0) in SMOKE_BLOBS.withIndex()) {
      val b = if (tints != null) b0.copy(color = androidx.compose.ui.graphics.lerp(b0.color, tints[i % 3], 0.55f)) else b0
      val a = t * b.speed * 6.2831855f + b.phase
      val center = Offset(w * (b.cx + 0.16f * sin(a)), h * (b.cy + 0.12f * cos(a * 0.8f + b.phase)))
      val radius = scale * b.radius
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(b.color.copy(alpha = b.alpha), Color.Transparent),
            center = center,
            radius = radius,
          ),
        radius = radius,
        center = center,
      )
    }
    // vignette back to black so the edges stay AMOLED
    drawRect(
      Brush.radialGradient(
        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
        center = Offset(w / 2f, h / 2f),
        radius = scale * 0.75f,
      )
    )
  }
}
