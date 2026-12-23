package echo.music.iad1tya.ui.screens.podcasts

import android.net.Uri
import android.util.Xml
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.SolidColor
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder

private data class PodcastShow(
    val id: Long,
    val title: String,
    val author: String,
    val artwork: String?,
    val feedUrl: String,
    val category: String
)

private data class PodcastEpisode(
    val title: String,
    val description: String,
    val audioUrl: String,
    val artwork: String?,
    val published: String,
    val duration: String
)

private val epicPodcastShows = listOf(
    PodcastShow(
        id = -101L,
        title = "Ramayana – Valmiki Ramayanam",
        author = "Podcast Bharatii · Sanskrit",
        artwork = "https://i.imgur.com/dQjPQYi.jpg",
        feedUrl = "https://raw.githubusercontent.com/sanskrit-coders/rss-feeds/master/feeds/sa/rAmAyaNa-mUlam.rss",
        category = "Ramayana · Sanskrit audio"
    ),
    PodcastShow(
        id = -102L,
        title = "The Stories of Mahabharata",
        author = "Sudipta Bhawmik · English",
        artwork = null,
        feedUrl = "https://feeds.acast.com/public/shows/thestoriesofmahabharata",
        category = "Mahabharata · English audio"
    )
)

private class PodcastCatalog(private val client: HttpClient) {
    suspend fun search(term: String): List<PodcastShow> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(term.ifBlank { "Malayalam podcast" }, "UTF-8")
        val response = client.get(
            "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=35&country=IN&term=$encoded"
        ).bodyAsText()
        val results = JSONObject(response).optJSONArray("results") ?: return@withContext emptyList()
        buildList {
            for (index in 0 until results.length()) {
                val item = results.optJSONObject(index) ?: continue
                val feed = item.optString("feedUrl").trim()
                if (!feed.startsWith("https://") && !feed.startsWith("http://")) continue
                add(
                    PodcastShow(
                        id = item.optLong("collectionId", index.toLong()),
                        title = item.optString("collectionName", "Untitled podcast"),
                        author = item.optString("artistName", "Podcast publisher"),
                        artwork = item.optString("artworkUrl600").takeIf(String::isNotBlank),
                        feedUrl = feed,
                        category = item.optString("primaryGenreName", "Podcast")
                    )
                )
            }
        }.distinctBy { it.feedUrl }
    }

    suspend fun episodes(show: PodcastShow): List<PodcastEpisode> = withContext(Dispatchers.IO) {
        val xml = client.get(show.feedUrl).bodyAsText()
        val parser = Xml.newPullParser().apply {
            setInput(StringReader(xml))
        }
        val result = mutableListOf<PodcastEpisode>()
        var insideEntry = false
        var title = ""
        var description = ""
        var audio = ""
        var artwork: String? = show.artwork
        var published = ""
        var duration = ""

        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        insideEntry = true
                        title = ""
                        description = ""
                        audio = ""
                        artwork = show.artwork
                        published = ""
                        duration = ""
                    } else if (insideEntry) {
                        when (tag) {
                            "title" -> title = parser.nextText().trim()
                            "description", "summary", "content:encoded" ->
                                description = parser.nextText().trim().take(1200)
                            "enclosure" -> audio = parser.getAttributeValue(null, "url") ?: audio
                            "link" -> {
                                val rel = parser.getAttributeValue(null, "rel")
                                val type = parser.getAttributeValue(null, "type").orEmpty()
                                if (rel == "enclosure" || type.startsWith("audio/")) {
                                    audio = parser.getAttributeValue(null, "href")
                                        ?: parser.getAttributeValue(null, "url")
                                        ?: audio
                                }
                            }
                            "itunes:image" -> artwork =
                                parser.getAttributeValue(null, "href") ?: artwork
                            "pubdate", "published", "updated" -> published = parser.nextText().trim()
                            "itunes:duration" -> duration = parser.nextText().trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase()
                    if (insideEntry && (tag == "item" || tag == "entry")) {
                        if (audio.startsWith("https://") || audio.startsWith("http://")) {
                            result.add(
                                PodcastEpisode(
                                    title = title.ifBlank { "Untitled episode" },
                                    description = description,
                                    audioUrl = audio,
                                    artwork = artwork,
                                    published = published,
                                    duration = duration
                                )
                            )
                        }
                        insideEntry = false
                    }
                }
            }
            parser.next()
        }
        result.take(60)
    }
}

