package echo.music.iad1tya.playback.vibeing

import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Play next" suggestions for one ear. This is NOT an AI model. It asks YouTube Music for the songs that follow the
 * current one (its own related-songs radio, which already follows language, genre and mood), then ranks them with simple
 * metadata rules: songs by the same artist first, then the rest in YouTube's order. If the radio returns nothing it falls
 * back to a search for the artist's songs.
 */
object VibeingRecommender {
  suspend fun suggest(seed: SongItem, exclude: Set<String>, limit: Int = 12): List<SongItem> =
    withContext(Dispatchers.IO) {
      val seedArtists = seed.artists.mapNotNull { it.id ?: it.name }.toSet()
      val radio =
        runCatching { YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.items.orEmpty() }.getOrDefault(emptyList())
      val pool =
        radio.ifEmpty {
          val artist = seed.artists.firstOrNull()?.name ?: seed.title
          runCatching { YouTube.search("$artist songs", YouTube.SearchFilter.FILTER_SONG).getOrNull()?.items.orEmpty() }
            .getOrDefault(emptyList())
            .filterIsInstance<SongItem>()
        }
      pool
        .filter { it.id != seed.id && it.id !in exclude }
        .distinctBy { it.id }
        .sortedByDescending { song -> if (song.artists.any { (it.id ?: it.name) in seedArtists }) 1 else 0 }
        .take(limit)
    }
}
