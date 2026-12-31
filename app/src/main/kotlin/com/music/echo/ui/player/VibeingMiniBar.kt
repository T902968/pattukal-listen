package echo.music.iad1tya.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
  val shape = RoundedCornerShape(26.dp)
  val anyPlaying = e.left.isPlaying || e.right.isPlaying
  Row(
    modifier
      .fillMaxWidth()
      .height(56.dp)
      .buddyGlass(shape, Color(0xFFB388FF), strength = 0.7f)
      .background(Color.Black.copy(alpha = 0.35f))
      .clickable(onClick = onOpen)
      .padding(horizontal = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Half(e.left, Ear.LEFT, Color(0xFF4FC3F7), Modifier.weight(1f))
    Box(
      Modifier.padding(horizontal = 4.dp).size(38.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF4FC3F7), Color(0xFFFF6FB5))))
        .clickable { if (anyPlaying) e.pauseAll() else { e.play(Ear.LEFT); e.play(Ear.RIGHT) } },
      contentAlignment = Alignment.Center,
    ) {
      Icon(painterResource(if (anyPlaying) R.drawable.pause else R.drawable.play), if (anyPlaying) "Pause both" else "Play both", tint = Color.Black, modifier = Modifier.size(20.dp))
    }
    Half(e.right, Ear.RIGHT, Color(0xFFFF6FB5), Modifier.weight(1f))
  }
}

@Composable
private fun Half(state: EarState, ear: Ear, accent: Color, modifier: Modifier) {
  val song = state.current
  Row(modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.25f))) {
      if (song != null) AsyncImage(song.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp))
    }
    Spacer(Modifier.width(6.dp))
    Box {
      Text(
        (if (ear == Ear.LEFT) "L  " else "R  ") + (song?.title ?: "—"),
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        lineHeight = 13.sp,
      )
    }
  }
}
