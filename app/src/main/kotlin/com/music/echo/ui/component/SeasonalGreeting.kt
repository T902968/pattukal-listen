package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.stringPreferencesKey
import echo.music.iad1tya.utils.rememberPreference
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private val IndiaZone: ZoneId = ZoneId.of("Asia/Kolkata")

/** The last greeting the person has already seen, so each wish appears once and never nags. */
private val SeasonalGreetingShownKey = stringPreferencesKey("seasonal_greeting_shown")

private class Greeting(
  val key: String,
  val title: String,
  val message: String,
  val sky: List<Color>,
  val dots: List<Color>,
)

/** Christmas Day (25 December) and New Year's Day (1 January) in Indian Standard Time, midnight to midnight. */
private fun greetingFor(now: ZonedDateTime): Greeting? =
  when {
    now.monthValue == 12 && now.dayOfMonth == 25 ->
      Greeting(
        key = "christmas-${now.year}",
        title = "Happy Christmas",
        message = "Wishing you a day full of warmth, joy and the songs you love.",
        sky = listOf(Color(0xFF07130F), Color(0xFF14352A), Color(0xFF4A1219)),
        dots = listOf(Color.White, Color(0xFFFF5468), Color(0xFFFFE08A)),
      )
    now.monthValue == 1 && now.dayOfMonth == 1 ->
      Greeting(
        key = "newyear-${now.year}",
        title = "Happy New Year ${now.year}",
        message = "Here's to a new year of great music. Thank you for listening with Pattukal.",
        sky = listOf(Color(0xFF05060F), Color(0xFF1B1745), Color(0xFF3B2160)),
        dots = listOf(Color(0xFFFFD36B), Color(0xFFFF7BD0), Color(0xFF7BD8FF)),
      )
    else -> null
  }

/** The next 00:00 IST at which the greeting can start or stop applying. */
private fun nextBoundary(now: ZonedDateTime): ZonedDateTime {
  var best: ZonedDateTime? = null
  for (year in now.year - 1..now.year + 1) {
    for ((month, day) in listOf(12 to 25, 12 to 26, 1 to 1, 1 to 2)) {
      val t = ZonedDateTime.of(year, month, day, 0, 0, 0, 0, now.zone)
      if (t.isAfter(now) && (best == null || t.isBefore(best))) best = t
    }
  }
  return best ?: now.plusDays(1)
}

/**
 * Wishes everyone a Happy Christmas on 25 December and a Happy New Year from 00:00 on 1 January, in Indian Standard
 * Time. It waits for the startup screen to finish, shows once per occasion, and re-checks at each midnight boundary
 * so someone who has the app open at 12:00 AM gets the wish at that moment.
 */
@Composable
fun SeasonalGreetingHost() {
  val startupDone by PattukalStartup.done.collectAsState()
  var now by remember { mutableStateOf(ZonedDateTime.now(IndiaZone)) }
  val (lastShown, setLastShown) = rememberPreference(SeasonalGreetingShownKey, "")

  LaunchedEffect(Unit) {
    while (true) {
      val current = ZonedDateTime.now(IndiaZone)
      now = current
      // Sleep until just past the next boundary, but wake at least every six hours in case the clock or zone moved.
      val untilBoundary = Duration.between(current, nextBoundary(current)).toMillis()
      delay((untilBoundary + 500L).coerceIn(1_000L, 6L * 3_600_000L))
    }
  }

  val greeting = greetingFor(now) ?: return
  if (!startupDone || lastShown == greeting.key) return
  GreetingDialog(greeting) { setLastShown(greeting.key) }
}

@Composable
private fun GreetingDialog(greeting: Greeting, onDismiss: () -> Unit) {
  Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    val transition = rememberInfiniteTransition(label = "greeting")
    val phase by
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "greeting-phase",
      )
    val seeds = remember { List(26) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat()) } }
    Box(
      Modifier.padding(24.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(32.dp))
        .background(Brush.verticalGradient(greeting.sky))
        .padding(28.dp),
      contentAlignment = Alignment.Center,
    ) {
      // Slow falling snow / confetti. Whole-number speeds keep the loop seamless.
      Canvas(Modifier.matchParentSize()) {
        seeds.forEachIndexed { i, (sx, sy, sz) ->
          val laps = 1 + (sz * 2f).toInt()
          val y = ((sy + phase * laps) % 1f) * size.height
          val x = (sx + 0.03f * sin(phase * 2f * PI.toFloat() + i)) * size.width
          drawCircle(
            color = greeting.dots[i % greeting.dots.size].copy(alpha = 0.30f + 0.55f * sz),
            radius = (1.5f + 2.5f * sz) * density,
            center = Offset(x, y),
          )
        }
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("PATTUKAL", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, letterSpacing = 4.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        Text(
          greeting.title,
          color = Color.White,
          fontSize = 36.sp,
          lineHeight = 40.sp,
          fontWeight = FontWeight.Black,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(greeting.message, color = Color.White.copy(alpha = 0.82f), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        Button(
          onClick = onDismiss,
          colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0B1E3D)),
        ) {
          Text("Thank you", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
