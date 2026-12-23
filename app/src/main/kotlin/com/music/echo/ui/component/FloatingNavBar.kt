/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
@file:OptIn(ExperimentalSharedTransitionApi::class)

package echo.music.iad1tya.ui.component

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.component.floatingtabbar.FloatingTabBar
import echo.music.iad1tya.ui.component.floatingtabbar.FloatingTabBarDefaults
import echo.music.iad1tya.ui.component.floatingtabbar.FloatingTabBarScrollConnection
import echo.music.iad1tya.ui.player.FloatingMiniPlayer
import echo.music.iad1tya.ui.screens.Screens
import echo.music.iad1tya.utils.rememberLitePerformance

/**
 * The floating Liquid Glass navigation bar, following BitChord's (github.com/kushagrasinghx/BitChord,
 * GPL-3.0): a medium-sized capsule of five tabs (Home, Explore, Podcasts, Library and Search folded
 * in as the last tab), a lens-style selection pill that slides, stretches and refracts between tabs
 * and follows a finger held down and dragged across the bar, and a separate now-playing capsule
 * above it.
 *
 * Collapses to an inline pill while scrolling down (driven by [scrollConnection]) and expands back
 * on scroll up. When [showPlayerAccessory] is true the now playing controls dock into the bar as an
 * accessory (a capsule above the tabs when expanded, inline between the tab pill and the search tab
 * when collapsed) and [onAccessoryClick] opens the full player.
 */
