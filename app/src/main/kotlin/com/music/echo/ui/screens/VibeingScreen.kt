package echo.music.iad1tya.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.intPreferencesKey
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
import echo.music.iad1tya.playback.vibeing.VibeingSession
import com.music.innertube.models.Artist
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import echo.music.iad1tya.ui.buddy.buddyGlass
import echo.music.iad1tya.ui.immersive.rememberAlbumPalette
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// LEFT = blue/cyan, RIGHT = pink/magenta. Kept soft; the glow comes from artwork colours, not neon.
private val LeftAccent = Color(0xFF4FC3F7)
private val RightAccent = Color(0xFFFF6FB5)
private val TextMuted = Color(0xFFB0B6C0)

private enum class VibeBg(val label: String) {
  LiquidGlass("Liquid Glass"),
  DynamicArtwork("Dynamic Artwork"),
  Amoled("AMOLED Black"),
  Aurora("Aurora"),
  Minimal("Minimal"),
  CinematicBlur("Cinematic Blur"),
}

/**
 * Vibeing Together: two people, one stereo headset. The top half plays into the LEFT ear only and the bottom half into
 * the RIGHT ear only, each with its own search, queue, volume, recommendations and background. Normal playback is paused
 * on entry and both ears are released when this screen closes. This file is presentation only: every playback action goes
 * through [VibeingEngine], which owns the left/right routing.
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
  // The session lives in the service, so leaving this screen (Back) keeps both ears playing. Only Exit ends it.
  val engine = remember { service.openVibeing() }
  val headset by engine.headset.state.collectAsState()
  LaunchedEffect(headset) { if (headset is HeadsetState.Blocked) engine.pauseAll() }
  // If the session is ended elsewhere (notification Exit), leave the screen.
  val activeEngine by VibeingSession.engine.collectAsState()
  LaunchedEffect(activeEngine) { if (activeEngine == null) navController.navigateUp() }

  // Opened from a playing song: that song goes to the left ear, from where it was.
  val startMeta = remember { playerConnection?.mediaMetadata?.value }
  val startPosition = remember { playerConnection?.player?.currentPosition ?: 0L }
  LaunchedEffect(headset is HeadsetState.Ready) {
    if (headset is HeadsetState.Ready && engine.left.queue.isEmpty() && engine.right.queue.isEmpty()) {
      val meta = startMeta ?: return@LaunchedEffect
      engine.playNow(
        Ear.LEFT,
        SongItem(
          id = meta.id,
          title = meta.title,
          artists = meta.artists.map { Artist(name = it.name, id = it.id) },
          thumbnail = meta.thumbnailUrl.orEmpty(),
        ),
      )
      if (startPosition > 1500) engine.seekTo(Ear.LEFT, startPosition)
    }
  }

  var shown by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { shown = true }

  val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
    VibeHeader(
      headset,
      onBack = { navController.navigateUp() },
      onExit = {
        navController.navigateUp()
        VibeingSession.exit()
      },
    )

    val h = headset
    if (h is HeadsetState.Blocked) {
      BlockedCard(h.reason, onRetry = { engine.headset.refresh() }, modifier = Modifier.weight(1f).fillMaxWidth())
    } else {
      AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 24 },
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) {
        if (landscape) {
          Row(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EarPanel(engine, Ear.LEFT, LeftAccent, Modifier.weight(1f).fillMaxHeight())
            EarPanel(engine, Ear.RIGHT, RightAccent, Modifier.weight(1f).fillMaxHeight())
          }
        } else {
          Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EarPanel(engine, Ear.LEFT, LeftAccent, Modifier.weight(1f).fillMaxWidth())
            EarPanel(engine, Ear.RIGHT, RightAccent, Modifier.weight(1f).fillMaxWidth())
          }
        }
      }
    }
  }
}

@Composable
private fun VibeHeader(headset: HeadsetState, onBack: () -> Unit, onExit: () -> Unit) {
  Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(
      Modifier.size(38.dp).buddyGlass(CircleShape, Color.White, strength = 0.6f).clickable(onClick = onBack),
      contentAlignment = Alignment.Center,
    ) {
      Icon(painterResource(R.drawable.arrow_back), contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
    }
    Spacer(Modifier.width(12.dp))
    val ready = headset as? HeadsetState.Ready
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
      ConnectionDot(ready != null)
      Spacer(Modifier.width(7.dp))
      Text(
        if (ready != null) ready.name else "Headset needed",
        color = if (ready != null) TextMuted else Color(0xFFFFAB40),
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Text(
      "Exit",
      color = Color.White,
      fontWeight = FontWeight.SemiBold,
      fontSize = 13.sp,
      modifier = Modifier.buddyGlass(RoundedCornerShape(18.dp), Color(0xFFFF5252), strength = 0.6f).clickable(onClick = onExit).padding(horizontal = 16.dp, vertical = 8.dp),
    )
  }
}

/** Small status dot; only pulses while a headset is connected, so it costs nothing otherwise. */
@Composable
private fun ConnectionDot(connected: Boolean) {
  val color = if (connected) Color(0xFF69F0AE) else Color(0xFFFFAB40)
  val a =
    if (connected) {
      val t = rememberInfiniteTransition(label = "dot")
      t.animateFloat(0.45f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "dotA").value
    } else 1f
  Box(Modifier.size(7.dp).alpha(a).clip(CircleShape).background(color))
}

