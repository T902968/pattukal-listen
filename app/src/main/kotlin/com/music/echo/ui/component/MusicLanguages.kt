package echo.music.iad1tya.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import echo.music.iad1tya.ui.utils.resize
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.constants.MUSIC_LANGUAGE_SKIPPED
import echo.music.iad1tya.constants.MusicLanguageOption
import echo.music.iad1tya.constants.MusicLanguageOptions
import echo.music.iad1tya.constants.MusicLanguagesKey
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** Codes saved in [MusicLanguagesKey], without the "skipped" marker. */
fun parseMusicLanguages(raw: String): List<MusicLanguageOption> =
  raw.split(',').mapNotNull { code -> MusicLanguageOptions.firstOrNull { it.code == code.trim() } }

/** Multi-select language chooser. Used for the first-launch popup and from the AI hub settings. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MusicLanguageDialog(
  initial: List<String>,
  onSave: (List<String>) -> Unit,
  onSkip: (() -> Unit)?,
  onDismiss: () -> Unit,
) {
  var selected by remember { mutableStateOf(initial.toSet()) }
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(28.dp),
    title = { Text("Choose your music languages") },
    text = {
      Column {
        Text(
          "Pick the languages you listen to. Your first Home rows will show songs in these languages. The app itself stays in English.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          MusicLanguageOptions.forEach { option ->
            val on = option.code in selected
            Column(
              Modifier.clip(RoundedCornerShape(18.dp))
                .background(
                  if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                  else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                )
                .border(
                  1.dp,
                  if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                  RoundedCornerShape(18.dp),
                )
                .clickable { selected = if (on) selected - option.code else selected + option.code }
                .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
              Text(option.label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
              Text(
                option.industry,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        enabled = selected.isNotEmpty(),
        onClick = { onSave(MusicLanguageOptions.map { it.code }.filter { it in selected }) },
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = { if (onSkip != null) onSkip() else onDismiss() }) {
        Text(if (onSkip != null) "Skip" else "Cancel")
      }
    },
  )
}

/** Shows the first-launch language popup once for new users. Saving or skipping both end the prompt. */
@Composable
fun FirstLaunchMusicLanguagePrompt() {
  val (raw, setRaw) = rememberPreference(MusicLanguagesKey, defaultValue = "")
  var dismissedThisSession by remember { mutableStateOf(false) }
  // Wait for the startup intro to leave, plus a short gap, so the dialog never opens on top of the intro.
  val introDone by PattukalStartup.done.collectAsState()
  var gapPassed by remember { mutableStateOf(false) }
  LaunchedEffect(introDone) {
    if (introDone) {
      kotlinx.coroutines.delay(350)
      gapPassed = true
    }
  }
  if (raw.isEmpty() && !dismissedThisSession && gapPassed) {
    MusicLanguageDialog(
      initial = emptyList(),
      onSave = { setRaw(it.joinToString(",")) },
      onSkip = { setRaw(MUSIC_LANGUAGE_SKIPPED) },
      onDismiss = { dismissedThisSession = true },
    )
  }
}

/** Searches for songs, retrying once when YouTube answers with nothing (a transient failure on slow networks). */
internal suspend fun fetchLanguageSongs(query: String): List<SongItem> =
  withContext(Dispatchers.IO) {
    repeat(2) { attempt ->
      val found =
        runCatching { YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()?.items.orEmpty() }
          .getOrDefault(emptyList())
          .filterIsInstance<SongItem>()
      if (found.isNotEmpty()) return@withContext found
      if (attempt == 0) kotlinx.coroutines.delay(800)
    }
    emptyList()
  }

/**
 * Remembers which songs Home has already shown so no song appears in two rows. Reset when the user refreshes Home.
 */
object HomeSongDedupe {
  private val seen = HashSet<String>()
  private var generation: Any? = null

  @Synchronized
  fun reset(key: Any?) {
    if (generation != key) {
      generation = key
      seen.clear()
    }
  }

  /** Returns only songs not shown before and marks them as shown. */
  @Synchronized
  fun claim(songs: List<SongItem>, limit: Int): List<SongItem> {
    val out = ArrayList<SongItem>()
    for (song in songs) {
      if (out.size >= limit) break
      if (seen.add(song.id)) out.add(song)
    }
    return out
  }

  @Synchronized fun claimId(id: String): Boolean = seen.add(id)
}

/**
 * Two rows of songs in the user's chosen languages for the top of Home. Row one is the first language,
 * row two is the second language (or more songs of the first one). [refreshKey] reshuffles on refresh.
 */