@Composable
fun PodcastsScreen() {
    val playerConnection = LocalPlayerConnection.current
    val client = remember { HttpClient(OkHttp) }
    val catalog = remember(client) { PodcastCatalog(client) }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("Malayalam podcast") }
    var shows by remember { mutableStateOf(epicPodcastShows) }
    var selectedShow by remember { mutableStateOf<PodcastShow?>(null) }
    var episodes by remember { mutableStateOf(emptyList<PodcastEpisode>()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var selectedEpic by remember { mutableStateOf<String?>(null) }

    DisposableEffect(client) {
        onDispose { client.close() }
    }

    fun search(term: String) {
        query = term
        if (term.contains("ramayana", ignoreCase = true)) selectedEpic = "Ramayana"
        else if (term.contains("mahabharata", ignoreCase = true)) selectedEpic = "Mahabharata"
        selectedShow = null
        episodes = emptyList()
        loading = true
        message = null
        scope.launch {
            try {
                shows = catalog.search(term)
                if (shows.isEmpty()) message = "No podcasts found. Try another search."
            } catch (error: Exception) {
                message = "Couldn't load podcasts. Check your connection and try again."
            } finally {
                loading = false
            }
        }
    }



    // Same insets as Home: clears the status bar and the floating navigation bar and mini player.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("PODCASTS", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Listen beyond music.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Discover audio shows, epics and stories in multiple languages.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search(query) }),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("Search podcasts, topics or languages", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        inner()
                    }
                )
                TextButton(onClick = { search(query) }) { Text("SEARCH") }
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("EPIC AUDIO COLLECTIONS", fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Ramayana" to "Ramayana audiobook", "Mahabharata" to "Mahabharata audiobook").forEach { (title, term) ->
                        Column(
                            modifier = Modifier.weight(1f).heightIn(min = 112.dp).clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(if (title == "Ramayana") listOf(Color(0xFF8B4A27), Color(0xFF24150F)) else listOf(Color(0xFF405B78), Color(0xFF151C2A))))
                                .clickable { search(term) }.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(if (title == "Ramayana") "रामायण" else "महाभारत", color = Color.White.copy(alpha = 0.9f), fontSize = 20.sp)
                            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("AUDIO STORIES", color = Color.White.copy(alpha = 0.75f), fontSize = 9.sp, letterSpacing = 1.sp)
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("EXPLORE BY LANGUAGE", modifier = Modifier.padding(horizontal = 20.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Malayalam", "Hindi", "Tamil", "Telugu", "Kannada", "Sanskrit", "English", "Arabic")) { language ->
                        Text(
                            language,
                            modifier = Modifier.clip(RoundedCornerShape(30.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .clickable { val epic = selectedEpic; search(if (epic != null) "$epic $language audiobook" else "$language podcast") }
                                .padding(horizontal = 13.dp, vertical = 9.dp),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("DISCOVER", modifier = Modifier.padding(horizontal = 20.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Motivation", "Interviews", "Technology", "Stories")) { category ->
                        Text(
                            category,
                            modifier = Modifier.clip(RoundedCornerShape(30.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .clickable { search("$category podcast") }
                                .padding(horizontal = 13.dp, vertical = 9.dp),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
        if (loading) {
            item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        }
        message?.let { msg ->
            item { Text(msg, modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        selectedShow?.let { show ->
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { selectedShow = null; episodes = emptyList() }) { Text("← ALL PODCASTS") }
                    Text(show.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(show.author, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("EPISODES", fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                }
            }
            items(episodes) { episode ->
                EpisodeRow(episode = episode, show = show, onPlay = {
                    val metadata = MediaMetadata.Builder()
                        .setTitle(episode.title)
                        .setArtist(show.author)
                        .setAlbumTitle(show.title)
                        .apply { episode.artwork?.let { setArtworkUri(Uri.parse(it)) } }
                        .build()
                    val mediaItem = MediaItem.Builder()
                        .setMediaId(episode.audioUrl)
                        .setUri(episode.audioUrl)
                        // MusicService uses this key to identify direct podcast streams.
                        .setCustomCacheKey("podcast:${episode.audioUrl}")
                        .setMediaMetadata(metadata)
                        .build()
                    playerConnection?.let { connection ->
                        connection.player.setMediaItem(mediaItem)
                        connection.player.prepare()
                        connection.play()
                    }
                })
            }
        } ?: items(shows) { show ->
            PodcastShowRow(show = show, onClick = {
                selectedShow = show
                episodes = emptyList()
                loading = true
                message = null
                scope.launch {
                    try {
                        episodes = catalog.episodes(show)
                        if (episodes.isEmpty()) message = "No playable audio episodes were found in this feed."
                    } catch (error: Exception) {
                        message = "This podcast feed couldn't be loaded."
                    } finally {
                        loading = false
                    }
                }
            })
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun PodcastShowRow(show: PodcastShow, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PodcastArtwork(title = show.title, image = show.artwork, modifier = Modifier.size(72.dp))
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(show.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(show.author, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
            Text(show.category.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        Text("›", fontSize = 25.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EpisodeRow(episode: PodcastEpisode, show: PodcastShow, onPlay: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
            .clickable(onClick = onPlay).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PodcastArtwork(title = episode.title, image = episode.artwork, modifier = Modifier.size(64.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(episode.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(episode.published.ifBlank { show.title }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
            if (episode.duration.isNotBlank()) Text(episode.duration, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
        }
        Text("▶", color = MaterialTheme.colorScheme.primary, fontSize = 17.sp)
    }
}

@Composable
private fun PodcastArtwork(title: String, image: String?, modifier: Modifier = Modifier) {
    Box(modifier = modifier.clip(RoundedCornerShape(15.dp))) {
        if (image != null) {
            AsyncImage(model = image, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            val tint = MaterialTheme.colorScheme.primary
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(tint.copy(alpha = 0.9f), Color(0xFF24242A), Color(0xFF09090B)))
                ).padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("◉", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("PODCAST", color = Color.White.copy(alpha = 0.8f), fontSize = 7.sp, letterSpacing = 1.sp)
                    Text(title, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
