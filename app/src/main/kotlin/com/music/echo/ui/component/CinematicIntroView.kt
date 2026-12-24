package echo.music.iad1tya.ui.component

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pattukal's Christmas startup, drawn natively with Canvas, Paint, Path, Camera, ValueAnimator and AnimatorSet.
 *
 * Phases (nothing here waits on a timer for its own sake):
 *  1. Opening: darkness, a red ember, red laser beams, a 3D metallic PATTUKAL reveal, a light sweep over the
 *     letters, the Santa hat landing on the P, then snow, sparks and golden light. When it finishes the logo
 *     simply holds (idle shine, snow and sparks keep moving) and [onOpeningComplete] is called.
 *  2. Closing: the host drives [exit] from 0 to 1 once the app is really ready. The logo glows, dissolves into
 *     glowing particles, the particles fall to the centre, a bright light contracts and vanishes, and the view
 *     turns transparent to reveal the home screen behind it.
 *
 * Everything that is expensive (the extruded logo, the hat, the trees, the particle layout, every gradient) is
 * built once per size. onDraw allocates nothing. Particles are batched into a handful of drawPoints calls.
 * Animators pause when the window is hidden and are cancelled on detach, so nothing keeps running in the
 * background. Tap to skip straight to the hold frame.
 */
class CinematicIntroView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
  defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

  /** Fewer particles, no floor reflection. Set before the view is attached. */
  var lite: Boolean = false

  /** Called once, when the opening sequence has finished and the logo is holding. */
  var onOpeningComplete: (() -> Unit)? = null

  /** 0 while opening and holding, then 0 -> 1 while closing. Driven by the host. */
  var exit: Float = 0f
    set(value) {
      val v = value.coerceIn(0f, 1f)
      if (v != field) {
        field = v
        invalidate()
      }
    }

  private val dp = resources.displayMetrics.density

  // ---- animation state -----------------------------------------------------------------------
  private var time = 0f
  private var lastNanos = 0L
  private var buildT = 0f
  private var beamT = 0f
  private var revealT = 0f
  private var sweepT = 0f
  private var hatT = 0f
  private var ambientIn = 0f
  private var openingDone = false
  private var openingSet: AnimatorSet? = null
  private var clock: ValueAnimator? = null

  // ---- paints, reused every frame --------------------------------------------------------------
  private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val addPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
  private val addBmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
    xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
  }
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
  private val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
  private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    color = 0xFFEAF2FF.toInt()
  }
  private val glowPoints = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
  }
  private val camera = Camera().apply { setLocation(0f, 0f, -22f) }
  private val logoMatrix = Matrix()

  // ---- resources built per size ----------------------------------------------------------------
  private var built = false
  private var bw = 0
  private var bh = 0
  private var logoLeft = 0f
  private var logoTop = 0f
  private var logoCx = 0f
  private var logoCy = 0f
  private var mirrorY = 0f
  private var reflH = 0f
  private var flareY = 0f
  private var logoBmp: Bitmap? = null
  private var hatBmp: Bitmap? = null
  private var hatPivotX = 0f
  private var hatPivotY = 0f

  private var haloShader: Shader? = null
  private var goldShader: Shader? = null
  private var hotShader: Shader? = null
  private var smokeShader: Shader? = null
  private var lightShader: Shader? = null
  private var beamShader: Shader? = null
  private var streakShader: Shader? = null
  private var sweepShader: Shader? = null
  private var reflMask: Shader? = null
  private var treeShaderL: Shader? = null

  private val treePaths = ArrayList<Path>()
  private var treeLights = FloatArray(0) // x, y, phase, kind per light
  private var treeLightCount = 0

  private var snowN = 0
  private var snowX = FloatArray(0)
  private var snowY = FloatArray(0)
  private var snowZ = FloatArray(0)
  private var snowPh = FloatArray(0)
  private var snowB = IntArray(0)
  private val snowPts = Array(4) { FloatArray(0) }
  private val snowCnt = IntArray(4)

  private var sparkN = 0
  private var sparkX = FloatArray(0)
  private var sparkSpeed = FloatArray(0)
  private var sparkPh = FloatArray(0)
  private var sparkSize = FloatArray(0)

  private val smokeN = 6
  private val smokeX = floatArrayOf(0.15f, 0.40f, 0.65f, 0.88f, 0.30f, 0.75f)
  private val smokeY = floatArrayOf(0.80f, 0.86f, 0.78f, 0.84f, 0.70f, 0.72f)
  private val smokeR = floatArrayOf(0.42f, 0.50f, 0.46f, 0.40f, 0.36f, 0.38f)
  private val smokeSp = floatArrayOf(0.17f, 0.12f, 0.20f, 0.15f, 0.10f, 0.22f)
  private val smokePh = floatArrayOf(0.2f, 1.9f, 3.4f, 4.6f, 5.5f, 0.9f)

  private var pCount = 0
  private var pOX = FloatArray(0)
  private var pOY = FloatArray(0)
  private var pDX = FloatArray(0)
  private var pDY = FloatArray(0)
  private var pSwirl = FloatArray(0)
  private var pSpawn = FloatArray(0)
  private var pStart = FloatArray(0)
  private var pLen = FloatArray(0)
  private var pBucket = IntArray(0)
  private val bucketPts = Array(6) { FloatArray(0) }
  private val bucketCnt = IntArray(6)

  private val beamAngles = floatArrayOf(-16f, 11f, -5f, 20f, 0f)
  private val beamY = floatArrayOf(0.30f, 0.64f, 0.46f, 0.80f, 0.52f)
  private val beamDir = floatArrayOf(1f, -1f, 1f, -1f, 1f)
  private val beamDelay = floatArrayOf(0f, 0.10f, 0.22f, 0.34f, 0.46f)
  private val beamThick = floatArrayOf(1f, 0.8f, 1.2f, 0.7f, 1.5f)
  private var beamLen = 0f

  init {
    contentDescription = "Pattukal"
    setOnClickListener { if (!openingDone) openingSet?.end() }
  }

  // ---- lifecycle -------------------------------------------------------------------------------

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    startAnimators()
  }

  override fun onDetachedFromWindow() {
    stopAnimators()
    built = false
    logoBmp?.recycle()
    logoBmp = null
    hatBmp?.recycle()
    hatBmp = null
    super.onDetachedFromWindow()
  }

  override fun onVisibilityAggregated(isVisible: Boolean) {
    super.onVisibilityAggregated(isVisible)
    if (isVisible) {
      openingSet?.resume()
      clock?.resume()
    } else {
      openingSet?.pause()
      clock?.pause()
      lastNanos = 0L
    }
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    built = false
  }

  private fun stepper(
    duration: Long,
    delay: Long,
    interpolator: TimeInterpolator,
    onValue: (Float) -> Unit,
  ): ValueAnimator =
    ValueAnimator.ofFloat(0f, 1f).apply {
      this.duration = duration
      startDelay = delay
      this.interpolator = interpolator
      addUpdateListener { onValue(it.animatedValue as Float) }
    }

  private fun startAnimators() {
    stopAnimators()
    lastNanos = 0L
    clock =
      ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1000L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
          val now = System.nanoTime()
          if (lastNanos != 0L) time += ((now - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
          lastNanos = now
          invalidate()
        }
        start()
      }
    if (openingDone) return
    openingSet =
      AnimatorSet().apply {
        playTogether(
          stepper(700, 0, LinearInterpolator()) { buildT = it },
          stepper(1100, 350, LinearInterpolator()) { beamT = it },
          stepper(950, 950, DecelerateInterpolator(2.2f)) { revealT = it },
          stepper(900, 1650, AccelerateDecelerateInterpolator()) { sweepT = it },
          stepper(650, 1950, OvershootInterpolator(1.8f)) { hatT = it },
          stepper(1000, 1700, LinearInterpolator()) { ambientIn = it },
        )
        addListener(
          object : AnimatorListenerAdapter() {
            private var canceled = false
            override fun onAnimationCancel(animation: Animator) {
              canceled = true
            }

            override fun onAnimationEnd(animation: Animator) {
              if (canceled) return
              openingDone = true
              invalidate()
              onOpeningComplete?.invoke()
            }
          }
        )
        start()
      }
  }

  private fun stopAnimators() {
    openingSet?.cancel()
    openingSet = null
    clock?.cancel()
    clock = null
  }

  // ---- building --------------------------------------------------------------------------------

  private fun ciSmooth(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }

  private fun ciLerp(a: Float, b: Float, t: Float) = a + (b - a) * t

  private fun ciMix(c0: Int, c1: Int, t: Float): Int =
    Color.rgb(
      ciLerp(Color.red(c0).toFloat(), Color.red(c1).toFloat(), t).roundToInt(),
      ciLerp(Color.green(c0).toFloat(), Color.green(c1).toFloat(), t).roundToInt(),
      ciLerp(Color.blue(c0).toFloat(), Color.blue(c1).toFloat(), t).roundToInt(),
    )

  private fun radial(colors: IntArray, stops: FloatArray): Shader =
    RadialGradient(0f, 0f, 100f, colors, stops, Shader.TileMode.CLAMP)

  private fun ensureBuilt() {
    if (built || width <= 0 || height <= 0) return
    val w = width
    val h = height
    val rnd = Random(2026)

    haloShader = radial(intArrayOf(0xCCFF2A3A.toInt(), 0x66C8102E, 0x00000000), floatArrayOf(0f, 0.5f, 1f))
    goldShader = radial(intArrayOf(0xDDFFD36B.toInt(), 0x66FF9A1F, 0x00FF5A00), floatArrayOf(0f, 0.45f, 1f))
    hotShader = radial(intArrayOf(0xFFFFFFFF.toInt(), 0xAAFFE7A8.toInt(), 0x00FFB83A), floatArrayOf(0f, 0.4f, 1f))
    smokeShader = radial(intArrayOf(0x88803838.toInt(), 0x44401818, 0x00000000), floatArrayOf(0f, 0.55f, 1f))
    lightShader =
      radial(
        intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFF2C0.toInt(), 0x99FFB83A.toInt(), 0x40FF2A2A, 0x00000000),
        floatArrayOf(0f, 0.18f, 0.45f, 0.75f, 1f),
      )
    streakShader =
      LinearGradient(
        -500f, 0f, 500f, 0f,
        intArrayOf(0x00FFB83A, 0xAAFFD36B.toInt(), 0xFFFFFFFF.toInt(), 0xAAFFD36B.toInt(), 0x00FFB83A),
        floatArrayOf(0f, 0.3f, 0.5f, 0.7f, 1f),
        Shader.TileMode.CLAMP,
      )
    beamLen = w * 1.1f
    beamShader =
      LinearGradient(
        -beamLen / 2f, 0f, beamLen / 2f, 0f,
        intArrayOf(0x00FF1E2D, 0xCCFF1E2D.toInt(), 0xFFFFC8C8.toInt(), 0xCCFF1E2D.toInt(), 0x00FF1E2D),
        floatArrayOf(0f, 0.3f, 0.5f, 0.7f, 1f),
        Shader.TileMode.CLAMP,
      )

    buildLogo(w, h)
    buildTrees(w, h, rnd)
    buildSnowAndSparks(w, h, rnd)
    buildParticles(w, h, rnd)
    built = true
  }

  private fun buildLogo(w: Int, h: Int) {
    val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        letterSpacing = 0.03f
        textSize = 100f
      }
    val word = "PATTUKAL"
    val measured = textPaint.measureText(word)
    val size = min(100f * (w * 0.86f) / measured, h * 0.20f)
    textPaint.textSize = size
    val textW = textPaint.measureText(word)
    val fm = textPaint.fontMetrics
    val depth = (size * 0.075f).roundToInt().coerceAtLeast(6)
    val pad = (size * 0.12f).roundToInt()
    bw = ceil(textW).toInt() + pad * 2 + depth
    bh = ceil(fm.descent - fm.ascent).toInt() + pad * 2 + depth

    val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val baseline = pad - fm.ascent
    val x = pad.toFloat()
    val capBounds = Rect()
    textPaint.getTextBounds("P", 0, 1, capBounds)
    val glyphTop = baseline + capBounds.top
    val glyphBottom = baseline

    // Extrusion: stacked copies, from the far dark red to the near deep red, for real depth.
    val extrude = Paint(textPaint)
    for (i in depth downTo 1) {
      val t = i / depth.toFloat()
      extrude.color = ciMix(0xFF8E1016.toInt(), 0xFF2A0306.toInt(), t)
      c.drawText(word, x + i * 0.45f, baseline + i * 0.95f, extrude)
    }
    // Face: chrome-style gold over red, with a hard horizon line in the middle.
    val face = Paint(textPaint)
    face.shader =
      LinearGradient(
        0f, glyphTop, 0f, glyphBottom,
        intArrayOf(
          0xFFFFF3C4.toInt(), 0xFFFFD36B.toInt(), 0xFFE8A02A.toInt(),
          0xFFB3191F.toInt(), 0xFFE02B33.toInt(), 0xFF7A0A12.toInt(),
        ),
        floatArrayOf(0f, 0.22f, 0.44f, 0.5f, 0.76f, 1f),
        Shader.TileMode.CLAMP,
      )
    c.drawText(word, x, baseline, face)
    // Rim light along the top edges.
    val rim = Paint(textPaint).apply {
      style = Paint.Style.STROKE
      strokeWidth = max(1.5f, size * 0.012f)
      strokeJoin = Paint.Join.ROUND
      shader =
        LinearGradient(
          0f, glyphTop, 0f, glyphBottom,
          intArrayOf(0xFFFFFFFF.toInt(), 0x66FFD36B, 0x22FF8A5A),
          floatArrayOf(0f, 0.5f, 1f),
          Shader.TileMode.CLAMP,
        )
    }
    c.drawText(word, x, baseline, rim)
    logoBmp = bmp

    logoLeft = (w - bw) / 2f
    logoTop = h * 0.43f - bh / 2f
    logoCx = logoLeft + bw / 2f
    logoCy = logoTop + bh / 2f
    mirrorY = logoTop + bh - pad * 0.3f
    reflH = bh * 0.6f
    flareY = logoTop + bh + 6f * dp

    sweepShader =
      LinearGradient(
        0f, 0f, bw * 0.22f, 0f,
        intArrayOf(0x00FFFFFF, 0xE6FFF4D0.toInt(), 0x00FFFFFF),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
      )
    reflMask =
      LinearGradient(0f, mirrorY, 0f, mirrorY + reflH, 0x80FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)

    // Santa hat, sized to the P.
    val pLeft = x + capBounds.left
    val pWidth = capBounds.width().toFloat()
    val capH = (glyphBottom - glyphTop)
    val hw = (pWidth * 1.35f).roundToInt().coerceAtLeast(40)
    val hh = (hw * 0.92f).roundToInt()
    hatBmp = buildHat(hw, hh)
    hatPivotX = pLeft + pWidth * 0.40f
    hatPivotY = glyphTop + capH * 0.12f
  }

  private fun buildHat(hw: Int, hh: Int): Bitmap {
    val bmp = Bitmap.createBitmap(hw, hh, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val w = hw.toFloat()
    val h = hh.toFloat()
    val p = Paint(Paint.ANTI_ALIAS_FLAG)

    val cone = Path().apply {
      moveTo(0.10f * w, 0.76f * h)
      cubicTo(0.12f * w, 0.32f * h, 0.50f * w, 0.05f * h, 0.84f * w, 0.11f * h)
      quadTo(0.97f * w, 0.21f * h, 0.94f * w, 0.43f * h)
      cubicTo(0.86f * w, 0.53f * h, 0.84f * w, 0.63f * h, 0.90f * w, 0.76f * h)
      close()
    }
    p.shader =
      LinearGradient(
        0f, 0.05f * h, 0f, 0.8f * h,
        intArrayOf(0xFFF0443F.toInt(), 0xFFD3232A.toInt(), 0xFF8E1016.toInt()),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
      )
    c.drawPath(cone, p)
    p.shader = null
    p.style = Paint.Style.STROKE
    p.strokeWidth = max(1.5f, w * 0.012f)
    p.color = 0x66FFB4A8
    c.drawPath(
      Path().apply {
        moveTo(0.20f * w, 0.62f * h)
        cubicTo(0.24f * w, 0.36f * h, 0.48f * w, 0.17f * h, 0.74f * w, 0.17f * h)
      },
      p,
    )

    // Pom-pom.
    p.style = Paint.Style.FILL
    p.shader =
      RadialGradient(
        0.91f * w, 0.41f * h, 0.11f * w,
        intArrayOf(0xFFFFFFFF.toInt(), 0xFFE8EEF6.toInt(), 0xFFB8C4D6.toInt()),
        floatArrayOf(0f, 0.6f, 1f),
        Shader.TileMode.CLAMP,
      )
    c.drawCircle(0.93f * w, 0.43f * h, 0.095f * w, p)

    // Fur band with soft bumps.
    p.shader =
      LinearGradient(
        0f, 0.66f * h, 0f, 0.96f * h,
        intArrayOf(0xFFFFFFFF.toInt(), 0xFFEEF3F9.toInt(), 0xFFC4CFDD.toInt()),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
      )
    c.drawRoundRect(RectF(0.02f * w, 0.66f * h, 0.98f * w, 0.96f * h), 0.15f * h, 0.15f * h, p)
    val bumps = 6
    for (i in 0 until bumps) {
      val bx = (0.10f + 0.80f * i / (bumps - 1)) * w
      c.drawCircle(bx, 0.95f * h, 0.075f * h, p)
    }
    p.shader = null
    return bmp
  }

  private fun buildTrees(w: Int, h: Int, rnd: Random) {
    treePaths.clear()
    val lights = ArrayList<Float>()
    // (centre x, base y, height, width, lights) — two front trees and two smaller ones behind them.
    val specs =
      arrayOf(
        floatArrayOf(w * 0.06f, h * 1.02f, h * 0.58f, w * 0.40f, 15f),
        floatArrayOf(w * 0.94f, h * 1.02f, h * 0.58f, w * 0.40f, 15f),
        floatArrayOf(w * 0.24f, h * 0.99f, h * 0.38f, w * 0.26f, 8f),
        floatArrayOf(w * 0.78f, h * 0.99f, h * 0.38f, w * 0.26f, 8f),
      )
    for (s in specs) {
      val cx = s[0]
      val baseY = s[1]
      val tH = s[2]
      val tW = s[3]
      val top = baseY - tH
      val tiers = 5
      val right = ArrayList<Float>()
      for (i in 0 until tiers) {
        val f = (i + 1f) / tiers
        val yb = top + tH * (0.30f + 0.70f * f)
        val hwTier = tW / 2f * (0.30f + 0.70f * f)
        right.add(hwTier)
        right.add(yb)
      }
      val path = Path()
      path.moveTo(cx, top)
      for (i in 0 until tiers) {
        val hwTier = right[i * 2]
        val yb = right[i * 2 + 1]
        path.lineTo(cx + hwTier, yb)
        if (i < tiers - 1) path.lineTo(cx + hwTier * 0.52f, yb)
      }
      path.lineTo(cx + tW * 0.05f, baseY)
      path.lineTo(cx - tW * 0.05f, baseY)
      for (i in tiers - 1 downTo 0) {
        val hwTier = right[i * 2]
        val yb = right[i * 2 + 1]
        if (i < tiers - 1) path.lineTo(cx - hwTier * 0.52f, yb)
        path.lineTo(cx - hwTier, yb)
      }
      path.close()
      treePaths.add(path)

      val count = if (lite) (s[4] * 0.6f).toInt() else s[4].toInt()
      for (k in 0 until count) {
        val tier = rnd.nextInt(tiers)
        val hwTier = right[tier * 2]
        val yb = right[tier * 2 + 1]
        val lx = cx + (rnd.nextFloat() * 2f - 1f) * hwTier * 0.78f
        val ly = yb - rnd.nextFloat() * tH * 0.16f
        lights.add(lx)
        lights.add(ly)
        lights.add(rnd.nextFloat() * 6.28f)
        lights.add(if (rnd.nextFloat() < 0.22f) 1f else 0f)
      }
    }
    treeLights = lights.toFloatArray()
    treeLightCount = treeLights.size / 4
    treeShaderL =
      LinearGradient(
        0f, h * 0.35f, 0f, h.toFloat(),
        intArrayOf(0xFF071A10.toInt(), 0xFF020805.toInt(), 0xFF010302.toInt()),
        floatArrayOf(0f, 0.6f, 1f),
        Shader.TileMode.CLAMP,
      )
  }

  private fun buildSnowAndSparks(w: Int, h: Int, rnd: Random) {
    snowN = if (lite) 90 else 190
    snowX = FloatArray(snowN) { rnd.nextFloat() }
    snowY = FloatArray(snowN) { rnd.nextFloat() }
    snowZ = FloatArray(snowN) { 0.15f + rnd.nextFloat() * 0.85f }
    snowPh = FloatArray(snowN) { rnd.nextFloat() * 6.28f }
    snowB = IntArray(snowN) {
      val z = snowZ[it]
      when {
        z < 0.35f -> 0
        z < 0.60f -> 1
        z < 0.85f -> 2
        else -> 3
      }
    }
    val per = IntArray(4)
    for (b in snowB) per[b]++
    for (b in 0 until 4) snowPts[b] = FloatArray(per[b] * 2)

    sparkN = if (lite) 16 else 40
    sparkX = FloatArray(sparkN) { 0.5f + (rnd.nextFloat() - 0.5f) * 0.9f }
    sparkSpeed = FloatArray(sparkN) { 0.12f + rnd.nextFloat() * 0.23f }
    sparkPh = FloatArray(sparkN) { rnd.nextFloat() }
    sparkSize = FloatArray(sparkN) { (1.0f + rnd.nextFloat() * 1.6f) * dp }
  }

  /** Samples the logo's own pixels so the dissolve starts exactly where the letters are. */
  private fun buildParticles(w: Int, h: Int, rnd: Random) {
    val src = logoBmp ?: return
    val step = 4
    val sw = max(1, src.width / step)
    val sh = max(1, src.height / step)
    val small = Bitmap.createScaledBitmap(src, sw, sh, true)
    val pixels = IntArray(sw * sh)
    small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
    if (small !== src) small.recycle()
    var solid = 0
    for (px in pixels) if ((px ushr 24) > 140) solid++
    val target = if (lite) 1100 else 2600
    val keep = if (solid <= target) 1f else target.toFloat() / solid

    val xs = ArrayList<Float>(target + 64)
    val ys = ArrayList<Float>(target + 64)
    for (yy in 0 until sh) {
      for (xx in 0 until sw) {
        if ((pixels[yy * sw + xx] ushr 24) > 140 && rnd.nextFloat() < keep) {
          xs.add(logoLeft + (xx + rnd.nextFloat()) * step)
          ys.add(logoTop + (yy + rnd.nextFloat()) * step)
        }
      }
    }
    pCount = xs.size
    pOX = FloatArray(pCount)
    pOY = FloatArray(pCount)
    pDX = FloatArray(pCount)
    pDY = FloatArray(pCount)
    pSwirl = FloatArray(pCount)
    pSpawn = FloatArray(pCount)
    pStart = FloatArray(pCount)
    pLen = FloatArray(pCount)
    pBucket = IntArray(pCount)
    val per = IntArray(6)
    for (i in 0 until pCount) {
      val ox = xs[i]
      val oy = ys[i]
      pOX[i] = ox
      pOY[i] = oy
      pDX[i] = logoCx - ox
      pDY[i] = logoCy - oy
      pSwirl[i] = (if (rnd.nextBoolean()) 1f else -1f) * (0.18f + rnd.nextFloat() * 0.30f)
      // The dissolve sweeps left to right across the word, with a little noise.
      val xf = ((ox - logoLeft) / bw).coerceIn(0f, 1f)
      pSpawn[i] = 0.14f + 0.18f * xf + rnd.nextFloat() * 0.04f
      pStart[i] = pSpawn[i] + 0.08f + rnd.nextFloat() * 0.10f
      pLen[i] = 0.26f + rnd.nextFloat() * 0.08f
      val size = when {
        rnd.nextFloat() < 0.62f -> 0
        rnd.nextFloat() < 0.75f -> 1
        else -> 2
      }
      val colour = if (rnd.nextFloat() < 0.58f) 0 else 1
      val b = colour * 3 + size
      pBucket[i] = b
      per[b]++
    }
    for (b in 0 until 6) bucketPts[b] = FloatArray(per[b] * 2)
  }

  // ---- drawing ---------------------------------------------------------------------------------

  override fun onDraw(canvas: Canvas) {
    ensureBuilt()
    if (!built) return
    val e = exit
    val bgAlpha = ((1f - ciSmooth(0.86f, 1f, e)) * 255f).toInt()
    if (bgAlpha <= 0) return
    canvas.drawColor(Color.argb(bgAlpha, 0, 0, 0))

    val w = width.toFloat()
    val h = height.toFloat()
    val amb = 1f - ciSmooth(0.05f, 0.5f, e)
    val glowPulse = ciSmooth(0f, 0.14f, e) * (1f - ciSmooth(0.30f, 0.50f, e))

    // 1. The ember that builds in the dark, before anything else is visible.
    drawRadial(canvas, haloShader, w / 2f, h * 0.46f, w * 0.55f * buildT, h * 0.12f * buildT, 0.55f * buildT * (1f - revealT * 0.6f) * amb, addPaint)

    // 2. Smoke, trees and their lights sit behind the logo.
    drawSmoke(canvas, w, h, max(buildT * 0.4f, ambientIn) * amb)
    drawTrees(canvas, ambientIn * amb)

    // 3. Laser beams: a big pass while opening, a quiet one now and then while holding.
    if (!openingDone) {
      for (i in beamAngles.indices) {
        val q = ((beamT - beamDelay[i]) / (1f - beamDelay[i])).coerceIn(0f, 1f)
        if (q > 0f && q < 1f) drawBeam(canvas, w, h, i, q, sin(q * PI.toFloat()))
      }
    } else if (e == 0f) {
      val cycle = (time * 0.2f) % 1f
      if (cycle < 0.3f) {
        val q = cycle / 0.3f
        drawBeam(canvas, w, h, (time * 0.2f).toInt() % beamAngles.size, q, 0.45f * sin(q * PI.toFloat()))
      }
    }

    // 4. Halo and the golden flare under the logo.
    val haloA = (0.30f + 0.06f * sin(time * 1.7f)) * revealT * amb + glowPulse * 0.9f
    drawRadial(canvas, haloShader, logoCx, logoCy, bw * 0.60f, bh * 1.0f, haloA, addPaint)
    drawFlare(canvas, w, max(revealT * 0.55f, ambientIn) * (0.88f + 0.12f * sin(time * 2.3f)) * amb)

    // 5. Reflection, then the logo and hat.
    val logoAlpha = ciSmooth(0f, 0.45f, revealT) * (1f - ciSmooth(0.16f, 0.44f, e))
    if (logoAlpha > 0.004f) {
      if (!lite) drawReflection(canvas, logoAlpha)
      drawLogoAndHat(canvas, e, logoAlpha)
      if (glowPulse > 0.01f) drawLogoGlow(canvas, glowPulse)
    }

    // 6. Atmosphere in front: snow and sparks.
    drawSnow(canvas, w, h, ambientIn * amb)
    drawSparks(canvas, w, ambientIn * amb)

    // 7. The dissolve and the closing light.
    if (e > 0.12f) drawParticles(canvas, e)
    drawClosingLight(canvas, w, h, e)
  }

  private fun drawRadial(
    canvas: Canvas,
    shader: Shader?,
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    alpha: Float,
    paint: Paint,
  ) {
    if (shader == null || alpha <= 0.003f || rx <= 0.5f || ry <= 0.5f) return
    paint.shader = shader
    paint.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    canvas.save()
    canvas.translate(cx, cy)
    canvas.scale(rx / 100f, ry / 100f)
    canvas.drawCircle(0f, 0f, 100f, paint)
    canvas.restore()
  }

  private fun drawSmoke(canvas: Canvas, w: Float, h: Float, intensity: Float) {
    if (intensity <= 0.01f) return
    // Smoke is the most fill-heavy layer, so low-end devices get half of it.
    for (i in 0 until (if (lite) smokeN / 2 else smokeN)) {
      val cx = w * (smokeX[i] + 0.06f * sin(time * smokeSp[i] + smokePh[i]))
      val cy = h * (smokeY[i] + 0.03f * sin(time * smokeSp[i] * 0.8f + smokePh[i] * 1.3f))
      val r = w * smokeR[i]
      val a = 0.16f * (0.65f + 0.35f * sin(time * smokeSp[i] * 1.6f + smokePh[i])) * intensity
      drawRadial(canvas, smokeShader, cx, cy, r, r * 0.55f, a, addPaint)
    }
  }

  private fun drawTrees(canvas: Canvas, intensity: Float) {
    if (intensity <= 0.01f || treePaths.isEmpty()) return
    fillPaint.shader = treeShaderL
    fillPaint.alpha = (intensity.coerceIn(0f, 1f) * 255f).toInt()
    for (p in treePaths) canvas.drawPath(p, fillPaint)
    fillPaint.shader = null
    for (i in 0 until treeLightCount) {
      val o = i * 4
      val twinkle = 0.5f + 0.5f * sin(time * 2.6f + treeLights[o + 2])
      val a = (0.30f + 0.70f * twinkle) * intensity
      val gold = treeLights[o + 3] > 0.5f
      addPaint.shader = null
      addPaint.color = if (gold) 0xFFFFC55A.toInt() else 0xFFFF2B3A.toInt()
      addPaint.alpha = (a * 70f).toInt()
      canvas.drawCircle(treeLights[o], treeLights[o + 1], 5f * dp, addPaint)
      addPaint.alpha = (a * 255f).toInt()
      canvas.drawCircle(treeLights[o], treeLights[o + 1], 1.6f * dp, addPaint)
    }
  }

  private fun drawBeam(canvas: Canvas, w: Float, h: Float, i: Int, q: Float, alpha: Float) {
    val shader = beamShader ?: return
    val xc = ciLerp(-beamLen / 2f, w + beamLen / 2f, if (beamDir[i] > 0f) q else 1f - q)
    canvas.save()
    canvas.translate(xc, h * beamY[i])
    canvas.rotate(beamAngles[i])
    addPaint.shader = shader
    val thickness = floatArrayOf(10f * dp, 3.5f * dp, 1.2f * dp)
    val strength = floatArrayOf(0.28f, 0.6f, 1f)
    for (layer in 0..2) {
      val t = thickness[layer] * beamThick[i]
      addPaint.alpha = (strength[layer] * alpha.coerceIn(0f, 1f) * 255f).toInt()
      canvas.drawRect(-beamLen / 2f, -t / 2f, beamLen / 2f, t / 2f, addPaint)
    }
    canvas.restore()
  }

  private fun drawFlare(canvas: Canvas, w: Float, intensity: Float) {
    if (intensity <= 0.01f) return
    drawRadial(canvas, goldShader, logoCx, flareY, w * 0.58f, height * 0.075f, intensity, addPaint)
    drawRadial(canvas, hotShader, logoCx, flareY, w * 0.24f, height * 0.035f, intensity, addPaint)
    val shader = streakShader ?: return
    addPaint.shader = shader
    val streakW = w * 1.05f * intensity.coerceIn(0f, 1f)
    canvas.save()
    canvas.translate(logoCx, flareY)
    canvas.scale(streakW / 1000f, 1f)
    addPaint.alpha = (0.28f * 255f).toInt()
    canvas.drawRect(-500f, -4f * dp, 500f, 4f * dp, addPaint)
    addPaint.alpha = (0.95f * 255f).toInt()
    canvas.drawRect(-500f, -1f * dp, 500f, 1f * dp, addPaint)
    canvas.restore()
  }

  private fun drawReflection(canvas: Canvas, alpha: Float) {
    val bmp = logoBmp ?: return
    val layer = canvas.saveLayer(logoLeft, mirrorY, logoLeft + bw, mirrorY + reflH, null)
    canvas.save()
    canvas.scale(1f, -1f, 0f, mirrorY)
    bmpPaint.alpha = (alpha * 0.55f * 255f).toInt()
    canvas.drawBitmap(bmp, logoLeft, logoTop, bmpPaint)
    canvas.restore()
    maskPaint.shader = reflMask
    canvas.drawRect(logoLeft, mirrorY, logoLeft + bw, mirrorY + reflH, maskPaint)
    canvas.restoreToCount(layer)
  }

  private fun drawLogoAndHat(canvas: Canvas, e: Float, alpha: Float) {
    val bmp = logoBmp ?: return
    // Reveal: the word tilts up out of the dark and settles. After that it idles with a tiny sway.
    val wobble = (1f - ciSmooth(0f, 0.08f, e)) * revealT
    val rotX = -78f * (1f - revealT)
    val rotY = 14f * (1f - revealT) + 2.4f * sin(time * 0.9f) * wobble
    val scale = 1.32f - 0.32f * revealT
    camera.save()
    camera.rotateX(rotX)
    camera.rotateY(rotY)
    camera.getMatrix(logoMatrix)
    camera.restore()
    logoMatrix.preTranslate(-bw / 2f, -bh / 2f)
    logoMatrix.postScale(scale, scale)
    logoMatrix.postTranslate(logoCx, logoCy)

    canvas.save()
    canvas.concat(logoMatrix)
    bmpPaint.alpha = (alpha * 255f).toInt()

    // A light sweep while opening, then a quiet shine every few seconds while holding.
    val sweep =
      if (!openingDone) sweepT
      else {
        val c = time % 5.5f
        if (c < 1f) c else 0f
      }
    if (sweep > 0f && sweep < 1f && sweepShader != null) {
      val layer = canvas.saveLayer(0f, 0f, bw.toFloat(), bh.toFloat(), null)
      canvas.drawBitmap(bmp, 0f, 0f, bmpPaint)
      val bandW = bw * 0.22f
      val x0 = ciLerp(-bandW, bw + 0.35f * bh, sweep)
      canvas.save()
      canvas.translate(x0, 0f)
      canvas.skew(-0.35f, 0f)
      sweepPaint.shader = sweepShader
      sweepPaint.alpha = (alpha * 255f).toInt()
      canvas.drawRect(0f, 0f, bandW, bh.toFloat(), sweepPaint)
      canvas.restore()
      canvas.restoreToCount(layer)
    } else {
      canvas.drawBitmap(bmp, 0f, 0f, bmpPaint)
    }

    // Santa hat: drops onto the P, overshoots a little, and settles tilted.
    val hat = hatBmp
    if (hat != null && hatT > 0.001f) {
      val ht = hatT
      canvas.save()
      canvas.translate(hatPivotX, hatPivotY - (1f - ht) * bh * 0.5f)
      canvas.rotate(-10f + (1f - ht) * 28f)
      bmpPaint.alpha = (alpha * ciSmooth(0f, 0.25f, min(ht, 1f)) * 255f).toInt()
      canvas.drawBitmap(hat, -hat.width * 0.5f, -hat.height * 0.93f, bmpPaint)
      canvas.restore()
    }
    canvas.restore()
  }

  /** The red and gold glow the logo gives off just before it breaks apart. */
  private fun drawLogoGlow(canvas: Canvas, pulse: Float) {
    val bmp = logoBmp ?: return
    addBmpPaint.alpha = (pulse * 0.6f * 255f).toInt()
    canvas.drawBitmap(bmp, logoLeft, logoTop, addBmpPaint)
    drawRadial(canvas, goldShader, logoCx, logoCy, bw * 0.55f, bh * 0.8f, pulse * 0.7f, addPaint)
  }

  private fun drawSnow(canvas: Canvas, w: Float, h: Float, intensity: Float) {
    if (intensity <= 0.01f) return
    for (b in 0 until 4) snowCnt[b] = 0
    val limit = (snowN * intensity.coerceIn(0f, 1f)).toInt()
    val wrap = h + 20f * dp
    for (i in 0 until limit) {
      val z = snowZ[i]
      val speed = (24f + 70f * z) * dp
      val y = ((snowY[i] * h + time * speed) % wrap) - 10f * dp
      val x = snowX[i] * w + sin(time * (0.5f + 0.6f * z) + snowPh[i]) * (10f + 26f * z) * dp
      val b = snowB[i]
      val arr = snowPts[b]
      val k = snowCnt[b] * 2
      arr[k] = x
      arr[k + 1] = y
      snowCnt[b]++
    }
    val widths = floatArrayOf(1.1f * dp, 1.9f * dp, 3.0f * dp, 5.5f * dp)
    val alphas = floatArrayOf(110f, 150f, 205f, 70f)
    for (b in 0 until 4) {
      if (snowCnt[b] == 0) continue
      snowPaint.strokeWidth = widths[b]
      snowPaint.alpha = alphas[b].toInt()
      canvas.drawPoints(snowPts[b], 0, snowCnt[b] * 2, snowPaint)
    }
  }

  private fun drawSparks(canvas: Canvas, w: Float, intensity: Float) {
    if (intensity <= 0.01f) return
    for (i in 0 until sparkN) {
      val life = (time * sparkSpeed[i] + sparkPh[i]) % 1f
      val x = sparkX[i] * w + sin(time * 1.7f + sparkPh[i] * 6f) * 14f * dp
      val y = flareY - life * height * 0.38f
      val a = (1f - life) * (0.55f + 0.45f * sin(time * 10f + sparkPh[i] * 20f)) * intensity
      if (a <= 0.02f) continue
      addPaint.shader = null
      addPaint.color = if (i % 2 == 0) 0xFFFFC95A.toInt() else 0xFFFF8A2B.toInt()
      addPaint.alpha = (a * 64f).toInt()
      canvas.drawCircle(x, y, sparkSize[i] * 3.2f, addPaint)
      addPaint.alpha = (a.coerceIn(0f, 1f) * 255f).toInt()
      canvas.drawCircle(x, y, sparkSize[i], addPaint)
    }
  }

  private fun drawParticles(canvas: Canvas, e: Float) {
    if (pCount == 0) return
    for (b in 0 until 6) bucketCnt[b] = 0
    val riseDp = 6f * dp
    for (i in 0 until pCount) {
      if (e < pSpawn[i]) continue
      val start = pStart[i]
      val x: Float
      val y: Float
      if (e < start) {
        // Just released: a small lift and drift off the letter.
        val t = e - pSpawn[i]
        x = pOX[i] + pSwirl[i] * 20f * dp * t
        y = pOY[i] - riseDp * (t / 0.1f)
      } else {
        val raw = ((e - start) / pLen[i]).coerceIn(0f, 1f)
        if (raw >= 0.985f) continue
        val u = raw * raw * (3f - 2f * raw)
        val swirl = sin(u * PI.toFloat()) * pSwirl[i]
        x = pOX[i] + pDX[i] * u - pDY[i] * swirl
        y = pOY[i] + pDY[i] * u + pDX[i] * swirl - riseDp * (1f - u)
      }
      val b = pBucket[i]
      val arr = bucketPts[b]
      val k = bucketCnt[b] * 2
      arr[k] = x
      arr[k + 1] = y
      bucketCnt[b]++
    }
    val widths = floatArrayOf(1.3f * dp, 2.1f * dp, 3.2f * dp)
    for (b in 0 until 6) {
      val n = bucketCnt[b]
      if (n == 0) continue
      glowPoints.color = if (b < 3) 0xFFFFC857.toInt() else 0xFFFF4D3D.toInt()
      val wdt = widths[b % 3]
      if (b % 3 == 2) {
        glowPoints.strokeWidth = wdt * 2.6f
        glowPoints.alpha = 46
        canvas.drawPoints(bucketPts[b], 0, n * 2, glowPoints)
      }
      glowPoints.strokeWidth = wdt
      glowPoints.alpha = 255
      canvas.drawPoints(bucketPts[b], 0, n * 2, glowPoints)
    }
  }

  /** A bright light that swells where the particles meet, contracts, and vanishes. */
  private fun drawClosingLight(canvas: Canvas, w: Float, h: Float, e: Float) {
    if (e < 0.5f) return
    val r = min(w, h) * 0.30f * ciSmooth(0.52f, 0.68f, e) * (1f - ciSmooth(0.80f, 0.94f, e))
    if (r < 1f) return
    drawRadial(canvas, lightShader, logoCx, logoCy, r, r, 1f, addPaint)
    val shader = streakShader ?: return
    addPaint.shader = shader
    addPaint.alpha = 230
    canvas.save()
    canvas.translate(logoCx, logoCy)
    canvas.scale(r * 4.5f / 1000f, 1f)
    canvas.drawRect(-500f, -1.5f * dp, 500f, 1.5f * dp, addPaint)
    canvas.restore()
  }
}
