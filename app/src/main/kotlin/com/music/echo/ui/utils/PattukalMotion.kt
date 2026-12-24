package echo.music.iad1tya.ui.utils

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

/** Shared motion language for Pattukal: used for every screen transition (except the startup). */
val PattukalEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)

fun pattukalEnter(forward: Boolean): EnterTransition =
  fadeIn(tween(360, delayMillis = 70, easing = PattukalEase)) +
    scaleIn(tween(460, easing = PattukalEase), initialScale = 0.93f) +
    slideInHorizontally(tween(460, easing = PattukalEase)) { if (forward) it / 7 else -it / 7 }

fun pattukalExit(forward: Boolean): ExitTransition =
  fadeOut(tween(200, easing = PattukalEase)) +
    scaleOut(tween(320, easing = PattukalEase), targetScale = 0.96f) +
    slideOutHorizontally(tween(360, easing = PattukalEase)) { if (forward) -it / 9 else it / 9 }

/**
 * Press feedback for every button, card and row in the app: a small, subtle, native-style ripple
 * (short, small radius, low opacity) with no scaling or bounce. Installed once through
 * [androidx.compose.foundation.LocalIndication].
 */
object PattukalIndication : IndicationNodeFactory {
  override fun create(interactionSource: InteractionSource): DelegatableNode =
    PattukalIndicationNode(interactionSource)

  override fun equals(other: Any?): Boolean = other === PattukalIndication

  override fun hashCode(): Int = 7919
}

private class PattukalIndicationNode(private val interactionSource: InteractionSource) :
  Modifier.Node(), DrawModifierNode {
  private val progress = Animatable(0f)
  private val alpha = Animatable(0f)
  private var origin = Offset.Unspecified

  override fun onAttach() {
    coroutineScope.launch {
      interactionSource.interactions.collect { interaction ->
        when (interaction) {
          is PressInteraction.Press -> {
            origin = interaction.pressPosition
            launch {
              progress.snapTo(0f)
              progress.animateTo(1f, tween(160, easing = LinearOutSlowInEasing))
            }
            launch {
              alpha.snapTo(0.10f)
            }
          }
          is PressInteraction.Release,
          is PressInteraction.Cancel ->
            launch { alpha.animateTo(0f, tween(140, easing = LinearEasing)) }
          else -> Unit
        }
      }
    }
  }

  override fun ContentDrawScope.draw() {
    drawContent()
    val a = alpha.value
    if (a > 0.005f) {
      val c = if (origin.isSpecified) origin else center
      // Small ripple: radius is capped at 56dp however large the card is.
      val r = min(max(size.width, size.height) * 0.5f, 56.dp.toPx()) * (0.35f + 0.65f * progress.value)
      clipRect { drawCircle(color = Color.White.copy(alpha = a), radius = r, center = c) }
    }
  }
}

@Suppress("unused") private val keepIndicationImport: Indication? = null