@Composable
fun LanguageSongRows(refreshKey: Any?, mood: String? = null) {
  val (raw, _) = rememberPreference(MusicLanguagesKey, defaultValue = "")
  val languages = remember(raw) { parseMusicLanguages(raw) }
  if (languages.isEmpty()) return
  // Not gated on the player connection: the rows start loading at once instead of waiting for the service to bind.
  val context = LocalContext.current

  val first = languages.first()
  val second = languages.getOrNull(1)
  val cacheKey = "lang|$raw|$refreshKey|$mood"
  HomeSongDedupe.reset(refreshKey)
  val rows by
    produceState<List<Pair<String, List<SongItem>>>>(initialValue = HomeCache.get(cacheKey) ?: emptyList(), raw, refreshKey, mood) {
      HomeCache.get<List<Pair<String, List<SongItem>>>>(cacheKey)?.let { value = it; return@produceState }
      // Show the rows from the last visit immediately; fresh ones are fetched in the background for next time.
      val diskName = "lang|$raw|$mood"
      val saved =
        withContext(Dispatchers.IO) { HomeDiskCache.load(context, diskName) }
          .map { (t, l) -> t to HomeSongDedupe.claim(l, 14) }
          .filter { it.second.isNotEmpty() }
      if (saved.isNotEmpty()) {
        value = saved
        HomeCache.put(cacheKey, saved)
      }
      val suffixes =
        if (mood.isNullOrBlank()) listOf("new", "hits", "top", "popular", "latest", "trending").shuffled()
        else listOf("$mood songs", "$mood hits")
      val fresh =
        coroutineScope {
          listOf(
              async {
                (if (mood.isNullOrBlank()) "${first.label} songs" else "${first.label} · $mood") to HomeSongDedupe.claim(fetchLanguageSongs("${first.query} ${suffixes[0]}").shuffled(), 14)
              },
              async {
                val l = second ?: first
                (if (!mood.isNullOrBlank()) "${l.label} · $mood" else if (second != null) "${l.label} songs" else "More ${l.label}") to
                  HomeSongDedupe.claim(fetchLanguageSongs("${l.query} ${suffixes[1]}").shuffled(), 14)
              },
            )
            .awaitAll()
            .filter { it.second.isNotEmpty() }
        }
      if (fresh.isNotEmpty()) {
        withContext(Dispatchers.IO) { HomeDiskCache.save(context, diskName, fresh) }
        if (saved.isEmpty()) {
          value = fresh
          HomeCache.put(cacheKey, fresh)
          fresh.forEach { HomeRowLoader.prefetchThumbnails(context, it.second) }
        }
      }
    }

  rows.forEach { (title, songs) -> SongCardRow(title = title, songs = songs) }
}

/** Row title to search query. Mostly general catalogues (Bollywood, Hollywood, Featured, genres); language rows are mixed in sparingly. */
private val HomeCatalogue =
  listOf(
    "Featured · Trending now" to "trending songs this week",
    "Bollywood Hits" to "bollywood hit songs",
    "Hollywood Hits" to "english pop hits",
    "Featured · New releases" to "new songs released this week",
    "Bollywood Romantic" to "bollywood romantic songs",
    "Top Hollywood Pop" to "top english pop songs",
    "Featured · Chart toppers" to "global top 50 songs",
    "Bollywood Party" to "bollywood party dance songs",
    "Hollywood Chill" to "english chill songs",
    "Featured · Throwback" to "2000s throwback hits",
    "Punjabi Beats" to "punjabi hit songs",
    "Bollywood 90s Gold" to "90s bollywood evergreen songs",
    "Hip-hop Heat" to "hip hop hits",
    "Featured · Acoustic" to "acoustic songs",
    "K-pop Hits" to "kpop hits",
    "Sufi & Ghazal" to "sufi songs",
    "Rock Classics" to "classic rock hits",
    "Lo-fi Focus" to "lofi chill beats",
    "Latin Hits" to "latin pop hits",
    "EDM Energy" to "edm festival hits",
    "Bollywood Sad Songs" to "bollywood sad songs arijit singh",
    "Hollywood Workout" to "english workout songs",
    "Featured · Road trip" to "road trip songs",
    "Featured · Rain & Chill" to "rain songs",
  )

/** How many extra rows can exist before the catalogue (plus language rows) repeats. */
fun maxMorePlaylistRows(languageCount: Int): Int = HomeCatalogue.size + (HomeCatalogue.size / 4) * languageCount.coerceAtLeast(0)

private class MoreRowSpec(val title: String, val query: String)

