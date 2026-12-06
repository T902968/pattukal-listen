package echo.music.iad1tya.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A one-time 1-5 star rating prompt. Any rating is accepted as given, and the
 * prompt can always be closed with "Not now" or the back gesture: the user is
 * never forced to rate, or to rate high.
 */
@Composable
fun RatePromptDialog(
  onSubmit: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var stars by rememberSaveable { mutableIntStateOf(0) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Enjoying the app?", fontWeight = FontWeight.SemiBold) },
    text = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Tap a star to rate the app. Your honest rating helps most.")
        Row(
          modifier = Modifier.padding(top = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          for (i in 1..5) {
            Text(
              text = "★",
              fontSize = 36.sp,
              color = if (i <= stars) Color(0xFFFFC53D) else MaterialTheme.colorScheme.outline,
              modifier = Modifier
                .size(44.dp)
                .semantics { contentDescription = "$i star${if (i == 1) "" else "s"}" }
                .clickable { stars = i },
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onSubmit(stars) }, enabled = stars > 0) { Text("Submit") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Not now") }
    },
  )
}
