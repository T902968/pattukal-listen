package echo.music.iad1tya.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.EventWithSong
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.ui.component.glassSurface
import echo.music.iad1tya.ui.utils.resize
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pattukal Recap story pages. The storytelling layout (opener with a cover wall, ranked artists with faces,
 * ranked songs, listening clock, months, summary card) follows BitChord's Replay (GPL-3.0, kushagrasinghx/BitChord)
 * and is combined with the Echo Music Wrapped sections (albums, highlights, final card). Everything here is computed
 * from Pattukal's own listening history; nothing is invented, and a page with no data behind it is left out.
 */

internal class ReplayStats(
  val hourMs: LongArray,
  val monthMs: LongArray,
  val weekdayMs: LongArray,
  val busiestDay: LocalDate?,
  val busiestDayMs: Long,
  val activeDays: Int,
  val peakHour: Int,
  val plays: Int,
  val uniqueSongs: Int,
  val longestStreak: Int,
  val playCounts: Map<String, Int>,
  val totalMs: Long,
)

private fun computeStats(events: List<EventWithSong>): ReplayStats {
  val hours = LongArray(24)
  val months = LongArray(12)
  val weekdays = LongArray(7)
  val perDay = HashMap<LocalDate, Long>()
  val counts = HashMap<String, Int>()
  var total = 0L
  for (e in events) {
    val t = e.event.timestamp
    val ms = e.event.playTime.coerceAtLeast(0L)
    total += ms
    hours[t.hour] += ms
    months[t.monthValue - 1] += ms
    weekdays[t.dayOfWeek.value - 1] += ms
    val d = t.toLocalDate()
    perDay[d] = (perDay[d] ?: 0L) + ms
    counts[e.event.songId] = (counts[e.event.songId] ?: 0) + 1
  }
  val best = perDay.entries.maxByOrNull { it.value }
  val peak = hours.indices.maxByOrNull { hours[it] } ?: 0
  // Longest run of consecutive calendar days that have at least one play.
  var streak = 0
  var longest = 0
  var previous: LocalDate? = null
  for (d in perDay.keys.sorted()) {
    streak = if (previous != null && previous.plusDays(1) == d) streak + 1 else 1
    if (streak > longest) longest = streak
    previous = d
  }
  return ReplayStats(hours, months, weekdays, best?.key, best?.value ?: 0L, perDay.size, peak, events.size, counts.size, longest, counts, total)
}

@Composable
internal fun rememberReplayStats(from: Long, to: Long): State<ReplayStats?> {
  val database = LocalDatabase.current
  return produceState<ReplayStats?>(initialValue = null, from, to) {
    database.eventsForPeriod(from, to).collect { events ->
      value = withContext(Dispatchers.Default) { computeStats(events) }
    }
  }
}

private val Soft = Color.White.copy(alpha = 0.72f)

@Composable
private fun Label(text: String) {
  Text(text, fontSize = 12.sp, letterSpacing = 4.sp, color = Soft, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

/** 0 -> 1 reveal that restarts every time the page becomes active, with an optional stagger. */
@Composable
private fun rememberReveal(active: Boolean, delayMs: Int = 0): Float {
  val a = remember { Animatable(0f) }
  LaunchedEffect(active) {
    if (active) {
      a.snapTo(0f)
      kotlinx.coroutines.delay(delayMs.toLong())
      a.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    } else {
      a.snapTo(0f)
    }
  }
  return a.value
}

/** Round avatar. Shows the artist's face, or their initial while the image is missing or still loading. */
@Composable
internal fun ReplayFace(image: String?, name: String, size: Dp, modifier: Modifier = Modifier) {
  Box(
    modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFFF4FA3), Color(0xFF7C5CFF)))),
    contentAlignment = Alignment.Center,
  ) {
    Text(name.trim().take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.42f).sp)
    if (!image.isNullOrBlank()) {
      AsyncImage(model = image.resize(400, 400), contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
  }
}

