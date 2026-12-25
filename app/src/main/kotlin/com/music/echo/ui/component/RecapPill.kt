package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

private val RecapBlue = Color(0xFF3D7BFF)
private val RecapViolet = Color(0xFF8A4DFF)
private val RecapPink = Color(0xFFFF4FA3)
private val RecapGold = Color(0xFFFFC53D)

/**
 * Glowing "RECAP" pill for the Home chip row. A blue, violet, pink and gold gradient slides across it
 * continuously; tapping opens the Recap screen.
 */
@Composable
fun RecapPill(navController: NavController, modifier: Modifier = Modifier) {
  val transition = rememberInfiniteTransition(label = "recap_pill")
  val shift by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
      label = "recap_shift",
    )
  val shape = RoundedCornerShape(50)
  val span = 360f
  val brush =
    Brush.linearGradient(
      colors = listOf(RecapBlue, RecapViolet, RecapPink, RecapGold, RecapBlue),
      start = Offset(shift * span, 0f),
      end = Offset(shift * span + span, span / 3f),
      tileMode = TileMode.Repeated,
    )
  Box(
    modifier =
      modifier
        .shadow(
          elevation = 12.dp,
          shape = shape,
          ambientColor = RecapViolet,
          spotColor = RecapPink,
        )
        .clip(shape)
        .background(brush)
        .clickable { navController.navigate("recap") }
        .padding(horizontal = 18.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = "RECAP",
      color = Color.White,
      fontWeight = FontWeight.ExtraBold,
      fontSize = 14.sp,
      letterSpacing = 1.5.sp,
    )
  }
}
