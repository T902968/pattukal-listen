package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.SongItem
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.MusicLanguageOption
import echo.music.iad1tya.constants.MusicLanguageOptions
import echo.music.iad1tya.constants.MusicLanguagesKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.ui.component.parseMusicLanguages
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One real music video found by YouTube search, labelled with the hashtag bucket it came from. */
data class ExploreShort(
  val id: String,
  val title: String,
  val artist: String,
  val thumbnail: String,
  val durationSec: Int?,
  val tag: String,
)

/** An artist shown in the Explore artists row. */
data class ExploreArtist(val id: String, val name: String, val thumbnail: String)

/**
 * Data for the top of Explore: music-video shorts (selected languages first, other languages only as a
 * fallback) and the artists row. Everything comes from YouTube search and the user's own library.
 */
@HiltViewModel
class ExploreShortsViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
) : ViewModel() {
  private val _shorts = MutableStateFlow<List<ExploreShort>>(emptyList())
  val shorts: StateFlow<List<ExploreShort>> = _shorts

  private val _artists = MutableStateFlow<List<ExploreArtist>>(emptyList())
  val artists: StateFlow<List<ExploreArtist>> = _artists

  private val _shortsLoading = MutableStateFlow(true)
  val shortsLoading: StateFlow<Boolean> = _shortsLoading

  private val unavailable = HashSet<String>()

  private data class Bucket(val tag: String, val query: String)

  private fun bucketsFor(language: MusicLanguageOption): List<Bucket> {
    val industry = language.industry.substringBefore(' ').lowercase()
    return listOf(
      Bucket("#$industry", "${language.label} official music video"),
      Bucket("#${language.label.lowercase()} dance", "${language.label} dance song video"),
    )
  }

  private suspend fun fetchBucket(bucket: Bucket): List<ExploreShort> =
    runCatching {
        YouTube.search(bucket.query, YouTube.SearchFilter.FILTER_VIDEO).getOrNull()?.items.orEmpty()
      }
      .getOrDefault(emptyList())
      .filterIsInstance<SongItem>()
      .filter { item ->
        val d = item.duration
        // Skip compilations and tiny clips; unknown durations are kept.
        (d == null || d in 90..600) && item.thumbnail.isNotBlank()
      }
      .take(4)
      .map {
        ExploreShort(
          id = it.id,
          title = it.title,
          artist = it.artists.joinToString { a -> a.name },
          thumbnail = it.thumbnail,
          durationSec = it.duration,
          tag = bucket.tag,
        )
      }

  private suspend fun fetchAll(buckets: List<Bucket>): List<ExploreShort> =
    coroutineScope { buckets.map { async(Dispatchers.IO) { fetchBucket(it) } }.awaitAll() }
      .let { lists ->
        // Interleave the buckets so neighbouring cards differ in language/tag.
        val out = ArrayList<ExploreShort>()
        val max = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until max) lists.forEach { l -> l.getOrNull(i)?.let(out::add) }
        out
      }

  fun loadShorts() {
    if (_shorts.value.isNotEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      _shortsLoading.value = true
      val selected = parseMusicLanguages(context.dataStore.get(MusicLanguagesKey, ""))
      val primary = selected.take(3).flatMap(::bucketsFor) + Bucket("#peppy", "peppy songs official music video")
      val result = LinkedHashMap<String, ExploreShort>()
      fetchAll(primary).forEach { result.putIfAbsent(it.id, it) }
      if (result.size < 8) {
        // Not enough in the chosen languages (or none chosen): allow other languages.
        val others = MusicLanguageOptions.filter { o -> selected.none { it.code == o.code } }.shuffled().take(3)
        fetchAll(others.map { Bucket("#${it.industry.substringBefore(' ').lowercase()}", "${it.label} official music video") })
          .forEach { result.putIfAbsent(it.id, it) }
      }
      _shorts.value = result.values.filter { it.id !in unavailable }.take(18)
      _shortsLoading.value = false
    }
  }

  /** Called when a video's stream could not be resolved or played: it disappears from Explore. */
  fun markUnavailable(id: String) {
    unavailable.add(id)
    _shorts.value = _shorts.value.filter { it.id != id }
  }

  fun loadArtists() {
    if (_artists.value.isNotEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      val library =
        runCatching { database.allArtistsByPlayTime().first() }
          .getOrDefault(emptyList())
          .filter { it.artist.isYouTubeArtist && !it.artist.thumbnailUrl.isNullOrBlank() }
          .map { ExploreArtist(it.artist.id, it.artist.name, it.artist.thumbnailUrl!!) }
      val out = LinkedHashMap<String, ExploreArtist>()
      library.take(20).forEach { out.putIfAbsent(it.id, it) }
      if (out.size < 10) {
        val selected = parseMusicLanguages(context.dataStore.get(MusicLanguagesKey, ""))
        val languages = selected.ifEmpty { MusicLanguageOptions.shuffled().take(2) }.take(3)
        val found =
          coroutineScope {
            languages
              .map { lang ->
                async {
                  runCatching {
                      YouTube.search("${lang.label} singers", YouTube.SearchFilter.FILTER_ARTIST)
                        .getOrNull()
                        ?.items
                        .orEmpty()
                    }
                    .getOrDefault(emptyList())
                    .filterIsInstance<ArtistItem>()
                    .filter { !it.thumbnail.isNullOrBlank() }
                    .take(8)
                }
              }
              .awaitAll()
          }
        val max = found.maxOfOrNull { it.size } ?: 0
        for (i in 0 until max) found.forEach { l ->
          l.getOrNull(i)?.let { out.putIfAbsent(it.id, ExploreArtist(it.id, it.title, it.thumbnail!!)) }
        }
      }
      _artists.value = out.values.take(24)
    }
  }
}
