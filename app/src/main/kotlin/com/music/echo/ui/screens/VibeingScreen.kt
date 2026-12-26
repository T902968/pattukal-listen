package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.playback.vibeing.Ear
import echo.music.iad1tya.playback.vibeing.EarState
import echo.music.iad1tya.playback.vibeing.HeadsetState
import echo.music.iad1tya.playback.vibeing.VibeingEngine
import echo.music.iad1tya.playback.vibeing.VibeingRecommender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val LeftAccent = Color(0xFF40C4FF)
private val RightAccent = Color(0xFFFF4081)

private class VibeBackground(val name: String, val brush: Brush?, val albumArt: Boolean = false)

private val VibeBackgrounds =
  listOf(
    VibeBackground("AMOLED black", Brush.verticalGradient(listOf(Color.Black, Color.Black))),
    VibeBackground("Midnight violet", Brush.verticalGradient(listOf(Color(0xFF1A0B3B), Color(0xFF000000)))),
    VibeBackground("Sunset", Brush.verticalGradient(listOf(Color(0xFF4A1530), Color(0xFF1B0B12), Color.Black))),
    VibeBackground("Ocean", Brush.verticalGradient(listOf(Color(0xFF053B4A), Color(0xFF02131A), Color.Black))),
    VibeBackground("Neon stage", Brush.linearGradient(listOf(Color(0xFF2B0A4D), Color(0xFF00232E), Color(0xFF3A0B26)))),
    VibeBackground("Vinyl", Brush.radialGradient(listOf(Color(0xFF2A2A2A), Color(0xFF0B0B0B), Color.Black))),
    VibeBackground("Album art", null, albumArt = true),
  )