@Composable
private fun BlockedCard(reason: String, onRetry: () -> Unit, modifier: Modifier) {
  Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
    Column(
      Modifier.buddyGlass(RoundedCornerShape(28.dp), Color(0xFFFFAB40), strength = 0.8f).padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(painterResource(R.drawable.music_note), contentDescription = null, tint = Color(0xFFFFAB40), modifier = Modifier.size(40.dp))
      Spacer(Modifier.height(12.dp))
      Text("Vibeing Together cannot start", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
      Spacer(Modifier.height(8.dp))
      Text(reason, color = TextMuted, fontSize = 14.sp)
      Spacer(Modifier.height(16.dp))
      Text(
        "Check again",
        color = Color.Black,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).clickable(onClick = onRetry).padding(horizontal = 20.dp, vertical = 10.dp),
      )
    }
  }
}

/** Each panel paints its own background from its own song; nothing here reads the other ear. */
@Composable
private fun PanelBackground(preset: VibeBg, artworkUrl: String?, accent: Color, ear: Ear) {
  val palette = rememberAlbumPalette(artworkUrl)
  val aurora = if (ear == Ear.LEFT) listOf(Color(0xFF1E88E5), Color(0xFF00BCD4), Color(0xFF5E35B1)) else listOf(Color(0xFFEC407A), Color(0xFF8E24AA), Color(0xFFFF7043))
  Box(Modifier.fillMaxSize().background(Color.Black)) {
    when (preset) {
      VibeBg.Amoled -> Unit
      VibeBg.Minimal -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF16181D), Color(0xFF08090B)))))
      VibeBg.LiquidGlass ->
        Box(
          Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), center = Offset(120f, 60f), radius = 900f)
          )
        )
      VibeBg.Aurora ->
        Box(
          Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(aurora[0].copy(alpha = 0.32f), Color.Transparent), center = Offset(100f, 80f), radius = 800f))
            .background(Brush.radialGradient(listOf(aurora[1].copy(alpha = 0.22f), Color.Transparent), center = Offset(900f, 300f), radius = 700f))
            .background(Brush.radialGradient(listOf(aurora[2].copy(alpha = 0.26f), Color.Transparent), center = Offset(500f, 700f), radius = 800f))
        )
      VibeBg.DynamicArtwork,
      VibeBg.CinematicBlur -> {
        val cinematic = preset == VibeBg.CinematicBlur
        Crossfade(targetState = artworkUrl, animationSpec = tween(700), label = "bgArt") { url ->
          if (url != null) {
            AsyncImage(
              model = url,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().scale(if (cinematic) 1.5f else 1.25f).blur(if (cinematic) 64.dp else 36.dp).alpha(if (cinematic) 0.38f else 0.26f),
            )
          }
        }
        // Artwork colours tint the glow so the mood follows the song.
        Box(
          Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(palette.a.copy(alpha = 0.13f), palette.c.copy(alpha = 0.07f), Color.Transparent))
          )
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (cinematic) 0.58f else 0.60f)))
      }
    }
    // Soft top light for the glass feel.
    Box(Modifier.fillMaxWidth().fillMaxHeight(0.35f).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.04f), Color.Transparent))))
  }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EarPanel(engine: VibeingEngine, ear: Ear, accent: Color, modifier: Modifier) {
  val state = if (ear == Ear.LEFT) engine.left else engine.right
  val presets = VibeBg.values()
  // Saved separately per ear, so changing one never touches the other.
  var bgIndex by rememberPreference(intPreferencesKey("vibeing_bg_" + ear.name.lowercase()), VibeBg.DynamicArtwork.ordinal)
  val preset = presets.getOrElse(bgIndex) { VibeBg.DynamicArtwork }
  var menuOpen by remember { mutableStateOf(false) }
  var query by rememberSaveable("q" + ear.name) { mutableStateOf("") }
  var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
  var searching by remember { mutableStateOf(false) }
  val current = state.current
  val shape = RoundedCornerShape(28.dp)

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

  Box(modifier.clip(shape).buddyGlass(shape, accent, strength = 0.55f)) {
    PanelBackground(preset, current?.thumbnail, accent, ear)

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
          Text(if (ear == Ear.LEFT) "L" else "R", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        GlassSearchField(
          query = query,
          onChange = { query = it },
          placeholder = if (ear == Ear.LEFT) "Search left song" else "Search right song",
          accent = accent,
          modifier = Modifier.weight(1f),
        )
        Box {
          Box(Modifier.size(40.dp).clip(CircleShape).clickable { menuOpen = true }, contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.more_vert), contentDescription = "Menu", tint = Color.White)
          }
          DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            modifier = Modifier.background(Color(0xF0141720)).buddyGlass(RoundedCornerShape(20.dp), accent, strength = 0.5f),
          ) {
            Text("Background", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            presets.forEachIndexed { i, b ->
              DropdownMenuItem(
                text = { Text(b.label + if (i == bgIndex) "  ✓" else "", color = Color.White, fontSize = 14.sp) },
                onClick = {
                  bgIndex = i
                  menuOpen = false
                },
              )
            }
          }
        }
      }

      if (query.isNotBlank()) {
        SearchResults(
          results,
          searching,
          accent,
          onPlay = { song ->
            engine.playNow(ear, song)
            query = ""
          },
          onAdd = { engine.enqueue(ear, it) },
        )
      } else if (current == null) {
        EmptyEarSuggestions(engine, ear, accent)
      } else {
        NowPlaying(engine, ear, state, accent)
      }
    }
  }
}

