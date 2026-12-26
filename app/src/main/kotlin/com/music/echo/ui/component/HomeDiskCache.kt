package echo.music.iad1tya.ui.component

import android.content.Context
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Remembers the last Home rows on disk so the next app start shows them at once while fresh songs load in the
 * background. Without this every start waited for several YouTube searches before the Magic Cube and the language rows
 * appeared.
 */
object HomeDiskCache {
  private fun file(context: Context, name: String) =
    File(context.applicationContext.filesDir, "home_cache_" + name.hashCode().toUInt().toString(16) + ".json")

  fun save(context: Context, name: String, rows: List<Pair<String, List<SongItem>>>) {
    runCatching {
      val arr = JSONArray()
      rows.filter { it.second.isNotEmpty() }.forEach { (title, songs) ->
        val songArr = JSONArray()
        songs.forEach { s ->
          songArr.put(
            JSONObject()
              .put("id", s.id)
              .put("t", s.title)
              .put("th", s.thumbnail)
              .put("a", s.artists.firstOrNull()?.name ?: "")
              .put("ai", s.artists.firstOrNull()?.id ?: JSONObject.NULL)
          )
        }
        arr.put(JSONObject().put("title", title).put("songs", songArr))
      }
      if (arr.length() > 0) file(context, name).writeText(arr.toString())
    }
  }

  fun load(context: Context, name: String): List<Pair<String, List<SongItem>>> =
    runCatching {
        val f = file(context, name)
        if (!f.exists()) return@runCatching emptyList()
        val arr = JSONArray(f.readText())
        (0 until arr.length()).map { i ->
          val row = arr.getJSONObject(i)
          val songsArr = row.getJSONArray("songs")
          row.getString("title") to
            (0 until songsArr.length()).map { j ->
              val o = songsArr.getJSONObject(j)
              val artistName = o.optString("a")
              SongItem(
                id = o.getString("id"),
                title = o.getString("t"),
                artists = if (artistName.isBlank()) emptyList() else listOf(Artist(artistName, o.optString("ai").takeIf { it.isNotBlank() && it != "null" })),
                thumbnail = o.optString("th"),
              )
            }
        }
      }
      .getOrDefault(emptyList())

  fun saveSongs(context: Context, name: String, songs: List<SongItem>) = save(context, name, listOf("" to songs))

  fun loadSongs(context: Context, name: String): List<SongItem> = load(context, name).firstOrNull()?.second.orEmpty()
}
