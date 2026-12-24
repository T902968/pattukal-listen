package echo.music.iad1tya.playback.queues

import androidx.media3.common.MediaItem
import com.music.innertube.YouTube
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.MediaMetadata
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

class YouTubeAlbumRadio(
  private var playlistId: String,
) : Queue {
  override val preloadItem: MediaMetadata? = null

  private val endpoint: WatchEndpoint
    get() = WatchEndpoint(playlistId = playlistId)

  private var albumSongCount = 0
  private var continuation: String? = null
  private var firstTimeLoaded: Boolean = false

  override suspend fun getInitialStatus(): Queue.Status =
    withContext(IO) {
      // One transient InnerTube failure used to make the whole album silently do nothing; retry a few times.
      var lastError: Throwable? = null
      var albumSongs = emptyList<com.music.innertube.models.SongItem>()
      for (attempt in 0..2) {
        val result = YouTube.albumSongs(playlistId)
        val songs = result.getOrNull().orEmpty()
        if (songs.isNotEmpty()) {
          albumSongs = songs
          break
        }
        lastError = result.exceptionOrNull()
        if (attempt < 2) kotlinx.coroutines.delay(600L * (attempt + 1))
      }
      if (albumSongs.isEmpty()) throw lastError ?: IllegalStateException("Album has no songs")
      albumSongCount = albumSongs.size
      Queue.Status(
        title = albumSongs.first().album?.name.orEmpty(),
        items = albumSongs.map { it.toMediaItem() },
        mediaItemIndex = 0
      )
    }

  override fun hasNextPage(): Boolean = !firstTimeLoaded || continuation != null

  override suspend fun nextPage(): List<MediaItem> =
    withContext(IO) {
      val nextResult = YouTube.next(endpoint, continuation).getOrThrow()
      continuation = nextResult.continuation
      if (!firstTimeLoaded) {
        firstTimeLoaded = true
        nextResult.items.subList(albumSongCount, nextResult.items.size).map { it.toMediaItem() }
      } else {
        nextResult.items.map { it.toMediaItem() }
      }
    }
}