@Composable
private fun GlassSearchField(query: String, onChange: (String) -> Unit, placeholder: String, accent: Color, modifier: Modifier) {
  val source = remember { MutableInteractionSource() }
  val focused by source.collectIsFocusedAsState()
  val strength by animateFloatAsState(if (focused) 0.9f else 0.45f, tween(250), label = "searchFocus")
  val shape = RoundedCornerShape(21.dp)
  BasicTextField(
    value = query,
    onValueChange = onChange,
    singleLine = true,
    interactionSource = source,
    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
    cursorBrush = SolidColor(accent),
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = {}),
    modifier = modifier.height(42.dp).buddyGlass(shape, accent, strength = strength),
    decorationBox = { inner ->
      Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.search), contentDescription = null, tint = if (focused) accent else TextMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
          if (query.isEmpty()) Text(placeholder, color = TextMuted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          inner()
        }
        if (query.isNotEmpty()) {
          Icon(
            painterResource(R.drawable.close),
            contentDescription = "Clear",
            tint = Color.White,
            modifier = Modifier.size(28.dp).clip(CircleShape).clickable { onChange("") }.padding(5.dp),
          )
        }
      }
    },
  )
}

/**
 * An ear with no song yet shows songs to pick from straight away: songs similar to what the other ear plays, or popular
 * songs if the other ear is empty too. Tapping one starts it in this ear only.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EmptyEarSuggestions(engine: VibeingEngine, ear: Ear, accent: Color) {
  val other = if (ear == Ear.LEFT) engine.right else engine.left
  val seed = other.current
  var list by remember { mutableStateOf<List<SongItem>>(emptyList()) }
  var loading by remember { mutableStateOf(true) }
  LaunchedEffect(seed?.id) {
    loading = true
    list =
      if (seed != null) VibeingRecommender.suggest(seed, setOf(seed.id), limit = 20)
      else withContext(Dispatchers.IO) { echo.music.iad1tya.ui.component.fetchLanguageSongs("latest hit songs").take(20) }
    loading = false
  }
  Text(
    if (seed != null) "Suggested for the ${if (ear == Ear.LEFT) "left" else "right"} ear" else "Pick a song",
    color = accent,
    fontWeight = FontWeight.Bold,
    fontSize = 12.sp,
    letterSpacing = 1.sp,
    modifier = Modifier.padding(top = 8.dp, start = 2.dp),
  )
  SearchResults(list, loading, accent, onPlay = { engine.playNow(ear, it) }, onAdd = { engine.enqueue(ear, it) })
}

@Composable
private fun SearchResults(results: List<SongItem>, searching: Boolean, accent: Color, onPlay: (SongItem) -> Unit, onAdd: (SongItem) -> Unit) {
  if (searching && results.isEmpty()) {
    Text("Searching…", color = TextMuted, modifier = Modifier.padding(12.dp))
    return
  }
  LazyColumn(Modifier.fillMaxSize().padding(top = 6.dp)) {
    items(results, key = { it.id }) { song ->
      Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPlay(song) }.padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AsyncImage(song.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
          Text(song.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(song.artists.joinToString { it.name }, color = TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

  // Poll only while the song is playing or being scrubbed, so a paused ear costs no CPU.
  LaunchedEffect(state.isPlaying, current?.id) {
    position = engine.positionMs(ear)
    duration = engine.durationMs(ear)
    while (state.isPlaying) {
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
      Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.music_note), null, tint = accent.copy(alpha = 0.8f), modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(8.dp))
        Text("Search a song for the ${if (ear == Ear.LEFT) "left" else "right"} ear", color = TextMuted, fontSize = 14.sp)
      }
      return@Column
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
      Crossfade(targetState = current.thumbnail, animationSpec = tween(450), label = "art") { url ->
        AsyncImage(
          model = url,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(112.dp).shadow(14.dp, RoundedCornerShape(22.dp), ambientColor = accent, spotColor = accent).clip(RoundedCornerShape(22.dp)),
        )
      }
      Spacer(Modifier.width(14.dp))
      Column(Modifier.weight(1f)) {
        Text(current.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(current.artists.joinToString { it.name }, color = TextMuted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        state.error?.let { Text(it, color = Color(0xFFFFAB40), fontSize = 11.sp) }
        Spacer(Modifier.height(8.dp))
        PlaybackBars(playing = state.isPlaying, color = accent, modifier = Modifier.fillMaxWidth().height(26.dp))
      }
    }

    val progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(progress, tween(250, easing = LinearEasing), label = "progress")
    Slider(
      value = if (dragging) dragValue else animatedProgress,
      onValueChange = {
        dragging = true
        dragValue = it
      },
      onValueChangeFinished = {
        engine.seekTo(ear, (dragValue * duration).toLong())
        position = (dragValue * duration).toLong()
        dragging = false
      },
      colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.18f)),
      modifier = Modifier.height(26.dp).padding(top = 6.dp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(fmt(if (dragging) (dragValue * duration).toLong() else position), color = TextMuted, fontSize = 11.sp)
      Text(fmt(duration), color = TextMuted, fontSize = 11.sp)
    }

    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = { engine.previous(ear) }, modifier = Modifier.size(52.dp)) {
        Icon(painterResource(R.drawable.skip_previous), "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
      }
      Spacer(Modifier.width(14.dp))
      val pressScale by animateFloatAsState(if (state.isPlaying) 1f else 0.94f, tween(200), label = "playScale")
      Box(
        Modifier.size(64.dp).scale(pressScale).shadow(12.dp, CircleShape, ambientColor = accent, spotColor = accent).clip(CircleShape)
          .background(Brush.linearGradient(listOf(Color.White, accent.copy(alpha = 0.85f))))
          .clickable { engine.togglePlay(ear) },
        contentAlignment = Alignment.Center,
      ) {
        Crossfade(targetState = state.isPlaying, animationSpec = tween(180), label = "playIcon") { playing ->
          Icon(painterResource(if (playing) R.drawable.pause else R.drawable.play), if (playing) "Pause" else "Play", tint = Color.Black, modifier = Modifier.size(32.dp))
        }
      }
      Spacer(Modifier.width(14.dp))
      IconButton(onClick = { engine.next(ear) }, modifier = Modifier.size(52.dp)) {
        Icon(painterResource(R.drawable.skip_next), "Next", tint = Color.White, modifier = Modifier.size(30.dp))
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(painterResource(R.drawable.volume_up), null, tint = TextMuted, modifier = Modifier.size(18.dp))
      Slider(
        value = state.volume,
        onValueChange = { engine.setVolume(ear, it) },
        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White.copy(alpha = 0.75f), inactiveTrackColor = Color.White.copy(alpha = 0.18f)),
        modifier = Modifier.height(26.dp).weight(1f).padding(start = 8.dp),
      )
    }

    if (state.queue.size > 1 && state.index < state.queue.size - 1) {
      SectionLabel("UP NEXT · ${state.queue.size - state.index - 1}", accent)
      state.queue.forEachIndexed { i, s ->
        if (i > state.index) {
          Text(
            s.title,
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { engine.playQueueIndex(ear, i) }.padding(vertical = 7.dp, horizontal = 4.dp),
          )
        }
      }
    }

    if (recs.isNotEmpty()) {
      SectionLabel("PLAY NEXT", accent)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(recs, key = { it.id }) { song ->
          Column(Modifier.width(100.dp).clip(RoundedCornerShape(16.dp)).clickable { engine.enqueue(ear, song) }) {
            Box {
              AsyncImage(song.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.size(100.dp).clip(RoundedCornerShape(16.dp)))
              Icon(
                painterResource(R.drawable.add),
                "Add to queue",
                tint = Color.Black,
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)).padding(3.dp),
              )
            }
            Text(song.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp, start = 2.dp, end = 2.dp))
          }
        }
      }
      Spacer(Modifier.height(8.dp))
    }
  }
}

@Composable
private fun SectionLabel(text: String, accent: Color) {
  Text(text, color = accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 10.dp, bottom = 5.dp))
}

/**
 * Decorative bars that move only while this ear is playing. They are driven by playback state, not by the real audio
 * signal (no amplitude is read from the decoder), so they show "playing" rather than pretending to be a spectrum.
 */
@Composable
private fun PlaybackBars(playing: Boolean, color: Color, modifier: Modifier) {
  if (playing) {
    val t = rememberInfiniteTransition(label = "bars")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "barPhase")
    DrawBars(phase, true, color, modifier)
  } else {
    DrawBars(0f, false, color, modifier)
  }
}

@Composable
private fun DrawBars(phase: Float, live: Boolean, color: Color, modifier: Modifier) {
  Canvas(modifier) {
    val n = 22
    val gap = 3.dp.toPx()
    val barW = (size.width - gap * (n - 1)) / n
    for (i in 0 until n) {
      val f = if (live) 0.25f + 0.75f * abs(sin(phase + i * 0.55f) * sin(phase * 0.5f + i * 0.21f)) else 0.14f
      val h = size.height * f
      drawRoundRect(
        brush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.35f)), startY = size.height - h, endY = size.height),
        topLeft = Offset(i * (barW + gap), size.height - h),
        size = Size(barW, h),
        cornerRadius = CornerRadius(barW / 2f),
      )
    }
  }
}

private fun fmt(ms: Long): String {
  val total = (ms / 1000).coerceAtLeast(0)
  return "%d:%02d".format(total / 60, total % 60)
}
