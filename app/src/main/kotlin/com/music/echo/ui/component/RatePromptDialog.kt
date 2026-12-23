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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import echo.music.iad1tya.constants.AppRatingKey
import echo.music.iad1tya.constants.MusicLanguagesKey
import echo.music.iad1tya.constants.RatePendingSendKey
import echo.music.iad1tya.constants.RatePromptDoneKey
import echo.music.iad1tya.ui.screens.settings.sendBugReport
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun ratingTitle(stars: Int) = "Pattukal Rating: $stars Star${if (stars == 1) "" else "s"}"

/**
 * No automatic popup. Rating only starts when the user taps "Rate the app" in Settings ([RateAppDialog]).
 * This host only re-sends a rating that could not be emailed earlier (offline), silently and without UI.
 */
@Composable
fun RatePromptHost() {
  val (pendingSend, setPendingSend) = rememberPreference(RatePendingSendKey, defaultValue = "")
  // Retry an email that could not be sent last time.
  LaunchedEffect(pendingSend) {
    if (pendingSend.isNotEmpty()) {
      val stars = pendingSend.substringBefore('|').toIntOrNull()
      val feedback = pendingSend.substringAfter('|', "")
      if (stars != null && stars in 1..5) {
        val title = ratingTitle(stars)
        val body = if (feedback.isBlank()) title else "$title\n\n$feedback"
        if (sendBugReport(message = body, contact = "", subject = title)) setPendingSend("")
      } else {
        setPendingSend("")
      }
    }
  }
}

/** Manual rating dialog, opened from Settings. Cancel and outside taps close it without submitting. */
@Composable
fun RateAppDialog(onDismiss: () -> Unit) {
  val (_, setRating) = rememberPreference(AppRatingKey, defaultValue = 0)
  val (_, setDone) = rememberPreference(RatePromptDoneKey, defaultValue = false)
  val (_, setPendingSend) = rememberPreference(RatePendingSendKey, defaultValue = "")
  RatePromptDialog(
    onDismiss = onDismiss,
    onSubmit = { stars, feedback, sent ->
      setRating(stars)
      setDone(true)
      if (!sent) setPendingSend("$stars|${feedback.trim()}")
      onDismiss()
    },
  )
}

@Composable
private fun RatePromptDialog(onDismiss: () -> Unit, onSubmit: (stars: Int, feedback: String, sent: Boolean) -> Unit) {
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
          "Choose your honest rating from 1 to 5 stars. Your rating and note are sent to the developer.",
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
                .semantics {
                  contentDescription = "$i star${if (i == 1) "" else "s"}"
                  selected = i == stars
                }
                .clickable(enabled = !sending) { stars = i },
            )
          }
        }
        OutlinedTextField(
          value = feedback,
          onValueChange = { feedback = it },
          label = { Text("Feedback (optional)") },
          enabled = !sending,
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(top = 4.dp),
        )
      }
    },
    confirmButton = {
      TextButton(
        // Validated: a real star choice from 1 to 5 is required.
        enabled = stars in 1..5 && !sending,
        onClick = {
          val chosen = stars
          if (chosen !in 1..5) return@TextButton
          sending = true
          scope.launch {
            val title = ratingTitle(chosen)
            val body = if (feedback.isBlank()) title else "$title\n\n${feedback.trim()}"
            // Reuses the existing Report a Bug sender (same relay and destination email).
            val sent = sendBugReport(message = body, contact = "", subject = title)
            Toast.makeText(
                context,
                if (sent) "Thanks for rating Pattukal!" else "Saved. It will be sent when you're online.",
                Toast.LENGTH_LONG,
              )
              .show()
            onSubmit(chosen, feedback, sent)
          }
        },
      ) {
        Text(if (sending) "Sending..." else "Submit")
      }
    },
    dismissButton = { TextButton(enabled = !sending, onClick = onDismiss) { Text("Cancel") } },
  )
}