/**
 * Vibeing Together: two people, one stereo headset. The top half plays into the LEFT ear only and the bottom half into
 * the RIGHT ear only, each with its own search, queue, volume, recommendations and background. Normal playback is paused
 * on entry and both ears are released when this screen closes.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VibeingScreen(navController: NavController) {
  val playerConnection = LocalPlayerConnection.current
  val service = playerConnection?.service
  if (service == null) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
      Text("Player is not ready yet. Go back and try again.", color = Color.White)
    }
    return
  }
  val engine = remember { service.openVibeing() }
  DisposableEffect(Unit) { onDispose { service.closeVibeing() } }
  val headset by engine.headset.state.collectAsState()
  LaunchedEffect(headset) { if (headset is HeadsetState.Blocked) engine.pauseAll() }

  Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = { navController.navigateUp() }) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Back", tint = Color.White)
      }
      Column(Modifier.weight(1f)) {
        Text("VIBEING TOGETHER", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, letterSpacing = 2.sp)
        val h = headset
        Text(
          if (h is HeadsetState.Ready) "${h.name} · left and right ready" else "Headset needed",
          color = if (h is HeadsetState.Ready) Color(0xFF69F0AE) else Color(0xFFFFAB40),
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    val h = headset
    if (h is HeadsetState.Blocked) {
      Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(painterResource(R.drawable.music_note), contentDescription = null, tint = Color(0xFFFFAB40), modifier = Modifier.size(48.dp))
          Spacer(Modifier.height(12.dp))
          Text("Vibeing Together cannot start", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
          Spacer(Modifier.height(8.dp))
          Text(h.reason, color = Color(0xFFBDBDBD), fontSize = 14.sp)
          Spacer(Modifier.height(16.dp))
          Text(
            "Check again",
            color = Color.Black,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).clickable { engine.headset.refresh() }.padding(horizontal = 20.dp, vertical = 10.dp),
          )
        }
      }
    } else {
      EarPanel(engine, Ear.LEFT, LeftAccent, Modifier.weight(1f).fillMaxWidth())
      Box(Modifier.fillMaxWidth().height(2.dp).background(Brush.horizontalGradient(listOf(LeftAccent, RightAccent))))
      EarPanel(engine, Ear.RIGHT, RightAccent, Modifier.weight(1f).fillMaxWidth())
    }
  }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EarPanel(engine: VibeingEngine, ear: Ear, accent: Color, modifier: Modifier) {
  val state = if (ear == Ear.LEFT) engine.left else engine.right
  var bg by rememberSaveable(ear.name) { mutableIntStateOf(0) }
  var menuOpen by remember { mutableStateOf(false) }
  var query by rememberSaveable("q" + ear.name) { mutableStateOf("") }
  var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
  var searching by remember { mutableStateOf(false) }
  val current = state.current
  val background = VibeBackgrounds[bg]

  LaunchedEffect(query) {
    if (query.isBlank()) {
      results = emptyList()
      searching = false
      return@LaunchedEffect
    }
    delay(450)
    searching = true
    results =
      withContext(Dispatchers.IO) {
        runCatching { YouTube.search(query.trim(), YouTube.SearchFilter.FILTER_SONG).getOrNull()?.items.orEmpty() }
          .getOrDefault(emptyList())
          .filterIsInstance<SongItem>()
      }
    searching = false
  }

  Box(modifier) {
    if (background.albumArt && current != null) {
      AsyncImage(
        model = current.thumbnail,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().blur(40.dp).alpha(0.45f),
      )
      Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
    } else {
      Box(Modifier.fillMaxSize().background(background.brush ?: Brush.verticalGradient(listOf(Color.Black, Color.Black))))
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          if (ear == Ear.LEFT) "LEFT" else "RIGHT",
          color = Color.Black,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 11.sp,
          modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(accent).padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Spacer(Modifier.width(8.dp))
        TextField(
          value = query,
          onValueChange = { query = it },
          singleLine = true,
          placeholder = { Text("Search ${if (ear == Ear.LEFT) "left" else "right"} song", fontSize = 13.sp) },
          leadingIcon = { Icon(painterResource(R.drawable.search), contentDescription = null, modifier = Modifier.size(18.dp)) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = { query = "" }) { Icon(painterResource(R.drawable.close), contentDescription = "Clear", modifier = Modifier.size(18.dp)) }
            }
          },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = {}),
          shape = RoundedCornerShape(24.dp),
          colors =
            TextFieldDefaults.colors(
              focusedContainerColor = Color.White.copy(alpha = 0.10f),
              unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
              focusedIndicatorColor = Color.Transparent,
              unfocusedIndicatorColor = Color.Transparent,
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedPlaceholderColor = Color(0xFF9E9E9E),
              unfocusedPlaceholderColor = Color(0xFF9E9E9E),
              focusedLeadingIconColor = accent,
              unfocusedLeadingIconColor = Color(0xFF9E9E9E),
              focusedTrailingIconColor = Color.White,
              unfocusedTrailingIconColor = Color.White,
              cursorColor = accent,
            ),
          modifier = Modifier.weight(1f).height(48.dp),
        )
        Box {
          IconButton(onClick = { menuOpen = true }) {
            Icon(painterResource(R.drawable.more_vert), contentDescription = "Menu", tint = Color.White)
          }
          DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            Text("Background", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            VibeBackgrounds.forEachIndexed { i, b ->
              DropdownMenuItem(
                text = { Text(b.name + if (i == bg) "  ✓" else "") },
                onClick = {
                  bg = i
                  menuOpen = false
                },
              )
            }
          }
        }
      }

      if (query.isNotBlank()) {
        SearchResults(results, searching, accent, onPlay = { song ->
          engine.playNow(ear, song)
          query = ""
        }, onAdd = { engine.enqueue(ear, it) })
      } else {
        NowPlaying(engine, ear, state, accent)
      }
    }
  }
}

@Composable
private fun SearchResults(results: List<SongItem>, searching: Boolean, accent: Color, onPlay: (SongItem) -> Unit, onAdd: (SongItem) -> Unit) {
  if (searching && results.isEmpty()) {
    Text("Searching…", color = Color(0xFF9E9E9E), modifier = Modifier.padding(12.dp))
    return
  }
  LazyColumn(Modifier.fillMaxSize()) {
    items(results, key = { it.id }) { song ->
      Row(
        Modifier.fillMaxWidth().clickable { onPlay(song) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AsyncImage(song.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
          Text(song.title, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(song.artists.joinToString { it.name }, color = Color(0xFF9E9E9E), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { onAdd(song) }) { Icon(painterResource(R.drawable.add), contentDescription = "Add to queue", tint = accent) }
      }
    }
  }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun NowPlaying(engine: VibeingEngine, ear: Ear, state: EarState, accent: Color) {
  val current = state.current
  var position by remember { mutableStateOf(0L) }
  var duration by remember { mutableStateOf(0L) }
  var dragging by remember { mutableStateOf(false) }
  var dragValue by remember { mutableStateOf(0f) }
  var recs by remember { mutableStateOf<List<SongItem>>(emptyList()) }

  LaunchedEffect(Unit) {
    while (true) {
      if (!dragging) {
        position = engine.positionMs(ear)
        duration = engine.durationMs(ear)
      }
      delay(250)
    }
  }
  LaunchedEffect(current?.id) {
    recs = emptyList()
    val seed = current ?: return@LaunchedEffect
    recs = VibeingRecommender.suggest(seed, state.queue.map { it.id }.toSet())
  }

  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    if (current == null) {
      Text(
        "Search a song for the ${if (ear == Ear.LEFT) "left" else "right"} ear",
        color = Color(0xFF9E9E9E),
        modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(),
      )
      return@Column
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
      AsyncImage(current.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.size(76.dp).clip(RoundedCornerShape(14.dp)))
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Text(current.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(current.artists.joinToString { it.name }, color = Color(0xFFBDBDBD), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        state.error?.let { Text(it, color = Color(0xFFFFAB40), fontSize = 11.sp) }
      }
    }
    Slider(
      value = if (dragging) dragValue else if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
      onValueChange = {
        dragging = true
        dragValue = it
      },
      onValueChangeFinished = {
        engine.seekTo(ear, (dragValue * duration).toLong())
        dragging = false
      },
      colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
      modifier = Modifier.height(28.dp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(fmt(if (dragging) (dragValue * duration).toLong() else position), color = Color(0xFF9E9E9E), fontSize = 11.sp)
      Text(fmt(duration), color = Color(0xFF9E9E9E), fontSize = 11.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = { engine.previous(ear) }) { Icon(painterResource(R.drawable.skip_previous), "Previous", tint = Color.White) }
      Box(
        Modifier.size(52.dp).clip(CircleShape).background(accent).clickable { engine.togglePlay(ear) },
        contentAlignment = Alignment.Center,
      ) {
        Icon(painterResource(if (state.isPlaying) R.drawable.pause else R.drawable.play), if (state.isPlaying) "Pause" else "Play", tint = Color.Black, modifier = Modifier.size(28.dp))
      }
      IconButton(onClick = { engine.next(ear) }) { Icon(painterResource(R.drawable.skip_next), "Next", tint = Color.White) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(painterResource(R.drawable.volume_up), null, tint = Color(0xFF9E9E9E), modifier = Modifier.size(18.dp))
      Slider(
        value = state.volume,
        onValueChange = { engine.setVolume(ear, it) },
        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White.copy(alpha = 0.7f), inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
        modifier = Modifier.height(28.dp).weight(1f).padding(start = 8.dp),
      )
    }

    if (state.queue.size > 1) {
      Text("UP NEXT · ${state.queue.size - state.index - 1}", color = accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.padding(top = 6.dp))
      state.queue.forEachIndexed { i, s ->
        if (i > state.index) {
          Text(
            s.title,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clickable { engine.playQueueIndex(ear, i) }.padding(vertical = 5.dp),
          )
        }
      }
    }

    if (recs.isNotEmpty()) {
      Text("PLAY NEXT", color = accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(recs, key = { it.id }) { song ->
          Column(Modifier.width(92.dp).clickable { engine.enqueue(ear, song) }) {
            Box {
              AsyncImage(song.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.size(92.dp).clip(RoundedCornerShape(10.dp)))
              Icon(
                painterResource(R.drawable.add),
                "Add to queue",
                tint = Color.Black,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(accent).padding(2.dp),
              )
            }
            Text(song.title, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
      Spacer(Modifier.height(8.dp))
    }
  }
}

private fun fmt(ms: Long): String {
  val total = (ms / 1000).coerceAtLeast(0)
  return "%d:%02d".format(total / 60, total % 60)
}
