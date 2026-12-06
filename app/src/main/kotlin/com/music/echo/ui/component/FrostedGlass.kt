package echo.music.iad1tya.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Cheap frosted-glass surface: a faint white wash plus the specular rim from the liquid glass
 * reference (bright on the top-left, softer bottom-right). It does NOT sample or blur what is behind
 * it, so it costs almost nothing per frame — real backdrop blur is reserved for the nav bar and mini
 * player where the app already has it.
 *
 * Look based on the "iOS Liquid Glass" CodePen by Sachin Kizhakkepurath (MIT).
 */
fun Modifier.frostedGlass(shape: Shape, wash: Float = 0.07f): Modifier =
  this.background(
      Brush.verticalGradient(listOf(Color.White.copy(alpha = wash + 0.03f), Color.White.copy(alpha = wash * 0.5f))),
      shape,
    )
    .border(
      1.dp,
      Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.28f))
      ),
      shape,
    )

/** A one-pixel specular line along the bottom edge of a top bar. */
fun Modifier.frostedBar(): Modifier = this.drawBehind {
  drawLine(
    brush = Brush.horizontalGradient(
      listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent)
    ),
    start = Offset(0f, size.height - 0.5f),
    end = Offset(size.width, size.height - 0.5f),
    strokeWidth = 1f,
  )
}