@Composable
private fun RankRow(rank: Int, title: String, subtitle: String, image: String?, circular: Boolean, active: Boolean, big: Boolean = false) {
  val p = rememberReveal(active, delayMs = 120 + rank * 110)
  val size = if (big) 76.dp else 56.dp
  Row(
    Modifier.fillMaxWidth().graphicsLayer { alpha = p; translationX = (1f - p) * 60f }
      .clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = if (big) 0.16f else 0.09f)).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("$rank", fontSize = if (big) 30.sp else 20.sp, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.width(36.dp), textAlign = TextAlign.Center)
    if (circular) {
      ReplayFace(image, title, size)
    } else {
      Box(Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f))) {
        AsyncImage(model = image?.resize(300, 300), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      }
    }
    Column(Modifier.weight(1f).padding(start = 12.dp)) {
      Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (big) 20.sp else 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
      if (subtitle.isNotBlank()) Text(subtitle, color = Soft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
internal fun ReplayOpener(year: Int, songs: List<Song>, active: Boolean) {
  val p = rememberReveal(active)
  val covers = songs.mapNotNull { it.song.thumbnailUrl }.distinct()
  Box(Modifier.fillMaxSize()) {
    // Cover wall: the year's top songs tiled behind the title, tilted and faded.
    if (covers.isNotEmpty()) {
      Column(
        Modifier.fillMaxSize().graphicsLayer { rotationZ = -10f; scaleX = 1.35f; scaleY = 1.35f; alpha = 0.5f * p },
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        for (r in 0 until 5) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in 0 until 3) {
              val url = covers[(r * 3 + c) % covers.size]
              AsyncImage(model = url.resize(300, 300), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(112.dp).clip(RoundedCornerShape(16.dp)))
            }
          }
        }
      }
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.7f)))))
    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
      Label("PATTUKAL")
      Spacer(Modifier.height(14.dp))
      Text("Recap", fontSize = 64.sp, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.graphicsLayer { alpha = p; translationY = (1f - p) * 40f })
      Text("$year", fontSize = 64.sp, fontWeight = FontWeight.Black, color = Color(0xFFFF7AC0), modifier = Modifier.graphicsLayer { alpha = p; translationY = (1f - p) * 60f })
      Spacer(Modifier.height(16.dp))
      Text("Your year in music, from the songs you really played.", fontSize = 15.sp, color = Soft, textAlign = TextAlign.Center)
      Spacer(Modifier.height(34.dp))
      Text("Tap  →", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
    }
  }
}

@Composable
internal fun ReplayArtists(artists: List<Artist>, active: Boolean) {
  Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 28.dp), verticalArrangement = Arrangement.Center) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
      Label("YOUR TOP ARTISTS")
      Spacer(Modifier.height(6.dp))
      Text("The voices of your year", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
    }
    Spacer(Modifier.height(18.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      artists.take(5).forEachIndexed { i, a ->
        RankRow(i + 1, a.artist.name, "", a.artist.thumbnailUrl, circular = true, active = active, big = i == 0)
      }
      if (artists.isEmpty()) Text("Listen a little more to see your artists.", color = Soft)
    }
  }
}

@Composable
internal fun ReplaySongs(songs: List<Song>, active: Boolean) {
  Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 28.dp), verticalArrangement = Arrangement.Center) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
      Label("YOUR TOP SONGS")
      Spacer(Modifier.height(6.dp))
      Text("On repeat", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
    }
    Spacer(Modifier.height(18.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      songs.take(5).forEachIndexed { i, s ->
        RankRow(i + 1, s.song.title, s.artists.joinToString { it.name }, s.song.thumbnailUrl, circular = false, active = active, big = i == 0)
      }
    }
  }
}

private fun hourText(h: Int): String = LocalTime.of(h, 0).format(DateTimeFormatter.ofPattern("h a"))

@Composable
internal fun ReplayClock(stats: ReplayStats?, active: Boolean) {
  val p = rememberReveal(active)
  Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Label("YOUR LISTENING CLOCK")
    Spacer(Modifier.height(18.dp))
    if (stats == null || stats.hourMs.all { it == 0L }) {
      Text("Your clock fills in as you listen.", color = Soft)
      return@Column
    }
    val peak = stats.peakHour
    val kind = when (peak) {
      in 5..10 -> "Early bird"
      in 11..16 -> "Daytime listener"
      in 17..21 -> "Evening listener"
      else -> "Night owl"
    }
    Text(hourText(peak), fontSize = 72.sp, fontWeight = FontWeight.Black, color = Color.White)
    Text("is when you press play the most", fontSize = 16.sp, color = Soft)
    Spacer(Modifier.height(6.dp))
    Text(kind, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF7AC0))
    Spacer(Modifier.height(28.dp))
    val max = stats.hourMs.max().coerceAtLeast(1L).toFloat()
    Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
      for (h in 0 until 24) {
        val frac = (stats.hourMs[h] / max).coerceIn(0.04f, 1f)
        Box(
          Modifier.weight(1f).fillMaxHeight(frac * p).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
            .background(if (h == peak) Color(0xFFFF7AC0) else Color.White.copy(alpha = 0.35f)),
        )
      }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
      for (t in listOf("12a", "6a", "12p", "6p", "11p")) Text(t, color = Soft, fontSize = 11.sp)
    }
    Spacer(Modifier.height(20.dp))
    val favouriteDay = stats.weekdayMs.indices.maxByOrNull { stats.weekdayMs[it] } ?: 0
    Text(
      "Favourite day: " + java.time.DayOfWeek.of(favouriteDay + 1).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()),
      fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.SemiBold,
    )
    val perDay = stats.totalMs / 60000L / stats.activeDays.coerceAtLeast(1)
    Text("$perDay min on an average listening day", fontSize = 14.sp, color = Soft, modifier = Modifier.padding(top = 4.dp))
  }
}

