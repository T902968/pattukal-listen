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
import androidx.compose.foundation.lazy.LazyListScope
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
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import kotlinx.coroutines.CancellationException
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

/**
 * A themed row of podcasts on the screen. Each row is filled live from the public podcast
 * directory with these searches, so nothing here is a made-up show or a made-up episode: every
 * show is a real publisher's feed and every episode is one of its own audio files.
 */
private data class PodcastCategory(val title: String, val subtitle: String, val queries: List<String>)

private val podcastCategories = listOf(
    PodcastCategory("Motivation", "Malayalam motivational talks", listOf("malayalam motivation", "malayalam motivational speech")),
    PodcastCategory("Educational", "Learn something new", listOf("malayalam education", "malayalam learning podcast")),
    PodcastCategory("Technology", "Gadgets, apps and the internet", listOf("malayalam technology", "malayalam tech podcast")),
    PodcastCategory("Science & Knowledge", "Curious about the world", listOf("malayalam science", "malayalam general knowledge")),
    PodcastCategory("History & Culture", "Kerala and beyond", listOf("malayalam history", "kerala culture podcast")),
    PodcastCategory("Interviews", "Conversations worth hearing", listOf("malayalam interview", "malayalam conversations")),
    PodcastCategory("Personal Development", "Habits, mindset, growth", listOf("malayalam self improvement", "malayalam personal development")),
    PodcastCategory("Entertainment", "Comedy, cinema and chat", listOf("malayalam entertainment", "malayalam comedy podcast", "malayalam cinema podcast")),
    PodcastCategory("Stories", "Storytelling and audio tales", listOf("malayalam stories", "malayalam katha podcast")),
    PodcastCategory("Ramayana", "Ramayana-related audio", listOf("ramayanam malayalam", "ramayana podcast")),
    PodcastCategory("Mahabharata", "Mahabharata-related audio", listOf("mahabharatham malayalam", "mahabharata podcast")),
    PodcastCategory("More to Explore", "Other Malayalam audio programmes", listOf("malayalam podcast", "malayalam audio programme", "malayalam talk show"))
)

private val malayalamHint = Regex("[\\u0D00-\\u0D7F]|malayalam|malayali|kerala|mallu", RegexOption.IGNORE_CASE)

/** Shows that are plainly Malayalam (script or name) first, so rows lead with the right language. */
private fun List<PodcastShow>.malayalamFirst(): List<PodcastShow> =
    sortedByDescending { malayalamHint.containsMatchIn("${it.title} ${it.author}") }

