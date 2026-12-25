package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.fillMaxHeight
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.playback.queues.ListQueue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.WinterVariant
import echo.music.iad1tya.ui.component.glassSurface
import echo.music.iad1tya.ui.component.rememberWinterVariant
import echo.music.iad1tya.ui.utils.resize
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

private class WTile(val id: String, val title: String, val artist: String, val thumb: String?, val meta: MediaMetadata)

/**
 * Pattukal Recap: square tiles of your top 11 songs from your real history. New listeners (little history)
 * get a recommended set instead. Tap tiles to select them, then Play / Play next / Add to queue.
 */
@Composable
private fun WrappedGridPage(navController: NavController) {
  val database = LocalDatabase.current
  val variant = rememberWinterVariant()
  val connection = LocalPlayerConnection.current
  val context = LocalContext.current
  val year = remember { LocalDate.now().year }
  val from = remember { LocalDate.of(year, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }
  val to = remember { LocalDateTime.now().plusDays(1).toInstant(ZoneOffset.UTC).toEpochMilli() }
  val history by remember { database.mostPlayedSongs(from, 11, 0, to) }.collectAsState(initial = null)
  val totalMs by remember { database.getTotalPlayTimeInRange(from, to) }.collectAsState(initial = 0L)
  val minutes = ((totalMs ?: 0L) / 60000L)
  val topArtists by remember { database.mostPlayedArtists(from, 3, 0, to) }.collectAsState(initial = emptyList())
  val drift = rememberInfiniteTransition(label = "wrapped-bg")
  val phase by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "phase")
  val isNew = history != null && history!!.size < 3

  val recs by produceState<List<WTile>>(emptyList(), isNew) {
    if (!isNew) return@produceState
    value = withContext(Dispatchers.IO) {
      YouTube.search("top trending songs $year", YouTube.SearchFilter.FILTER_SONG).getOrNull()?.items.orEmpty()
        .filterIsInstance<SongItem>().take(11)
        .map { WTile(it.id, it.title, it.artists.joinToString { a -> a.name }, it.thumbnail, it.toMediaMetadata()) }
    }
  }
  val tiles: List<WTile> = if (isNew) recs else history.orEmpty().map { WTile(it.id, it.song.title, it.artists.joinToString { a -> a.name }, it.song.thumbnailUrl, it.toMediaMetadata()) }
  val selected = remember { mutableStateListOf<String>() }
  val chosen = tiles.filter { it.id in selected }

  Box(Modifier.fillMaxSize().background(Brush.verticalGradient(variant.sky))) {
    Canvas(Modifier.fillMaxSize()) {
      val cols = variant.bands
      for (i in 0 until 3) {
        val c = cols[i % cols.size]
        val cx = size.width * (0.2f + 0.3f * i + 0.15f * (if (i % 2 == 0) phase else 1f - phase))
        val cy = size.height * (0.15f + 0.28f * i + 0.08f * phase)
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.32f), Color.Transparent), Offset(cx, cy), size.width * 0.7f), size.width * 0.7f, Offset(cx, cy))
      }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 64.dp, bottom = 120.dp)) {
      Text(if (isNew) "WELCOME TO PATTUKAL" else "PATTUKAL RECAP $year", fontSize = 12.sp, letterSpacing = 3.sp, color = variant.bands[0], fontWeight = FontWeight.Bold)
      Text(
        if (isNew) "Songs to start your story" else if (minutes <= 0L) "Your year in music" else "$minutes minutes",
        fontSize = 38.sp, fontWeight = FontWeight.Black, color = Color.White, lineHeight = 42.sp, modifier = Modifier.padding(top = 6.dp),
      )
      Text(
        if (isNew) "You are new here, so these are picks for you. Listen a little and your own Recap will fill in."
        else "of music this year · your top ${tiles.size} songs",
        fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
      )
      if (!isNew && tiles.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          WStat("TOP ARTIST", topArtists.firstOrNull()?.artist?.name ?: "-", Modifier.weight(1.4f))
          WStat("HOURS", "${minutes / 60}", Modifier.weight(0.8f))
          WStat("#1 SONG", tiles.first().title, Modifier.weight(1.4f))
        }
      }
      if (tiles.isEmpty()) {
        Text(if (history == null || isNew) "Loading…" else "Nothing yet", color = Color.White.copy(alpha = 0.7f))
      }
      val rows = tiles.chunked(3)
      rows.forEachIndexed { r, row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          row.forEachIndexed { c, t ->
            val rank = r * 3 + c + 1
            val on = t.id in selected
            val enter = remember { Animatable(0f) }
            LaunchedEffect(t.id) { kotlinx.coroutines.delay((rank * 70).toLong()); enter.animateTo(1f, tween(450)) }
            Box(
              Modifier.weight(1f).aspectRatio(1f).alpha(enter.value).scale(0.85f + 0.15f * enter.value).clip(RoundedCornerShape(18.dp))
                .border(if (on) 3.dp else 1.dp, if (on) variant.bands[0] else Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                .clickable { if (on) selected.remove(t.id) else selected.add(t.id) },
            ) {
              AsyncImage(model = t.thumb?.resize(400, 400), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
              Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (on) 0.75f else 0.7f)), startY = 120f)))
              Text("$rank", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
              if (on) Text("✓", fontSize = 18.sp, fontWeight = FontWeight.Black, color = variant.bands[0], modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
              Column(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                Text(t.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(t.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
          repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
    IconButton(onClick = { navController.navigateUp() }, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 8.dp, start = 4.dp)) {
      Icon(painterResource(R.drawable.arrow_back), contentDescription = null, tint = Color.White)
    }
    Row(
      Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).fillMaxWidth()
        .glassSurface(RoundedCornerShape(26.dp), Color(0xFF0B1E3D)).padding(10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
      val all = tiles.isNotEmpty()
      val targets = if (chosen.isNotEmpty()) chosen else tiles
      Text(if (chosen.isEmpty()) "Select songs" else "${chosen.size} selected", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 8.dp).clickable { if (all) { if (chosen.size == tiles.size) selected.clear() else { selected.clear(); selected.addAll(tiles.map { it.id }) } } })
      WBtn("Play", true) {
        if (targets.isNotEmpty()) connection?.playQueue(ListQueue(title = "Recap", items = targets.map { it.meta.toMediaItem() }))
      }
      WBtn("Next", false) {
        if (targets.isNotEmpty()) { connection?.playNext(targets.map { it.meta.toMediaItem() }); Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show() }
      }
      WBtn("+Queue", false) {
        if (targets.isNotEmpty()) { connection?.addToQueue(targets.map { it.meta.toMediaItem() }); Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show() }
      }
    }
  }
}

@Composable
private fun WStat(label: String, value: String, modifier: Modifier) {
  Column(modifier.glassSurface(RoundedCornerShape(16.dp), Color.White).padding(horizontal = 12.dp, vertical = 10.dp)) {
    Text(label, color = Color.White.copy(alpha = 0.55f), fontSize = 9.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
    Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
private fun WBtn(label: String, primary: Boolean, onClick: () -> Unit) {
  Text(
    label, fontSize = 13.sp, fontWeight = FontWeight.Bold,
    color = if (primary) Color(0xFF0B1E3D) else Color.White,
    modifier = Modifier.clip(CircleShape).background(if (primary) Color.White else Color.White.copy(alpha = 0.16f)).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 9.dp),
  )
}


private val WrapPalettes = listOf(
  listOf(Color(0xFF12033A), Color(0xFF7B1FA2), Color(0xFFFF4FA3)),
  listOf(Color(0xFF021B3A), Color(0xFF0B5FA5), Color(0xFF22D3EE)),
  listOf(Color(0xFF2A0A1A), Color(0xFFB4235A), Color(0xFFFF9A3C)),
  listOf(Color(0xFF05060F), Color(0xFF1B1464), Color(0xFF8B5CF6)),
)

/**
 * Pattukal Recap as a cinematic story: swipe through your year (minutes counting up, your #1 song on a spinning
 * record, your top artist) and finish on the interactive top-11 grid where you can select songs and play them.
 */
private const val RECAP_SLIDE_MS = 6500

/**
 * Pattukal Recap, a story in the style of BitChord's Replay: full-screen cards with segmented progress, tap the right
 * side for next and the left for back, hold to pause. Built from your real listening history. The last card is the
 * interactive top-11 grid where songs can be selected and played.
 */
@Composable
fun RecapScreen(navController: NavController) {
  val database = LocalDatabase.current
  val year = remember { LocalDate.now().year }
  val from = remember { LocalDate.of(year, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }
  val to = remember { LocalDateTime.now().plusDays(1).toInstant(ZoneOffset.UTC).toEpochMilli() }
  val songs by remember { database.mostPlayedSongs(from, 11, 0, to) }.collectAsState(initial = null)
  val artists by remember { database.mostPlayedArtists(from, 5, 0, to) }.collectAsState(initial = emptyList())
  val totalMs by remember { database.getTotalPlayTimeInRange(from, to) }.collectAsState(initial = 0L)
  val minutes = ((totalMs ?: 0L) / 60000L)
  val replayStats by rememberReplayStats(from, to)
  val albums by remember { database.mostPlayedAlbums(from, 5, 0, to) }.collectAsState(initial = emptyList())
  val artistCount by remember { database.getUniqueArtistCountInRange(from, to) }.collectAsState(initial = 0)
  val albumCount by remember { database.getUniqueAlbumCountInRange(from, to) }.collectAsState(initial = 0)
  val (accountName, _) = rememberPreference(AccountNameKey, "")
  // Genres exist only when Last.fm is connected (Pattukal's own history carries no genre tags).
  val genres by produceState(emptyList<String>()) {
    value = withContext(Dispatchers.IO) {
      runCatching {
        val json = database.tasteProfileDao.get()?.topGenresJson.orEmpty()
        if (json.isBlank()) emptyList() else kotlinx.serialization.json.Json.decodeFromString<List<String>>(json)
      }.getOrDefault(emptyList()).filter { it.isNotBlank() }.take(6)
    }
  }
  // Artist faces: artists stored from song metadata often have no picture yet. Fetch their page and save it.
  LaunchedEffect(artists) {
    artists.map { it.artist }
      .filter { !it.isLocal && (it.thumbnailUrl == null || java.time.Duration.between(it.lastUpdateTime, LocalDateTime.now()) > java.time.Duration.ofDays(10)) }
      .forEach { a ->
        withContext(Dispatchers.IO) {
          YouTube.artist(a.id).onSuccess { page -> database.query { update(a, page) } }
        }
      }
  }
  val hasHistory = (songs?.size ?: 0) >= 3
  // The story is built from what the history can back up: a page without data behind it is left out.
  val pages: List<String> = if (!hasHistory) listOf("welcome", "grid") else buildList {
    add("opener"); add("minutes"); add("plays"); add("topSong"); add("artists"); add("songs")
    if (albums.isNotEmpty()) add("albums")
    if (genres.isNotEmpty()) add("genres")
    add("clock"); add("months"); add("highlights")
    if (recapPersonality(replayStats) != null) add("personality")
    add("card"); add("summary"); add("finale"); add("grid")
  }
  val pageCount = pages.size
  val shareContext = LocalContext.current
  val shareScope = rememberCoroutineScope()
  val personality = recapPersonality(replayStats)
  val doShare: () -> Unit = {
    val list = songs.orEmpty()
    shareScope.launch {
      runCatching {
        RecapShare.share(
          context = shareContext,
          year = year,
          minutes = minutes,
          daysElapsed = LocalDate.now().dayOfYear,
          songs = list.map { it.song.title to it.artists.joinToString { a -> a.name } },
          artists = artists.mapNotNull { it.artist.name },
          artworkUrl = list.firstOrNull()?.song?.thumbnailUrl,
        )
      }.onFailure { Toast.makeText(shareContext, "Couldn't create the card", Toast.LENGTH_SHORT).show() }
    }
  }
  val playerConn = LocalPlayerConnection.current
  var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
  var paused by remember { androidx.compose.runtime.mutableStateOf(false) }
  val progress = remember { Animatable(0f) }
  val lastPage = pageCount - 1
  LaunchedEffect(page, paused, pageCount) {
    if (page > lastPage) { page = lastPage; return@LaunchedEffect }
    if (page == lastPage) { progress.snapTo(1f); return@LaunchedEffect }
    if (!paused) {
      if (progress.value >= 1f) progress.snapTo(0f)
      progress.animateTo(1f, tween(((1f - progress.value) * RECAP_SLIDE_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
      page = (page + 1).coerceAtMost(lastPage)
      progress.snapTo(0f)
    }
  }
  fun go(to: Int) {
    val t = to.coerceIn(0, lastPage)
    if (t != page) { page = t }
  }

  val target = WrapPalettes[page % WrapPalettes.size]
  val c0 by animateColorAsState(target[0], tween(700), label = "c0")
  val c1 by animateColorAsState(target[1], tween(700), label = "c1")
  val c2 by animateColorAsState(target[2], tween(700), label = "c2")
  val drift = rememberInfiniteTransition(label = "recap-drift")
  val ph by drift.animateFloat(0f, 6.2831f, infiniteRepeatable(tween(20000, easing = LinearEasing)), label = "ph")

  Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c0, c1, c0)))) {
    Canvas(Modifier.fillMaxSize()) {
      for (i in 0 until 4) {
        val cx = size.width * (0.5f + 0.45f * sin(ph + i * 1.7f))
        val cy = size.height * (0.5f + 0.4f * cos(ph * 0.8f + i * 2.1f))
        drawCircle(Brush.radialGradient(listOf(c2.copy(alpha = 0.35f), Color.Transparent), Offset(cx, cy), size.width * 0.55f), size.width * 0.55f, Offset(cx, cy))
      }
    }
    val storyGestures =
      if (page == lastPage) Modifier
      else Modifier.pointerInput(page, lastPage) {
        detectTapGestures(
          onPress = { paused = true; tryAwaitRelease(); paused = false },
          onTap = { o -> if (o.x < size.width * 0.3f) go(page - 1) else go(page + 1) },
        )
      }
    androidx.compose.animation.AnimatedContent(
      targetState = page,
      transitionSpec = { androidx.compose.animation.fadeIn(tween(350)) togetherWith androidx.compose.animation.fadeOut(tween(250)) },
      modifier = Modifier.fillMaxSize().then(storyGestures),
      label = "recap-page",
    ) { p ->
      Box(Modifier.fillMaxSize()) {
        when (pages.getOrElse(p) { "grid" }) {
          "welcome" -> WrapWelcome()
          "opener" -> ReplayOpener(year, songs.orEmpty(), active = true)
          "minutes" -> WrapIntro(minutes, year, active = true)
          "plays" -> RecapPlays(replayStats, artistCount, albumCount, active = true)
          "topSong" -> WrapTopSong(songs?.firstOrNull(), active = true)
          "artists" -> ReplayArtists(artists, active = true)
          "songs" -> ReplaySongs(songs.orEmpty(), active = true)
          "albums" -> RecapAlbums(albums, active = true)
          "genres" -> RecapGenres(genres, active = true)
          "clock" -> ReplayClock(replayStats, active = true)
          "months" -> ReplayMonths(replayStats, active = true)
          "highlights" -> RecapHighlights(replayStats, songs?.firstOrNull(), artists.firstOrNull(), active = true)
          "personality" -> personality?.let { RecapPersonalityPage(it, year) }
          "card" -> RecapCollectiblePage(year, minutes, replayStats, songs?.firstOrNull(), artists.firstOrNull()?.artist, personality)
          "finale" -> RecapFinalePage(
            year = year, minutes = minutes, topSong = songs?.firstOrNull(), topArtist = artists.firstOrNull()?.artist, personality = personality,
            onReplay = { page = 0 },
            onPlayTopSongs = {
              val items = songs.orEmpty().map { it.toMediaMetadata().toMediaItem() }
              if (items.isNotEmpty()) playerConn?.playQueue(ListQueue(title = "Pattukal Recap $year", items = items))
            },
            onShare = doShare,
            onHome = { navController.navigate(Screens.Home.route) { popUpTo(Screens.Home.route) } },
          )
          "summary" -> ReplaySummary(year, minutes, songs.orEmpty(), artists, replayStats, accountName, active = true)
          else -> WrappedGridPage(navController)
        }
      }
    }
    // Share: a card drawn from the same real statistics, only when there is history to share
    if (hasHistory) {
      val context = LocalContext.current
      val scope = rememberCoroutineScope()
      Box(
        Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 22.dp, end = 14.dp)
          .size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
          .clickable(onClickLabel = "Share your Recap") {
            val list = songs.orEmpty()
            scope.launch {
              runCatching {
                RecapShare.share(
                  context = context,
                  year = year,
                  minutes = minutes,
                  daysElapsed = LocalDate.now().dayOfYear,
                  songs = list.map { it.song.title to it.artists.joinToString { a -> a.name } },
                  artists = artists.mapNotNull { it.artist.name },
                  artworkUrl = list.firstOrNull()?.song?.thumbnailUrl,
                )
              }.onFailure { Toast.makeText(context, "Couldn't create the card", Toast.LENGTH_SHORT).show() }
            }
          },
        contentAlignment = Alignment.Center,
      ) {
        Icon(painterResource(R.drawable.share), contentDescription = "Share your Recap", tint = Color.White, modifier = Modifier.size(20.dp))
      }
    }
    // Back button
    IconButton(onClick = { navController.navigateUp() }, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 18.dp, start = 4.dp)) {
      Icon(painterResource(R.drawable.arrow_back), contentDescription = null, tint = Color.White)
    }
    // story progress segments
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      repeat(pageCount) { i ->
        val fill = when { i < page -> 1f; i == page -> progress.value; else -> 0f }
        Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
          Box(Modifier.fillMaxHeight().fillMaxWidth(fill.coerceIn(0f, 1f)).background(Color.White.copy(alpha = 0.95f)))
        }
      }
    }
  }
}

