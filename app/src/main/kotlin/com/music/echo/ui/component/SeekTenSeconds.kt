package echo.music.iad1tya.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player

private const val SEEK_STEP_MS = 10_000L

/** Jump back or forward 10 seconds, clamped to the track. Sits above the existing controls. */
@Composable
fun SeekTenSeconds(player: Player, enabled: Boolean = true, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier.fillMaxWidth().padding(bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TextButton(enabled = enabled, onClick = { player.seekBy(-SEEK_STEP_MS) }) { Text("⟲  10s") }
    TextButton(enabled = enabled, onClick = { player.seekBy(SEEK_STEP_MS) }) { Text("10s  ⟳") }
  }
}

private fun Player.seekBy(deltaMs: Long) {
  val duration = duration.takeIf { it != C.TIME_UNSET && it > 0 }
  val target = (currentPosition + deltaMs).coerceAtLeast(0L)
  seekTo(if (duration != null) target.coerceAtMost(duration) else target)
}
