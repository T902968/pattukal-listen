package echo.music.iad1tya.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.playback.vibeing.Ear
import echo.music.iad1tya.playback.vibeing.EarState
import echo.music.iad1tya.playback.vibeing.VibeingSession
import echo.music.iad1tya.ui.buddy.buddyGlass

/**
 * Compact split bar shown while a Vibeing Together session is active and its screen is not open: the left song on the
 * blue half, the right song on the pink half, a pause/play for both, and a tap anywhere else to reopen the session.
 * It is its own composable, so the ordinary mini-player is not touched and cannot overwrite the dual session.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VibeingMiniBar(onOpen: () -> Unit, modifier: Modifier = Modifier) {
  val engine by VibeingSession.engine.collectAsState()
  val e = engine ?: return
  val blue = Color(0xFF4FC3F7)
  val pink = Color(0xFFFF6FB5)
  val shape = RoundedCornerShape(30.dp)
  val anyPlaying = e.left.isPlaying || e.right.isPlaying
  Row(
    modifier
      .fillMaxWidth()
      .height(64.dp)
      .clip(shape)
      .background(Brush.horizontalGradient(listOf(blue.copy(alpha = 0.22f), Color(0xE6101018), Color(0xE6101018), pink.copy(alpha = 0.22f))))
      .background(Color(0xCC0B0B12))
      .border(1.dp, Brush.horizontalGradient(listOf(blue.copy(alpha = 0.8f), Color.White.copy(alpha = 0.15f), pink.copy(alpha = 0.8f))), shape)
      .clickable(onClick = onOpen)
      .padding(start = 8.dp, end = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Half(e.left, "LEFT", blue, Modifier.weight(1f))
    Box(
      Modifier.padding(horizontal = 6.dp).size(42.dp).clip(CircleShape)
        .background(Brush.linearGradient(listOf(blue, pink)))
        .clickable { if (anyPlaying) e.pauseAll() else { e.play(Ear.LEFT); e.play(Ear.RIGHT) } },
      contentAlignment = Alignment.Center,
    ) {
      Icon(painterResource(if (anyPlaying) R.drawable.pause else R.drawable.play), if (anyPlaying) "Pause both" else "Play both", tint = Color.Black, modifier = Modifier.size(22.dp))
    }
    Half(e.right, "RIGHT", pink, Modifier.weight(1f))
    // Ends the whole Vibeing Together session (both ears stop and resources are released).
    Box(
      Modifier.padding(start = 6.dp).size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))
        .clickable { VibeingSession.exit() },
      contentAlignment = Alignment.Center,
    ) {
      Icon(painterResource(R.drawable.close), "Exit Vibeing Together", tint = Color.White, modifier = Modifier.size(16.dp))
    }
  }
}

@Composable
private fun Half(state: EarState, label: String, accent: Color, modifier: Modifier) {
  val song = state.current
  Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.25f))) {
      if (song != null) AsyncImage(song.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp))
    }
    Spacer(Modifier.width(8.dp))
    Column(verticalArrangement = Arrangement.Center) {
      Text(label, color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, maxLines = 1)
      Text(
        song?.title ?: "—",
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