@Composable
private fun WrapIntro(minutes: Long, year: Int, active: Boolean) {
  val count = remember { Animatable(0f) }
  LaunchedEffect(active, minutes) { if (active) { count.snapTo(0f); count.animateTo(minutes.toFloat(), tween(2200)) } }
  Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Text("PATTUKAL RECAP $year", fontSize = 12.sp, letterSpacing = 4.sp, color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(24.dp))
    Text("%,d".format(count.value.toLong()), fontSize = 88.sp, fontWeight = FontWeight.Black, color = Color.White, lineHeight = 90.sp)
    Text("minutes of music", fontSize = 22.sp, color = Color.White.copy(alpha = 0.9f), fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(18.dp))
    val hours = minutes / 60
    val label = when {
      hours >= 200 -> "Legend. The music never stops."
      hours >= 80 -> "A true music devotee."
      hours >= 20 -> "You really know your sound."
      else -> "A great start to your story."
    }
    Text("That is about $hours hours. $label", fontSize = 15.sp, color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center)
    Spacer(Modifier.height(40.dp))
    Text("Tap  →", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
  }
}

@Composable
private fun WrapTopSong(song: echo.music.iad1tya.db.entities.Song?, active: Boolean) {
  val connection = LocalPlayerConnection.current
  val spin = rememberInfiniteTransition(label = "vinyl")
  val rot by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "rot")
  Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Text("YOUR #1 SONG", fontSize = 12.sp, letterSpacing = 4.sp, color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(28.dp))
    Box(Modifier.size(280.dp).graphicsLayer { rotationZ = if (active) rot else 0f }, contentAlignment = Alignment.Center) {
      Canvas(Modifier.fillMaxSize()) {
        drawCircle(Color(0xFF0B0B0F))
        for (r in 1..9) drawCircle(Color.White.copy(alpha = 0.06f), size.minDimension / 2f * (0.42f + r * 0.058f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
        drawArc(Color.White.copy(alpha = 0.12f), 200f, 40f, false, Offset(size.width * 0.06f, size.height * 0.06f), Size(size.width * 0.88f, size.height * 0.88f), style = androidx.compose.ui.graphics.drawscope.Stroke(14f))
      }
      AsyncImage(model = song?.song?.thumbnailUrl?.resize(500, 500), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(150.dp).clip(CircleShape))
      Box(Modifier.size(14.dp).clip(CircleShape).background(Color(0xFF0B0B0F)))
    }
    Spacer(Modifier.height(28.dp))
    Text(song?.song?.title ?: "", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(song?.artists?.joinToString { it.name } ?: "", fontSize = 15.sp, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
    Spacer(Modifier.height(22.dp))
    WBtn("▶  Play it again", true) { song?.let { connection?.playQueue(ListQueue(title = "Recap", items = listOf(it.toMediaMetadata().toMediaItem()))) } }
  }
}

@Composable
private fun WrapTopArtist(name: String?, image: String?, others: List<String>) {
  Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Text("YOUR TOP ARTIST", fontSize = 12.sp, letterSpacing = 4.sp, color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(26.dp))
    Box(contentAlignment = Alignment.Center) {
      Box(Modifier.size(260.dp).clip(CircleShape).background(Brush.sweepGradient(listOf(Color(0xFFFF4FA3), Color(0xFFFF9A3C), Color(0xFF22D3EE), Color(0xFFFF4FA3)))))
      AsyncImage(model = image?.resize(500, 500), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(244.dp).clip(CircleShape).background(Color.Black))
    }
    Spacer(Modifier.height(26.dp))
    Text(name ?: "", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center, maxLines = 2)
    if (others.isNotEmpty()) Text("Also on repeat: " + others.joinToString(" · "), fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
  }
}

@Composable
private fun WrapWelcome() {
  Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Text("WELCOME TO PATTUKAL", fontSize = 12.sp, letterSpacing = 4.sp, color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(20.dp))
    Text("Your story\nstarts here", fontSize = 52.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center, lineHeight = 56.sp)
    Spacer(Modifier.height(16.dp))
    Text("Listen for a while and your Recap fills with your minutes, songs and artists. Tap for picks to begin.", fontSize = 15.sp, color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center)
    Spacer(Modifier.height(36.dp))
    Text("Tap  →", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
  }
}
