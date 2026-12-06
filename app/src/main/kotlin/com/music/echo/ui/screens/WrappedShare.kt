package echo.music.iad1tya.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Draws the shareable Wrapped card (1080 x 1920) from the listener's real statistics and opens the
 * Android share sheet. Nothing here is estimated: every number comes from the play history.
 */
object WrappedShare {
  private const val W = 1080
  private const val H = 1920

  /** @param songs title to artist, best first. @param daysElapsed days of [year] so far (>= 1). */
  suspend fun share(
    context: Context,
    year: Int,
    minutes: Long,
    daysElapsed: Int,
    songs: List<Pair<String, String>>,
    artists: List<String>,
    artworkUrl: String?,
  ) {
    val file =
      withContext(Dispatchers.IO) {
        val artwork =
          artworkUrl?.let {
            runCatching {
              context.imageLoader
                .execute(ImageRequest.Builder(context).data(it).size(720).allowHardware(false).build())
                .image
                ?.toBitmap()
            }.getOrNull()
          }
        val bmp = render(year, minutes, daysElapsed, songs, artists, artwork)
        val dir = File(context.cacheDir, "wrapped").apply { mkdirs() }
        val out = File(dir, "pattukal-wrapped-$year.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        out
      }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
    val send =
      Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "My Pattukal Wrapped $year")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(send, "Share your Wrapped").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

  private fun render(
    year: Int,
    minutes: Long,
    daysElapsed: Int,
    songs: List<Pair<String, String>>,
    artists: List<String>,
    artwork: Bitmap?,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    bg.shader =
      LinearGradient(0f, 0f, 0f, H.toFloat(), intArrayOf(0xFF12033A.toInt(), 0xFF7B1FA2.toInt(), 0xFFFF4FA3.toInt()), null, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bg)

    fun paint(size: Float, bold: Boolean, alpha: Int = 255) =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(alpha, 255, 255, 255)
        textSize = size
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
      }
    fun text(s: String, x: Float, y: Float, p: TextPaint, maxW: Float = W - 2 * x) {
      c.drawText(TextUtils.ellipsize(s, p, maxW, TextUtils.TruncateAt.END).toString(), x, y, p)
    }

    val m = 90f
    text("PATTUKAL WRAPPED $year", m, 150f, paint(36f, true, 200).apply { letterSpacing = 0.18f })
    text("%,d".format(minutes), m, 420f, paint(190f, true))
    text("minutes of music", m, 500f, paint(52f, true, 230))
    val avg = minutes / daysElapsed.coerceAtLeast(1)
    text("About ${minutes / 60} hours, ${avg} min a day on average", m, 570f, paint(36f, false, 200))

    var y = 650f
    if (artwork != null) {
      val size = 420f
      val rect = RectF(m, y, m + size, y + size)
      val clip = Path().apply { addRoundRect(rect, 48f, 48f, Path.Direction.CW) }
      c.save()
      c.clipPath(clip)
      c.drawBitmap(artwork, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
      c.restore()
      val tx = m + size + 40f
      text("TOP SONG", tx, y + 70f, paint(30f, true, 180).apply { letterSpacing = 0.15f })
      songs.firstOrNull()?.let {
        text(it.first, tx, y + 150f, paint(52f, true), W - tx - m)
        text(it.second, tx, y + 210f, paint(36f, false, 210), W - tx - m)
      }
      artists.firstOrNull()?.let {
        text("TOP ARTIST", tx, y + 300f, paint(30f, true, 180).apply { letterSpacing = 0.15f })
        text(it, tx, y + 370f, paint(48f, true), W - tx - m)
      }
      y += size + 90f
    } else {
      songs.firstOrNull()?.let {
        text("TOP SONG", m, y + 40f, paint(30f, true, 180).apply { letterSpacing = 0.15f })
        text(it.first, m, y + 110f, paint(56f, true))
        text(it.second, m, y + 170f, paint(36f, false, 210))
      }
      artists.firstOrNull()?.let {
        text("TOP ARTIST", m, y + 270f, paint(30f, true, 180).apply { letterSpacing = 0.15f })
        text(it, m, y + 340f, paint(52f, true))
      }
      y += 440f
    }

    text("YOUR TOP SONGS", m, y, paint(30f, true, 180).apply { letterSpacing = 0.15f })
    y += 30f
    songs.take(5).forEachIndexed { i, (title, artist) ->
      y += 92f
      text("${i + 1}", m, y, paint(44f, true, 160), 60f)
      text(title, m + 70f, y, paint(44f, true), W - m - 70f - m)
      text(artist, m + 70f, y + 40f, paint(30f, false, 190), W - m - 70f - m)
      y += 40f
    }

    text("Pattukal · Your music, your vibe.", m, H - 90f, paint(32f, false, 200))
    return bmp
  }
}
