/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
@file:OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)

package echo.music.iad1tya.ui.component

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.component.floatingtabbar.FloatingTabBarScrollConnection
import echo.music.iad1tya.ui.player.FloatingMiniPlayer
import echo.music.iad1tya.ui.screens.Screens
import kotlin.math.abs
import kotlin.math.roundToInt

// Ported from BitChord's FloatingBottomBar: a floating glass capsule with a
// sliding, stretching selection pill, drag-to-switch, and a separate floating
// mini-player capsule standing above it.
private val PillInset = 4.dp
private val TabVerticalPadding = 6.5.dp
private val TabIconSize = 28.dp
private const val Stretch = 0.16f
private const val Squash = 0.5f
private val GlassSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 320f)

/**
 * The iOS 26 style floating navigation bar, an alternative to [AppNavigationBar].
 *
 * Collapses to an inline pill while scrolling down (driven by [scrollConnection]) and expands back
 * on scroll up. The search destination is rendered as the standalone circular tab. When the liquid
 * glass effect is enabled for the navigation bar, the tab
 *
 * When [showPlayerAccessory] is true the now playing controls dock into the bar as an accessory (a
 * pill above the tabs when expanded, inline between the tab pill and the search tab when collapsed)
 * and [onAccessoryClick] opens the full player.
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
  onMusicRecognitionClick: (() -> Unit)? = null,
  musicRecognitionContentDescription: String = "",
  onSearchLongClick: (() -> Unit)? = null,
) {
  val glassConfig = LocalGlassEffectConfig.current
  val useGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR)
  val capsule = remember { RoundedCornerShape(percent = 50) }

  val surfaceColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainerHigh
  val adaptive =
    when {
      glassConfig.textColor.isSpecified -> glassConfig.textColor
      MaterialTheme.colorScheme.surface.luminance() > 0.5f -> Color.Black
      else -> Color.White
    }
  val selectedTint =
    when {
      useGlass -> adaptive
      pureBlack -> Color.White
      else -> MaterialTheme.colorScheme.primary
    }
  val unselectedTint =
    when {
      useGlass -> adaptive.copy(alpha = 0.65f)
      pureBlack -> Color.White.copy(alpha = 0.65f)
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val edge = Color.White.copy(alpha = if (useGlass) 0.28f else 0.10f)

  val tabs = navigationItems
  val selectedIndex =
    tabs.indexOfFirst { isRouteSelected(currentRoute, it.route, navigationItems) }.coerceAtLeast(0)
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current

  var dragOffset by remember { mutableFloatStateOf(0f) }
  var rowSize by remember { mutableStateOf(IntSize.Zero) }
  val n = tabs.size.coerceAtLeast(1)
  val gapPx = with(density) { 6.dp.toPx() }
  val tabWidthPx = if (rowSize.width > 0) (rowSize.width - gapPx * (n - 1)) / n else 0f
  val tabStepPx = if (rowSize.width > 0) (rowSize.width + gapPx) / n else 0f

  val currentSelected by rememberUpdatedState(selectedIndex)
  val currentStep by rememberUpdatedState(tabStepPx)
  val currentLast by rememberUpdatedState(tabs.lastIndex)
  val currentTabs by rememberUpdatedState(tabs)
  val currentOnClick by rememberUpdatedState(onItemClick)

  val pillTarget = if (tabStepPx > 0f) selectedIndex * tabStepPx + dragOffset else 0f
  val pillOffset by animateFloatAsState(pillTarget, GlassSpring, label = "pillOffset")
  val lag =
    if (tabStepPx > 0f) (abs(pillTarget - pillOffset) / tabStepPx).coerceIn(0f, 1f) else 0f
  var lastTickTab by remember { mutableStateOf(selectedIndex) }
  LaunchedEffect(selectedIndex) {
    dragOffset = 0f
    lastTickTab = selectedIndex
  }

  Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    if (showPlayerAccessory) {
      FloatingMiniPlayer(
        isInline = false,
        contentColor = if (useGlass) adaptive else if (pureBlack) Color.White else MaterialTheme.colorScheme.onSurface,
        onClick = onAccessoryClick,
        modifier =
          Modifier.fillMaxWidth()
            .clip(capsule)
            .then(
              if (useGlass) Modifier.liquidGlass(config = glassConfig, shape = RoundedCornerShape(percent = 50))
              else Modifier.background(surfaceColor)
            )
            .border(0.5.dp, edge, capsule),
      )
      Spacer(Modifier.height(8.dp))
    }

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .clip(capsule)
          .then(
            if (useGlass) Modifier.liquidGlass(config = glassConfig, shape = RoundedCornerShape(percent = 50))
            else Modifier.background(surfaceColor)
          )
          .border(0.5.dp, edge, capsule)
          .padding(PillInset)
    ) {
      if (tabWidthPx > 0f) {
        Box(
          modifier =
            Modifier.width(with(density) { tabWidthPx.toDp() })
              .height(with(density) { rowSize.height.toDp() })
              .graphicsLayer {
                translationX = pillOffset
                scaleX = 1f + lag * Stretch
                scaleY = 1f - lag * Stretch * Squash
              }
              .clip(capsule)
              .background(
                if (useGlass) adaptive.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
              )
        )
      }

      Row(
        modifier =
          Modifier.fillMaxWidth()
            .onSizeChanged { rowSize = it }
            .pointerInput(Unit) {
              var total = 0f
              var startIndex = currentSelected
              detectHorizontalDragGestures(
                onDragStart = {
                  total = 0f
                  startIndex = currentSelected
                },
                onDragCancel = { dragOffset = 0f },
                onDragEnd = {
                  val step = currentStep
                  if (step > 0f) {
                    val idx =
                      (startIndex + total / step).coerceIn(0f, currentLast.toFloat()).roundToInt()
                    if (idx != currentSelected) currentOnClick(currentTabs[idx], false)
                  }
                  dragOffset = 0f
                },
                onHorizontalDrag = { _, delta ->
                  val step = currentStep
                  if (step <= 0f) return@detectHorizontalDragGestures
                  total += delta
                  val f = (startIndex + total / step).coerceIn(0f, currentLast.toFloat())
                  dragOffset = f * step - currentSelected * step
                  val approx = f.roundToInt()
                  if (approx != lastTickTab) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    lastTickTab = approx
                  }
                },
              )
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        tabs.forEachIndexed { index, screen ->
          val selected = index == selectedIndex
          val scale by animateFloatAsState(if (selected) 1.08f else 1f, GlassSpring, label = "tabScale")
          val tint by
            animateColorAsState(
              if (selected) selectedTint else unselectedTint,
              tween(200),
              label = "tabTint",
            )
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.weight(1f)
                .clip(capsule)
                .combinedClickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onLongClick =
                    when {
                      screen == Screens.Search -> onSearchLongClick
                      screen == Screens.Library && onMusicRecognitionClick != null ->
                        onMusicRecognitionClick
                      else -> null
                    },
                  onClick = {
                    if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onItemClick(screen, selected)
                  },
                )
                .padding(vertical = TabVerticalPadding),
          ) {
            Icon(
              painter = painterResource(if (selected) screen.iconIdActive else screen.iconIdInactive),
              contentDescription = stringResource(screen.titleId),
              tint = tint,
              modifier = Modifier.size(TabIconSize).graphicsLayer {
                scaleX = scale
                scaleY = scale
              },
            )
            Spacer(Modifier.height(1.dp))
            Text(
              text = stringResource(screen.titleId),
              color = tint,
              fontSize = 10.sp,
              letterSpacing = 0.5.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