private class PodcastCatalog(private val client: HttpClient) {
    suspend fun search(term: String, limit: Int = 35): List<PodcastShow> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(term.ifBlank { "Malayalam podcast" }, "UTF-8")
        val response = client.get(
            "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=$limit&country=IN&term=$encoded"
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
                        // Cards are 140 dp; the 600 px file is ~4x more data than needed. The directory serves any size by URL.
                        artwork = item.optString("artworkUrl600").takeIf(String::isNotBlank)
                            ?.replace("600x600", "360x360"),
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
    var query by remember { mutableStateOf("") }
    // null while the category rows are showing; the search results once the user has searched.
    var searchResults by remember { mutableStateOf<List<PodcastShow>?>(null) }
    val categoryShows = remember { mutableStateMapOf<String, List<PodcastShow>>() }
    var selectedShow by remember { mutableStateOf<PodcastShow?>(null) }
    var episodes by remember { mutableStateOf(emptyList<PodcastEpisode>()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    DisposableEffect(client) {
        onDispose { client.close() }
    }

    fun search(term: String) {
        if (term.isBlank()) {
            searchResults = null
            return
        }
        query = term
        selectedShow = null
        episodes = emptyList()
        loading = true
        message = null
        scope.launch {
            try {
                val found = catalog.search(term).malayalamFirst()
                searchResults = found
                if (found.isEmpty()) message = "No podcasts found. Try another search."
            } catch (error: Exception) {
                message = "Couldn't load podcasts. Check your connection and try again."
            } finally {
                loading = false
            }
        }
    }

    fun openShow(show: PodcastShow) {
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
                Text("Malayalam talks, stories, interviews and more.", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("EXPLORE BY LANGUAGE", modifier = Modifier.padding(horizontal = 20.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Malayalam", "Hindi", "Tamil", "Telugu", "Kannada", "Sanskrit", "English", "Arabic")) { language ->
                        Text(
                            language,
                            modifier = Modifier.clip(RoundedCornerShape(30.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .clickable { search("$language podcast") }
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
                    items(podcastCategories.map { it.title }) { category ->
                        Text(
                            category,
                            modifier = Modifier.clip(RoundedCornerShape(30.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .clickable { search("malayalam $category") }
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
        } ?: run {
            val results = searchResults
            if (results != null) {
                item {
                    TextButton(
                        onClick = { searchResults = null; query = ""; message = null },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) { Text("← ALL PLAYLISTS") }
                }
                items(results) { show -> PodcastShowRow(show = show, onClick = { openShow(show) }) }
            } else {
                podcastCategoryRows(categoryShows, catalog, onShow = { openShow(it) })
            }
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

private fun LazyListScope.podcastCategoryRows(
    cache: androidx.compose.runtime.snapshots.SnapshotStateMap<String, List<PodcastShow>>,
    catalog: PodcastCatalog,
    onShow: (PodcastShow) -> Unit
) {
    items(podcastCategories, key = { it.title }) { category ->
        PodcastCategoryRow(category = category, cache = cache, catalog = catalog, onShow = onShow)
    }
}

/** One themed row: a title, a subtitle, and a strip of equally sized show cards. */
@Composable
private fun PodcastCategoryRow(
    category: PodcastCategory,
    cache: androidx.compose.runtime.snapshots.SnapshotStateMap<String, List<PodcastShow>>,
    catalog: PodcastCatalog,
    onShow: (PodcastShow) -> Unit
) {
    val shows = cache[category.title]
    var attempt by remember { mutableStateOf(0) }

    // Rows load as they scroll into view, one search at a time, so opening the tab doesn't fire a
    // dozen directory requests at once.
    LaunchedEffect(category.title, attempt) {
        if (cache[category.title] != null) return@LaunchedEffect
        // Rows seen in the last 30 minutes come straight from memory, even after leaving and re-opening the tab.
        PodcastRowCache.get(category.title)?.let { cache[category.title] = it; return@LaunchedEffect }
        // All of a row's searches run at the same time instead of one after another.
        val loaded =
            kotlinx.coroutines.coroutineScope {
                category.queries.map { term ->
                    async {
                        try {
                            catalog.search(term, limit = 20)
                        } catch (cancelled: CancellationException) {
                            // The row scrolled away mid-load: leave the cache empty so it loads again later.
                            throw cancelled
                        } catch (_: Exception) {
                            // One failed search shouldn't blank the row; the others may still succeed.
                            emptyList()
                        }
                    }
                }.awaitAll().flatten()
            }
        val rowShows = loaded.distinctBy { it.feedUrl }.malayalamFirst().take(24)
        if (rowShows.isNotEmpty()) PodcastRowCache.put(category.title, rowShows)
        cache[category.title] = rowShows
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(category.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(category.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        when {
            shows == null -> Box(
                modifier = Modifier.fillMaxWidth().height(PodcastCardHeight),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) }

            shows.isEmpty() -> TextButton(
                onClick = { cache.remove(category.title); attempt++ },
                modifier = Modifier.padding(horizontal = 12.dp)
            ) { Text("Couldn't load this playlist · TAP TO RETRY") }

            else -> LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(shows, key = { it.feedUrl }) { show ->
                    PodcastShowCard(show = show, onClick = { onShow(show) })
                }
            }
        }
    }
}

/** Process-wide memory of loaded rows. Empty (failed) results are never stored, so a retry always fetches again. */
private object PodcastRowCache {
    private const val TTL_MS = 30 * 60 * 1000L
    private val rows = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<PodcastShow>>>()
    fun get(key: String): List<PodcastShow>? =
        rows[key]?.takeIf { System.currentTimeMillis() - it.first < TTL_MS }?.second
    fun put(key: String, shows: List<PodcastShow>) { rows[key] = System.currentTimeMillis() to shows }
}

private val PodcastCardWidth = 140.dp
private val PodcastCardHeight = 214.dp

/** Square artwork over a two-line title and a one-line publisher, the same size for every show. */
@Composable
private fun PodcastShowCard(show: PodcastShow, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(PodcastCardWidth).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PodcastArtwork(title = show.title, image = show.artwork, modifier = Modifier.size(PodcastCardWidth))
        Text(
            show.title,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            show.author,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