private fun morePlaylistSpec(index: Int, languages: List<MusicLanguageOption>): MoreRowSpec {
  val languageSlot = languages.isNotEmpty() && index % 5 == 4
  val catalogueIndex = index - (if (languages.isEmpty()) 0 else index / 5)
  if (languageSlot) {
    val language = languages[(index / 5) % languages.size]
    val suffix = listOf("hits", "new", "popular", "top").let { it[(index / 5) % it.size] }
    return MoreRowSpec("${language.label} picks", "${language.query} $suffix")
  }
  val (title, query) = HomeCatalogue[catalogueIndex.coerceAtLeast(0) % HomeCatalogue.size]
  return MoreRowSpec(title, query)
}

/**
 * Loads the lower Home rows ahead of time instead of when the user scrolls to them. Every load goes through one
 * place: finished rows live in [HomeCache], a row that is already being fetched is shared (no duplicate request),
 * and at most three searches run at once. Artwork of a finished row is queued on the Coil loader with the same
 * request the cards use, so the cards find it in cache.
 */
object HomeRowLoader {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val gate = Semaphore(3)
  private val inFlight = ConcurrentHashMap<String, Deferred<List<SongItem>>>()

  /** Queues the first [max] thumbnails of [songs] on the shared Coil loader (memory + disk cache). */
  fun prefetchThumbnails(context: Context, songs: List<SongItem>, max: Int = 8) {
    val app = context.applicationContext
    val loader = SingletonImageLoader.get(app)
    songs.asSequence().map { it.thumbnail }.filter { it.isNotBlank() }.distinct().take(max).forEach { url ->
      loader.enqueue(ImageRequest.Builder(app).data(url.resize(360, 360)).size(Size(360, 360)).build())
    }
  }

  /** Returns the row for [index], from cache, from a request already running, or by starting one. */
  suspend fun loadMoreRow(context: Context, raw: String, index: Int, refreshKey: Any?): List<SongItem> {
    val key = "more|$raw|$index|$refreshKey"
    HomeCache.get<List<SongItem>>(key)?.let { return it }
    val spec = morePlaylistSpec(index, parseMusicLanguages(raw))
    HomeSongDedupe.reset(refreshKey)
    val app = context.applicationContext
    val job =
      inFlight.computeIfAbsent(key) { k ->
        scope.async(start = CoroutineStart.LAZY) {
          try {
            gate.withPermit {
              val found = HomeSongDedupe.claim(fetchLanguageSongs(spec.query).shuffled(), 16)
              if (found.isNotEmpty()) {
                HomeCache.put(k, found)
                prefetchThumbnails(app, found)
              }
              found
            }
          } finally {
            inFlight.remove(k)
          }
        }
      }
    job.start()
    return try {
      job.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      emptyList()
    }
  }

  /** Starts loading rows 0 until [count] in the background, three at a time. Safe to call repeatedly. */
  fun prefetchMoreRows(context: Context, raw: String, refreshKey: Any?, count: Int) {
    val app = context.applicationContext
    for (i in 0 until count) scope.launch { loadMoreRow(app, raw, i, refreshKey) }
  }
}

/**
 * One more row for the Home list. [index] picks the row from the catalogue; every fifth row is the user's language
 * instead. Songs already shown in any other Home row are skipped, so nothing repeats.
 */
@Composable
fun MorePlaylistRow(index: Int, refreshKey: Any?) {
  val (raw, _) = rememberPreference(MusicLanguagesKey, defaultValue = "")
  val languages = remember(raw) { parseMusicLanguages(raw) }
  val context = LocalContext.current
  val title = morePlaylistSpec(index, languages).title
  val cacheKey = "more|$raw|$index|$refreshKey"
  val songs by
    produceState<List<SongItem>>(initialValue = HomeCache.get(cacheKey) ?: emptyList(), raw, index, refreshKey) {
      HomeCache.get<List<SongItem>>(cacheKey)?.let { value = it; return@produceState }
      val diskName = "more|$raw|$index"
      val saved =
        HomeSongDedupe.claim(withContext(Dispatchers.IO) { HomeDiskCache.loadSongs(context, diskName) }, 16)
      if (saved.isNotEmpty()) {
        value = saved
        HomeCache.put(cacheKey, saved)
      }
      val fresh = HomeRowLoader.loadMoreRow(context, raw, index, refreshKey)
      if (fresh.isNotEmpty()) {
        withContext(Dispatchers.IO) { HomeDiskCache.saveSongs(context, diskName, fresh) }
        if (saved.isEmpty()) value = fresh
      }
    }
  if (songs.isNotEmpty()) SongCardRow(title = title, songs = songs)
}
