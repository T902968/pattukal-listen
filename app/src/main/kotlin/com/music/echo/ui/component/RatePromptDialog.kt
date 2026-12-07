package echo.music.iad1tya.ui.component

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.constants.AppRatingKey
import echo.music.iad1tya.constants.MusicLanguagesKey
import echo.music.iad1tya.constants.RatePromptDoneKey
import echo.music.iad1tya.ui.screens.settings.sendBugReport
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long after the language popup is finished the rating popup appears. */
private const val RATE_PROMPT_DELAY_MS = 10_000L

/**
 * Asks for a 1-5 star rating once, [RATE_PROMPT_DELAY_MS] after the first-launch language popup is
 * finished (saved or skipped). Placed next to that popup; it does not change it.
 *
 * Skippable: "Not now" and the back gesture close it, and either that or Submit marks it done, so it
 * never shows again. It never blocks using the app, and any rating from 1 to 5 is sent as given.
 */
@Composable
fun RatePromptHost() {
  val (languages, _) = rememberPreference(MusicLanguagesKey, defaultValue = "")
  val (done, setDone) = rememberPreference(RatePromptDoneKey, defaultValue = false)
  val (_, setRating) = rememberPreference(AppRatingKey, defaultValue = 0)
  var show by rememberSaveable { mutableStateOf(false) }

  // The language popup is finished once something is saved in MusicLanguagesKey (languages or "skipped").
  val languageDone = languages.isNotEmpty()
  LaunchedEffect(languageDone, done) {
    if (languageDone && !done) {
      delay(RATE_PROMPT_DELAY_MS)
      show = true
    }
  }

  if (show && !done) {
    RatePromptDialog(
      onSent = { stars ->
        setRating(stars)
        setDone(true)
        show = false
      },
      onDismiss = {
        setDone(true)
        show = false
      },
    )
  }
}

@Composable
private fun RatePromptDialog(onSent: (Int) -> Unit, onDismiss: () -> Unit) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var stars by rememberSaveable { mutableIntStateOf(0) }
  var feedback by rememberSaveable { mutableStateOf("") }
  var sending by rememberSaveable { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!sending) onDismiss() },
    shape = RoundedCornerShape(28.dp),
    title = { Text("Rate Pattukal", fontWeight = FontWeight.SemiBold) },
    text = {
      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          "Tap a star. Your rating and note are sent to the developer, and your honest rating helps most.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          for (i in 1..5) {
            Text(
              text = "★",
              fontSize = 36.sp,
              color = if (i <= stars) Color(0xFFFFC53D) else MaterialTheme.colorScheme.outline,
              modifier = Modifier
                .size(44.dp)
                .semantics { contentDescription = "$i star${if (i == 1) "" else "s"}" }
                .clickable(enabled = !sending) { stars = i },
            )
          }
        }
        OutlinedTextField(
          value = feedback,
          onValueChange = { feedback = it },
          label = { Text("Feedback (optional)") },
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(top = 4.dp),
        )
      }
    },
    confirmButton = {
      TextButton(
        enabled = stars > 0 && !sending,
        onClick = {
          sending = true
          scope.launch {
            val title = "Pattukal Rating: $stars Star${if (stars == 1) "" else "s"}"
            val body = if (feedback.isBlank()) title else "$title\n\n${feedback.trim()}"
            // Reuses the existing Report a Bug sender (same relay and destination email).
            val ok = sendBugReport(message = body, contact = "", subject = title)
            sending = false
            Toast.makeText(
                context,
                if (ok) "Thanks for rating Pattukal!" else "Could not send. Check your internet and try again.",
                Toast.LENGTH_LONG,
              )
              .show()
            if (ok) onSent(stars)
          }
        },
      ) {
        Text(if (sending) "Sending..." else "Submit")
      }
    },
    dismissButton = { TextButton(enabled = !sending, onClick = onDismiss) { Text("Not now") } },
  )
}