@Composable
internal fun ReplayMonths(stats: ReplayStats?, active: Boolean) {
  val p = rememberReveal(active)
  Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Label("YOUR YEAR, MONTH BY MONTH")
    Spacer(Modifier.height(18.dp))
    if (stats == null || stats.monthMs.all { it == 0L }) {
      Text("Your months fill in as you listen.", color = Soft)
      return@Column
    }
    val max = stats.monthMs.max().coerceAtLeast(1L).toFloat()
    val top = stats.monthMs.indices.maxByOrNull { stats.monthMs[it] } ?: 0
    val names = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
    Text(java.time.Month.of(top + 1).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White)
    Text("was your biggest month", fontSize = 16.sp, color = Soft)
    Spacer(Modifier.height(26.dp))
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
      for (m in 0 until 12) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier.fillMaxWidth().fillMaxHeight(((stats.monthMs[m] / max) * 0.85f * p).coerceAtLeast(0.02f))
              .clip(RoundedCornerShape(6.dp)).background(if (m == top) Color(0xFFFF7AC0) else Color.White.copy(alpha = 0.35f)),
          )
          Text(names[m], color = Soft, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
      }
    }
    Spacer(Modifier.height(22.dp))
    stats.busiestDay?.let { d ->
      val min = stats.busiestDayMs / 60000L
      Text(
        "Biggest day: ${d.format(DateTimeFormatter.ofPattern("d MMM"))} · $min min",
        fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.SemiBold,
      )
    }
    Text("${stats.activeDays} days with music", fontSize = 14.sp, color = Soft, modifier = Modifier.padding(top = 4.dp))
  }
}

@Composable
internal fun ReplaySummary(year: Int, minutes: Long, songs: List<Song>, artists: List<Artist>, stats: ReplayStats?, name: String, active: Boolean) {
  val p = rememberReveal(active)
  Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Column(
      Modifier.fillMaxWidth().alpha(p).graphicsLayer { scaleX = 0.94f + 0.06f * p; scaleY = 0.94f + 0.06f * p }
        .glassSurface(RoundedCornerShape(30.dp), Color(0xFF0B1E3D)).padding(20.dp),
    ) {
      Label("PATTUKAL RECAP $year")
      Spacer(Modifier.height(10.dp))
      Text(
        if (name.isNotBlank()) "${name.trim().substringBefore(' ')}'s year in music" else "Your year in music",
        fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
      )
      // A one-line read of the listener, only when there is a listening clock to read it from.
      if (stats != null && stats.hourMs.any { it > 0L }) {
        val kind = when (stats.peakHour) {
          in 5..10 -> "an early-bird listener"
          in 11..16 -> "a daytime listener"
          in 17..21 -> "an evening listener"
          else -> "a night-owl listener"
        }
        val lead = artists.firstOrNull()?.artist?.name
        Text(
          if (lead != null) "You are $kind, and $lead led the way." else "You are $kind.",
          fontSize = 14.sp, color = Soft, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center,
        )
      }
      Spacer(Modifier.height(16.dp))
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SummaryColumn("TOP ARTISTS", artists.take(5).map { it.artist.name }, Modifier.weight(1f))
        SummaryColumn("TOP SONGS", songs.take(5).map { it.song.title }, Modifier.weight(1f))
      }
      Spacer(Modifier.height(18.dp))
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryStat("MINUTES", "%,d".format(minutes), Modifier.weight(1f))
        SummaryStat("PLAYS", "%,d".format(stats?.plays ?: 0), Modifier.weight(1f))
        SummaryStat("DAYS", "${stats?.activeDays ?: 0}", Modifier.weight(1f))
      }
    }
    Spacer(Modifier.height(18.dp))
    Text("Use the share button to send your Recap.", color = Soft, fontSize = 13.sp, textAlign = TextAlign.Center)
  }
}

@Composable
private fun SummaryColumn(title: String, names: List<String>, modifier: Modifier) {
  Column(modifier) {
    Text(title, color = Soft, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    names.forEachIndexed { i, n ->
      Text("${i + 1}  $n", color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 2.dp))
    }
  }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier) {
  Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f)).padding(12.dp)) {
    Text(label, color = Soft, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
    Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
  }
}

