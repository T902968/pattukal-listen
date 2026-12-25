package echo.music.iad1tya.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.Song

private val CardSoft = Color.White.copy(alpha = 0.75f)

/** A listener type worked out only from real listening data; null when there is not enough history. */
internal class RecapPersonality(val title: String, val blurb: String)

internal fun recapPersonality(stats: ReplayStats?): RecapPersonality? {
  if (stats == null || stats.plays < 10 || stats.totalMs <= 0L) return null
  val night = (0..4).sumOf { stats.hourMs[it] } + (22..23).sumOf { stats.hourMs[it] }
  val nightShare = night.toDouble() / stats.totalMs
  val repeatRatio = 1.0 - stats.uniqueSongs.toDouble() / stats.plays
  val discoveryRatio = stats.uniqueSongs.toDouble() / stats.plays
  return when {
    nightShare >= 0.35 ->
      RecapPersonality("Night Listener", "${(nightShare * 100).toInt()}% of your listening happened late at night.")
    repeatRatio >= 0.55 ->
      RecapPersonality("Repeat Champion", "You replayed songs a lot: ${stats.plays} plays across only ${stats.uniqueSongs} songs.")
    discoveryRatio >= 0.75 && stats.plays >= 25 ->
      RecapPersonality("Discovery Seeker", "${stats.uniqueSongs} different songs in ${stats.plays} plays. You rarely repeat.")
    stats.longestStreak >= 7 ->
      RecapPersonality("Daily Devotee", "Your longest streak was ${stats.longestStreak} days in a row.")
    else ->
      RecapPersonality("Melody Explorer", "A balanced mix: ${stats.uniqueSongs} songs across ${stats.activeDays} listening days.")
  }
}

