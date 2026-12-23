package echo.music.iad1tya.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import echo.music.iad1tya.R

@Immutable
sealed class Screens(
  @StringRes val titleId: Int,
  @DrawableRes val iconIdInactive: Int,
  @DrawableRes val iconIdActive: Int,
  val route: String,
) {
  object Home :
    Screens(
      titleId = R.string.home,
      iconIdInactive = R.drawable.home_outlined,
      iconIdActive = R.drawable.home_filled,
      route = "home"
    )

  object Search :
    Screens(
      titleId = R.string.search,
      iconIdInactive = R.drawable.search,
      iconIdActive = R.drawable.search,
      route = "search_input"
    )

  object Explore :
    Screens(
      titleId = R.string.explore,
      iconIdInactive = R.drawable.grid_view,
      iconIdActive = R.drawable.grid_view,
      route = "explore"
    )

  object Podcasts :
    Screens(
      titleId = R.string.podcasts,
      iconIdInactive = R.drawable.radio,
      iconIdActive = R.drawable.radio,
      route = "podcasts"
    )

  object ListenTogether :
    Screens(
      titleId = R.string.together,
      iconIdInactive = R.drawable.group_outlined,
      iconIdActive = R.drawable.group_filled,
      route = "listen_together"
    )

  object Library :
    Screens(
      titleId = R.string.filter_library,
      iconIdInactive = R.drawable.library_music_outlined,
      iconIdActive = R.drawable.library_music_filled,
      route = "library"
    )

  object Generate :
    Screens(
      titleId = R.string.playlists,
      iconIdInactive = R.drawable.playlist_play,
      iconIdActive = R.drawable.playlist_play,
      route = "generate"
    )

  companion object {
    // Tab order follows the BitChord reference layout: Home, Explore, Podcasts (the radio
    // glyph), Library, then Search, which the floating bar renders as its trailing tab.
    val MainScreens = listOf(Home, Explore, Podcasts, Library, ListenTogether, Search)
  }
}