/** Total songs: how many plays, across how many different songs, artists and albums. */
@Composable
internal fun RecapPlays(stats: ReplayStats?, artistCount: Int, albumCount: Int, active: Boolean) {
  val plays = stats?.plays ?: 0
  val count = remember { Animatable(0f) }
  LaunchedEffect(active, plays) {
    if (active) { count.snapTo(0f); count.animateTo(plays.toFloat(), tween(1800, easing = FastOutSlowInEasing)) }
  }
  Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Label("SONGS YOU PLAYED")
    Spacer(Modifier.height(18.dp))
    Text("%,d".format(count.value.toInt()), fontSize = 88.sp, fontWeight = FontWeight.Black, color = Color.White, lineHeight = 90.sp)
    Text("plays this year", fontSize = 22.sp, color = Color.White.copy(alpha = 0.9f), fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(30.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      SummaryStat("SONGS", "%,d".format(stats?.uniqueSongs ?: 0), Modifier.weight(1f))
      SummaryStat("ARTISTS", "%,d".format(artistCount), Modifier.weight(1f))
      SummaryStat("ALBUMS", "%,d".format(albumCount), Modifier.weight(1f))
    }
    Spacer(Modifier.height(14.dp))
    Text("Different songs, artists and albums you played.", fontSize = 13.sp, color = Soft, textAlign = TextAlign.Center)
  }
}

@Composable
internal fun RecapAlbums(albums: List<Album>, active: Boolean) {
  Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 28.dp), verticalArrangement = Arrangement.Center) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
      Label("YOUR TOP ALBUMS")
      Spacer(Modifier.height(6.dp))
      Text("Records you kept coming back to", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(18.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      albums.take(5).forEachIndexed { i, a ->
        RankRow(i + 1, a.album.title, a.artists.joinToString { it.name }, a.album.thumbnailUrl, circular = false, active = active, big = i == 0)
      }
    }
  }
}

/**
 * Genres. Pattukal's own history carries no genre tags, so this page only exists for listeners who have connected
 * Last.fm, and it says so on the page instead of passing the tags off as in-app statistics.
 */
@Composable
internal fun RecapGenres(genres: List<String>, active: Boolean) {
  Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Label("YOUR SOUND")
    Spacer(Modifier.height(6.dp))
    Text("Genres you gravitate to", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
    Spacer(Modifier.height(24.dp))
    genres.take(6).forEachIndexed { i, genre ->
      val p = rememberReveal(active, delayMs = 120 + i * 110)
      Text(
        genre.replaceFirstChar { it.uppercase() },
        fontSize = (36 - i * 4).sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        color = if (i == 0) Color(0xFFFF7AC0) else Color.White,
        modifier = Modifier.padding(vertical = 3.dp).graphicsLayer { alpha = p; translationX = (1f - p) * 60f },
      )
    }
    Spacer(Modifier.height(22.dp))
    Text("From your Last.fm listening tags", fontSize = 12.sp, color = Soft, textAlign = TextAlign.Center)
  }
}

/** Highlights: only the facts that the history can actually back up. */
@Composable
internal fun RecapHighlights(stats: ReplayStats?, topSong: Song?, topArtist: Artist?, active: Boolean) {
  val facts = buildList<Pair<String, String>> {
    if (topSong != null && stats != null) {
      val n = stats.playCounts[topSong.id]
      if (n != null) add("MOST REPLAYED" to "${topSong.song.title} · $n plays")
    }
    if (topArtist != null) add("TOP ARTIST" to topArtist.artist.name)
    if (stats != null && stats.longestStreak > 1) add("LONGEST STREAK" to "${stats.longestStreak} days in a row")
    val day = stats?.busiestDay
    if (stats != null && day != null) add("BIGGEST DAY" to "${day.format(DateTimeFormatter.ofPattern("d MMM"))} · ${stats.busiestDayMs / 60000L} min")
  }
  Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 28.dp), verticalArrangement = Arrangement.Center) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
      Label("YOUR HIGHLIGHTS")
      Spacer(Modifier.height(6.dp))
      Text("Moments that stood out", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
    }
    Spacer(Modifier.height(18.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      facts.forEachIndexed { i, (label, value) ->
        val p = rememberReveal(active, delayMs = 120 + i * 130)
        Column(
          Modifier.fillMaxWidth().graphicsLayer { alpha = p; translationY = (1f - p) * 40f }
            .clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.1f)).padding(16.dp),
        ) {
          Text(label, color = Soft, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
          Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
      }
    }
  }
}
