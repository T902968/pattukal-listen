package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import echo.music.iad1tya.ui.screens.explore.ExploreShortsPlayer
import echo.music.iad1tya.viewmodels.ExploreShortsViewModel
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.NavigationTitle
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.ui.component.shimmer.GridItemPlaceHolder
import echo.music.iad1tya.ui.component.shimmer.ShimmerHost
import echo.music.iad1tya.ui.component.shimmer.TextPlaceholder
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.utils.SnapLayoutInfoProvider
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.viewmodels.ChartsViewModel
import echo.music.iad1tya.viewmodels.ExploreViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ExploreScreen(
  navController: NavController,
  exploreViewModel: ExploreViewModel = hiltViewModel(),
  chartsViewModel: ChartsViewModel = hiltViewModel(),
  shortsViewModel: ExploreShortsViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val explorePage by exploreViewModel.explorePage.collectAsState()
  val chartsPage by chartsViewModel.chartsPage.collectAsState()
  val isChartsLoading by chartsViewModel.isLoading.collectAsState()

  val coroutineScope = rememberCoroutineScope()
  val scrollState = rememberScrollState()
  val shorts by shortsViewModel.shorts.collectAsState()
  val shortsLoading by shortsViewModel.shortsLoading.collectAsState()
  val exploreArtists by shortsViewModel.artists.collectAsState()
  var shortsStartIndex by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }
  LaunchedEffect(Unit) {
    shortsViewModel.loadShorts()
    shortsViewModel.loadArtists()
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop by
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState() ?: return

  LaunchedEffect(Unit) {
    if (chartsPage == null) {
      chartsViewModel.loadCharts()
    }
  }

  LaunchedEffect(scrollToTop) {
    if (scrollToTop) {
      scrollState.animateScrollTo(0)
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  Box(
    modifier = Modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier.verticalScroll(scrollState),
    ) {
      Spacer(
        Modifier.height(
          LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateTopPadding(),
        ),
      )

      ExploreShortsRow(
        shorts = shorts,
        loading = shortsLoading,
        onClick = { shortsStartIndex = it },
      )

      if (isChartsLoading || chartsPage == null || explorePage == null) {
        ShimmerHost {
          TextPlaceholder(
            height = 36.dp,
            modifier = Modifier.padding(12.dp).fillMaxWidth(0.5f),
          )
          BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val horizontalLazyGridItemWidthFactor =
              if (maxWidth * 0.475f >= 320.dp) 0.475f else 0.9f
            val horizontalLazyGridItemWidth = maxWidth * horizontalLazyGridItemWidthFactor

            LazyHorizontalGrid(
              rows = GridCells.Fixed(4),
              contentPadding = PaddingValues(start = 4.dp),
              modifier = Modifier.fillMaxWidth().height(ListItemHeight * 4),
            ) {
              items(4) {
                Row(
                  modifier = Modifier.width(horizontalLazyGridItemWidth).padding(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier.size(ListItemHeight - 16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.onSurface),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                  ) {
                    Box(
                      modifier =
                        Modifier.height(16.dp)
                          .width(120.dp)
                          .background(MaterialTheme.colorScheme.onSurface),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                      modifier =
                        Modifier.height(12.dp)
                          .width(80.dp)
                          .background(MaterialTheme.colorScheme.onSurface),
                    )
                  }
                }
              }
            }
          }

          TextPlaceholder(
            height = 36.dp,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp).width(250.dp),
          )
          Row { repeat(2) { GridItemPlaceHolder() } }

          TextPlaceholder(
            height = 36.dp,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp).width(250.dp),
          )
          Row { repeat(2) { GridItemPlaceHolder() } }

          TextPlaceholder(
            height = 36.dp,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp).width(250.dp),
          )
          repeat(4) {
            Row {
              repeat(2) {
                TextPlaceholder(
                  height = MoodAndGenresButtonHeight,
                  modifier = Modifier.padding(horizontal = 6.dp).width(200.dp),
                )
              }
            }
          }
        }
      } else {
        chartsPage
          ?.sections
          ?.filter { it.title != "Top music videos" }
          ?.forEach { section ->
            NavigationTitle(
              title =
                when (section.title) {
                  "Trending" -> stringResource(R.string.trending)
                  else -> section.title.ifEmpty { stringResource(R.string.charts) }
                },
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
              val horizontalLazyGridItemWidthFactor =
                if (maxWidth * 0.475f >= 320.dp) 0.475f else 0.9f
              val horizontalLazyGridItemWidth = maxWidth * horizontalLazyGridItemWidthFactor

              val lazyGridState = rememberLazyGridState()
              val snapLayoutInfoProvider =
                remember(lazyGridState) {
                  SnapLayoutInfoProvider(
                    lazyGridState = lazyGridState,
                    positionInLayout = { layoutSize, itemSize ->
                      (layoutSize * horizontalLazyGridItemWidthFactor / 2f - itemSize / 2f)
                    },
                  )
                }

              LazyHorizontalGrid(
                state = lazyGridState,
                rows = GridCells.Fixed(4),
                flingBehavior = rememberSnapFlingBehavior(snapLayoutInfoProvider),
                contentPadding =
                  WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues(),
                modifier = Modifier.fillMaxWidth().height(ListItemHeight * 4),
              ) {
                itemsIndexed(
                  items = section.items.filterIsInstance<SongItem>().distinctBy { it.id },
                  key = { _, it -> it.id },
                ) { index, song ->
                  YouTubeListItem(
                    item = song,
                    isActive = song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    isSwipeable = false,
                    shape = listItemShape(index % 4, 4),
                    trailingContent = {
                      IconButton(
                        onClick = {
                          menuState.show {
                            YouTubeSongMenu(
                              song = song,
                              navController = navController,
                              onDismiss = menuState::dismiss,
                            )
                          }
                        },
                      ) {
                        Icon(
                          painter = painterResource(R.drawable.more_vert),
                          contentDescription = null,
                        )
                      }
                    },
                    modifier =
                      Modifier.width(horizontalLazyGridItemWidth)
                        .combinedClickable(
                          onClick = {
                            if (song.id == mediaMetadata?.id) {
                              playerConnection.togglePlayPause()
                            } else {
                              playerConnection.playQueue(
                                YouTubeQueue(
                                  endpoint = WatchEndpoint(videoId = song.id),
                                  preloadItem = song.toMediaMetadata(),
                                ),
                              )
                            }
                          },
                          onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuState.show {
                              YouTubeSongMenu(
                                song = song,
                                navController = navController,
                                onDismiss = menuState::dismiss,
                              )
                            }
                          },
                        ),
                  )
                }
              }
            }
          }

        explorePage?.newReleaseAlbums?.let { newReleaseAlbums ->
          NavigationTitle(
            title = stringResource(R.string.new_release_albums),
            onClick = { navController.navigate("new_release") },
          )
          LazyRow(
            contentPadding =
              WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues(),
          ) {
            items(
              items = newReleaseAlbums.distinctBy { it.id },
              key = { it.id },
            ) { album ->
              YouTubeGridItem(
                item = album,
                isActive = mediaMetadata?.album?.id == album.id,
                isPlaying = isPlaying,
                coroutineScope = coroutineScope,
                modifier =
                  Modifier.combinedClickable(
                      onClick = { navController.navigate("album/${album.id}") },
                      onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuState.show {
                          YouTubeAlbumMenu(
                            albumItem = album,
                            navController = navController,
                            onDismiss = menuState::dismiss,
                          )
                        }
                      },
                    )
                    .animateItem(),
              )
            }
          }
        }

        chartsPage
          ?.sections
          ?.find { it.title == "Top music videos" }
          ?.let { topVideosSection ->
            NavigationTitle(
              title = stringResource(R.string.top_music_videos),
            )
            LazyRow(
              contentPadding =
                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues(),
            ) {
              items(
                items = topVideosSection.items.filterIsInstance<SongItem>().distinctBy { it.id },
                key = { it.id },
              ) { video ->
                YouTubeGridItem(
                  item = video,
                  isActive = video.id == mediaMetadata?.id,
                  isPlaying = isPlaying,
                  coroutineScope = coroutineScope,
                  modifier =
                    Modifier.combinedClickable(
                        onClick = {
                          if (video.id == mediaMetadata?.id) {
                            playerConnection.togglePlayPause()
                          } else {
                            playerConnection.playQueue(
                              YouTubeQueue(
                                endpoint = WatchEndpoint(videoId = video.id),
                                preloadItem = video.toMediaMetadata(),
                              ),
                            )
                          }
                        },
                        onLongClick = {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          menuState.show {
                            YouTubeSongMenu(
                              song = video,
                              navController = navController,
                              onDismiss = menuState::dismiss,
                            )
                          }
                        },
                      )
                      .animateItem(),
                )
              }
            }
          }

        explorePage?.moodAndGenres?.let { moodAndGenres ->
          NavigationTitle(
            title = stringResource(R.string.mood_and_genres),
            onClick = { navController.navigate("mood_and_genres") },
          )
          Column(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            moodAndGenres.take(10).chunked(2).forEachIndexed { rowIndex, pair ->
              Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { col, item ->
                  MoodCard(
                    title = item.title,
                    color = MoodCardColors[(rowIndex * 2 + col) % MoodCardColors.size],
                    tilt = if ((rowIndex + col) % 2 == 0) 14f else -12f,
                    onClick = {
                      navController.navigate(
                        "youtube_browse/${item.endpoint.browseId}?params=${item.endpoint.params}"
                      )
                    },
                    modifier = Modifier.weight(1f),
                  )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
              }
            }
          }
        }

        if (exploreArtists.isNotEmpty()) {
          NavigationTitle(title = "Artists")
          LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            items(exploreArtists, key = { it.id }) { artist ->
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                  Modifier.width(92.dp).clip(RoundedCornerShape(12.dp)).clickable {
                    navController.navigate("artist/${artist.id}")
                  },
              ) {
                AsyncImage(
                  model = artist.thumbnail,
                  contentDescription = artist.name,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(84.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                  text = artist.name,
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
              }
            }
          }
        }
      }

      Spacer(
        Modifier.height(
          LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
        )
      )
    }

    shortsStartIndex?.let { start ->
      if (shorts.isNotEmpty()) {
        ExploreShortsPlayer(
          shorts = shorts,
          startIndex = start.coerceIn(0, shorts.lastIndex),
          musicPlayer = playerConnection.player,
          onUnavailable = shortsViewModel::markUnavailable,
          onClose = { shortsStartIndex = null },
        )
      }
    }
  }
}