@Composable
internal fun RecapPersonalityPage(personality: RecapPersonality, year: Int) {
  val p by animateFloatAsState(1f, tween(900), label = "personality")
  Column(
    Modifier.fillMaxSize().padding(28.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text("YOUR MUSIC PERSONALITY", color = CardSoft, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(18.dp))
    Box(
      Modifier.size(150.dp).graphicsLayer { scaleX = p; scaleY = p; rotationZ = (1f - p) * -40f }
        .clip(CircleShape)
        .background(Brush.sweepGradient(listOf(Color(0xFF7C4DFF), Color(0xFFFF4081), Color(0xFFFFC107), Color(0xFF00E5FF), Color(0xFF7C4DFF)))),
      contentAlignment = Alignment.Center,
    ) {
      Box(Modifier.size(132.dp).clip(CircleShape).background(Color(0xFF0B0B14)), contentAlignment = Alignment.Center) {
        Text("$year", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
      }
    }
    Spacer(Modifier.height(24.dp))
    Text(personality.title, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    Spacer(Modifier.height(10.dp))
    Text(personality.blurb, color = CardSoft, fontSize = 16.sp, textAlign = TextAlign.Center)
  }
}

/** The collectible card: hold and drag to tilt it in 3D, tap to flip, swipe for another variation. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecapCollectiblePage(
  year: Int,
  minutes: Long,
  stats: ReplayStats?,
  topSong: Song?,
  topArtist: Artist?,
  personality: RecapPersonality?,
) {
  val pager = rememberPagerState(pageCount = { 3 })
  Column(Modifier.fillMaxSize().padding(top = 56.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("YOUR COLLECTIBLE CARD", color = CardSoft, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
    Text("Tap to flip, hold to tilt, swipe for more", color = CardSoft, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
    HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 36.dp), pageSpacing = 16.dp) { variation ->
      CollectibleCard(variation, year, minutes, stats, topSong, topArtist, personality)
    }
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      repeat(3) { i ->
        Box(Modifier.size(if (i == pager.currentPage) 9.dp else 6.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.4f)))
      }
    }
  }
}

@Composable
private fun CollectibleCard(
  variation: Int,
  year: Int,
  minutes: Long,
  stats: ReplayStats?,
  topSong: Song?,
  topArtist: Artist?,
  personality: RecapPersonality?,
) {
  var flipped by remember { mutableStateOf(false) }
  var tiltX by remember { mutableFloatStateOf(0f) }
  var tiltY by remember { mutableFloatStateOf(0f) }
  val flip by animateFloatAsState(if (flipped) 180f else 0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "flip")
  val ax by animateFloatAsState(tiltX, spring(stiffness = Spring.StiffnessMedium), label = "tx")
  val ay by animateFloatAsState(tiltY, spring(stiffness = Spring.StiffnessMedium), label = "ty")
  val gradient =
    when (variation) {
      0 -> listOf(Color(0xFF5B2A86), Color(0xFF7F53AC), Color(0xFF2C5364))
      1 -> listOf(Color(0xFF0F2027), Color(0xFF00796B), Color(0xFF203A43))
      else -> listOf(Color(0xFF42275A), Color(0xFFB24592), Color(0xFFF15F79))
    }
  val image = if (variation == 1) topArtist?.artist?.thumbnailUrl ?: topSong?.song?.thumbnailUrl else topSong?.song?.thumbnailUrl
  Box(
    Modifier.fillMaxSize().padding(vertical = 6.dp)
      .pointerInput(Unit) {
        detectDragGestures(
          onDragEnd = { tiltX = 0f; tiltY = 0f },
          onDragCancel = { tiltX = 0f; tiltY = 0f },
        ) { change, drag ->
          change.consume()
          tiltY = (tiltY + drag.x * 0.12f).coerceIn(-18f, 18f)
          tiltX = (tiltX - drag.y * 0.12f).coerceIn(-18f, 18f)
        }
      }
      .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { flipped = !flipped }
      .graphicsLayer {
        rotationY = flip + ay
        rotationX = ax
        cameraDistance = 14f * density
      },
  ) {
    val showBack = flip > 90f
    Box(
      Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))
        .background(Brush.linearGradient(gradient))
        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
        .graphicsLayer { if (showBack) rotationY = 180f },
    ) {
      // glassy sheen that moves with the tilt
      Box(
        Modifier.fillMaxSize().background(
          Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.0f), Color.White.copy(alpha = 0.14f + (ay / 18f) * 0.08f), Color.White.copy(alpha = 0f)),
            start = androidx.compose.ui.geometry.Offset(0f, 0f),
            end = androidx.compose.ui.geometry.Offset(600f + ay * 20f, 900f),
          )
        )
      )
      if (!showBack) {
        Column(Modifier.fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("PATTUKAL", color = Color.White, fontWeight = FontWeight.Black, letterSpacing = 3.sp, fontSize = 13.sp)
            Text("RECAP $year", color = CardSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }
          Spacer(Modifier.height(18.dp))
          AsyncImage(
            model = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth(0.82f).weight(1f, fill = false).androidxSquare()
              .clip(if (variation == 1) CircleShape else RoundedCornerShape(20.dp))
              .background(Color.Black.copy(alpha = 0.25f)),
          )
          Spacer(Modifier.height(16.dp))
          val (label, main, sub) =
            when (variation) {
              0 -> Triple("TOP SONG", topSong?.song?.title ?: "-", topSong?.artists?.joinToString { it.name }.orEmpty())
              1 -> Triple("TOP ARTIST", topArtist?.artist?.name ?: "-", "${"%,d".format(minutes)} minutes this year")
              else -> Triple("LISTENER TYPE", personality?.title ?: "Music lover", "${stats?.activeDays ?: 0} active days")
            }
          Text(label, color = CardSoft, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
          Text(main, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
          if (sub.isNotBlank()) Text(sub, color = CardSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      } else {
        Column(Modifier.fillMaxSize().padding(26.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
          Text("MY $year IN NUMBERS", color = CardSoft, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(20.dp))
          CardStat("%,d".format(minutes), "minutes listened")
          CardStat("%,d".format(stats?.plays ?: 0), "plays")
          CardStat("${stats?.uniqueSongs ?: 0}", "different songs")
          CardStat("${stats?.activeDays ?: 0}", "active days")
          personality?.let { Text(it.title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.padding(top = 16.dp)) }
        }
      }
    }
  }
}

private fun Modifier.androidxSquare(): Modifier = this.aspectRatio(1f)

@Composable
private fun CardStat(value: String, label: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
    Text(value, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
    Text(label, color = CardSoft, fontSize = 13.sp)
  }
}

/** Closing screen with the actions the user asked for. */
@Composable
internal fun RecapFinalePage(
  year: Int,
  minutes: Long,
  topSong: Song?,
  topArtist: Artist?,
  personality: RecapPersonality?,
  onReplay: () -> Unit,
  onPlayTopSongs: () -> Unit,
  onShare: () -> Unit,
  onHome: () -> Unit,
) {
  Column(
    Modifier.fillMaxSize().padding(28.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text("PATTUKAL RECAP $year", color = CardSoft, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(14.dp))
    Text("That was your $year.", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    Spacer(Modifier.height(14.dp))
    topSong?.let { Text("Top song: ${it.song.title}", color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center) }
    topArtist?.let { Text("Top artist: ${it.artist.name}", color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center) }
    Text("${"%,d".format(minutes)} minutes of music", color = CardSoft, fontSize = 15.sp)
    personality?.let { Text(it.title, color = Color(0xFFFFD54F), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
    Spacer(Modifier.height(26.dp))
    FinaleButton("Play my top songs", true, onPlayTopSongs)
    FinaleButton("Share my Recap", false, onShare)
    FinaleButton("Replay Recap", false, onReplay)
    FinaleButton("Return to Home", false, onHome)
  }
}

@Composable
private fun FinaleButton(label: String, primary: Boolean, onClick: () -> Unit) {
  Box(
    Modifier.padding(vertical = 5.dp).fillMaxWidth(0.82f).clip(CircleShape)
      .background(if (primary) Color.White else Color.White.copy(alpha = 0.16f))
      .clickable(onClick = onClick).padding(vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(label, color = if (primary) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
  }
}