@Composable
fun AppFloatingNavBar(
  navigationItems: List<Screens>,
  currentRoute: String?,
  onItemClick: (Screens, Boolean) -> Unit,
  scrollConnection: FloatingTabBarScrollConnection,
  modifier: Modifier = Modifier,
  pureBlack: Boolean = false,
  showPlayerAccessory: Boolean = false,
  onAccessoryClick: () -> Unit = {},
  onSearchLongClick: (() -> Unit)? = null,
) {

  val glassConfig = LocalGlassEffectConfig.current
  val useGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR)
  val lite = rememberLitePerformance()

  val backgroundColor =
    when {
      useGlass -> Color.Transparent
      pureBlack -> Color.Black
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

  val adaptiveTextColor =
    if (glassConfig.textColor.isSpecified) {
      glassConfig.textColor
    } else if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
      Color.Black
    } else {
      Color.White
    }

  val selectedContentColor =
    when {
      useGlass -> adaptiveTextColor
      pureBlack -> Color.White
      else -> MaterialTheme.colorScheme.primary
    }

  val unselectedContentColor =
    when {
      useGlass -> adaptiveTextColor.copy(alpha = 0.65f)
      pureBlack -> Color.White.copy(alpha = 0.65f)
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  // The travelling selection pill: a whitened wash on glass (lighter on a light surface so it
  // reads as a raised lens rather than a shadow), and the primary tint on the plain bar.
  val onLightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f
  val indicatorColor =
    when {
      useGlass -> Color.White.copy(alpha = if (onLightSurface) 0.5f else 0.14f)
      pureBlack -> Color.White.copy(alpha = 0.14f)
      else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    }

  // Give each independently-sized surface its own glass modifier, produced fresh inside
  // composition: the tab pill, the standalone tab and the inline pill are measured differently,
  // and a shared modifier instance reuses a stale outline.
  val pillShape = remember { RoundedCornerShape(percent = 50) }
  val glassSurface: @Composable () -> Modifier = {
    if (useGlass) Modifier.liquidGlass(config = glassConfig, shape = pillShape) else Modifier
  }
  val inlineAccessoryGlassModifier =
    if (useGlass) Modifier.liquidGlass(config = glassConfig, shape = pillShape) else Modifier
  val expandedAccessoryGlassModifier =
    if (useGlass) Modifier.liquidGlass(config = glassConfig, shape = pillShape) else Modifier

  val selectedTabKey =
    navigationItems
      .firstOrNull { screen -> isRouteSelected(currentRoute, screen.route, navigationItems) }
      ?.route

  val searchScreen = navigationItems.firstOrNull { it == Screens.Search }
  val tabScreens = remember(navigationItems) { navigationItems.filter { it != Screens.Search } }

  val accessoryContentColor =
    when {
      useGlass -> adaptiveTextColor
      pureBlack -> Color.White
      else -> MaterialTheme.colorScheme.onSurface
    }
  val inlineAccessory:
    (@Composable
    SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? =
    if (showPlayerAccessory) {
      { accessoryModifier, _ ->
        FloatingMiniPlayer(
          isInline = true,
          contentColor = accessoryContentColor,
          onClick = onAccessoryClick,
          modifier = accessoryModifier.then(inlineAccessoryGlassModifier),
        )
      }
    } else {
      null
    }
  val expandedAccessory:
    (@Composable
    SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? =
    if (showPlayerAccessory) {
      { accessoryModifier, _ ->
        FloatingMiniPlayer(
          isInline = false,
          contentColor = accessoryContentColor,
          onClick = onAccessoryClick,
          modifier = accessoryModifier.fillMaxWidth().then(expandedAccessoryGlassModifier),
        )
      }
    } else {
      null
    }

  FloatingTabBar(
    selectedTabKey = selectedTabKey,
    scrollConnection = scrollConnection,
    // A medium capsule: capped so it does not sprawl on tablets, centred by the caller's
    // alignment, and kept clear of the screen edges and the gesture area by its padding.
    modifier = modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 4.dp),
    tabBarContentModifier = glassSurface,
    inlineAccessory = inlineAccessory,
    expandedAccessory = expandedAccessory,
    colors =
      FloatingTabBarDefaults.colors(
        backgroundColor = backgroundColor,
        accessoryBackgroundColor = backgroundColor,
        indicatorColor = indicatorColor,
      ),
    sizes =
      FloatingTabBarDefaults.sizes(
        tabBarContentPadding = PaddingValues(NavBarPillInset),
        tabExpandedContentPadding = PaddingValues(vertical = NavBarTabVerticalPadding),
      ),
    mergeStandaloneWhenExpanded = true,
    glassSelectionPill = useGlass && !lite,
    // The tab content lambdas are captured once per contentKey, so anything they
    // close over (selection, colors) must be part of the key to avoid stale UI.
    contentKey =
      listOf(selectedTabKey, navigationItems, selectedContentColor, unselectedContentColor),
  ) {
    tabScreens.forEach { screen ->
      val isSelected = screen.route == selectedTabKey
      tab(
        key = screen.route,
        title = { NavTabLabel(stringResource(screen.titleId), isSelected, selectedContentColor, unselectedContentColor) },
        icon = {
          NavTabIcon(
            painter =
              painterResource(if (isSelected) screen.iconIdActive else screen.iconIdInactive),
            description = stringResource(screen.titleId),
            tint = if (isSelected) selectedContentColor else unselectedContentColor,
          )
        },
        onClick = { onItemClick(screen, isSelected) },
      )
    }

    searchScreen?.let { screen ->
      val isSelected = screen.route == selectedTabKey
      standaloneTab(
        key = screen.route,
        icon = {
          NavTabIcon(
            painter =
              painterResource(if (isSelected) screen.iconIdActive else screen.iconIdInactive),
            description = stringResource(screen.titleId),
            tint = if (isSelected) selectedContentColor else unselectedContentColor,
          )
        },
        onClick = { onItemClick(screen, isSelected) },
        onLongClick = onSearchLongClick,
        title = { NavTabLabel(stringResource(screen.titleId), isSelected, selectedContentColor, unselectedContentColor) },
      )
    }
  }
}

/** Space between the capsule's rim and its selection pill. */
private val NavBarPillInset = 4.dp

/** Each tab's own vertical padding: with the glyph and label below it, a bar about 54dp tall. */
private val NavBarTabVerticalPadding = 5.dp

private val NavTabIconSize = 24.dp

@Composable
private fun NavTabIcon(painter: androidx.compose.ui.graphics.painter.Painter, description: String, tint: Color) {
  Icon(
    painter = painter,
    contentDescription = description,
    tint = tint,
    modifier = Modifier.size(NavTabIconSize),
  )
}

@Composable
private fun NavTabLabel(text: String, isSelected: Boolean, selected: Color, unselected: Color) {
  Text(
    text = text,
    color = if (isSelected) selected else unselected,
    fontSize = 10.sp,
    letterSpacing = 0.3.sp,
    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}