private val MoodCardColors =
  listOf(
    Color(0xFFDC148C), Color(0xFF1E3264), Color(0xFF8D67AB), Color(0xFFB06239),
    Color(0xFFB02897), Color(0xFF0D7377), Color(0xFFE8115B), Color(0xFF477D95),
    Color(0xFFBA5D07), Color(0xFF503750),
  )

@Composable
private fun MoodCard(
  title: String,
  color: Color,
  tilt: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier.height(104.dp).clip(RoundedCornerShape(10.dp)).background(color).clickable(onClick = onClick)
  ) {
    Text(
      text = title,
      color = Color.White,
      fontWeight = FontWeight.Bold,
      style = MaterialTheme.typography.titleMedium,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(14.dp).fillMaxWidth(0.6f),
    )
    Box(
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(end = 0.dp, bottom = 0.dp)
          .graphicsLayer {
            rotationZ = tilt
            translationX = 18.dp.toPx()
            translationY = 14.dp.toPx()
          }
          .size(76.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.25f)))
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(R.drawable.music_note),
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.85f),
        modifier = Modifier.size(34.dp),
      )
    }
  }
}

@Composable
private fun ExploreShortsRow(
  shorts: List<echo.music.iad1tya.viewmodels.ExploreShort>,
  loading: Boolean,
  onClick: (Int) -> Unit,
) {
  if (shorts.isEmpty() && !loading) return
  LazyRow(
    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (shorts.isEmpty()) {
      items(3) {
        Box(
          Modifier.width(150.dp)
            .height(240.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        )
      }
    } else {
      itemsIndexed(shorts, key = { _, it -> it.id }) { index, short ->
        Box(
          Modifier.width(150.dp)
            .height(240.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { onClick(index) }
        ) {
          AsyncImage(
            model = short.thumbnail,
            contentDescription = short.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            Modifier.fillMaxSize()
              .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)), startY = 300f))
          )
          Text(
            text = short.tag,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
          )
        }
      }
    }
  }
}
