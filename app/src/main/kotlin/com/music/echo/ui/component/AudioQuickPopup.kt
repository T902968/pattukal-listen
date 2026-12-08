package echo.music.iad1tya.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.SpatialAudioKey
import echo.music.iad1tya.constants.SpatialReverbPresetKey
import echo.music.iad1tya.constants.SpatialRotationDepthKey
import echo.music.iad1tya.constants.SpatialRotationEnabledKey
import echo.music.iad1tya.constants.SpatialRotationSpeedKey
import echo.music.iad1tya.constants.SpatialWidthKey
import echo.music.iad1tya.eq.audio.ReverbPreset
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt

/** A glass pill next to the Cinema mode pill. Opens [AudioQuickPopup]. */
@Composable
fun AudioQuickButton(color: Color, modifier: Modifier = Modifier) {
  var open by rememberSaveable { mutableStateOf(false) }
  Row(
    modifier =
      modifier
        .glassSurface(RoundedCornerShape(50), color)
        .clickable(onClickLabel = "Adjust audio") { open = true }
        .padding(horizontal = 18.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(painterResource(R.drawable.graphic_eq), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
    Text("Audio", color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
  }
  if (open) AudioQuickPopup(onDismiss = { open = false })
}

/** Quick Spatial Audio controls from the player. The same settings as Settings > Player & Audio. */
@Composable
fun AudioQuickPopup(onDismiss: () -> Unit) {
  val (width, setWidth) = rememberPreference(SpatialAudioKey, defaultValue = false)
  val (widthAmount, setWidthAmount) = rememberPreference(SpatialWidthKey, defaultValue = 1.4f)
  val (rotation, setRotation) = rememberPreference(SpatialRotationEnabledKey, defaultValue = false)
  val (speed, setSpeed) = rememberPreference(SpatialRotationSpeedKey, defaultValue = 0.14f)
  val (depth, setDepth) = rememberPreference(SpatialRotationDepthKey, defaultValue = 0.75f)
  val (presetName, setPreset) = rememberPreference(SpatialReverbPresetKey, defaultValue = "OFF")
  val preset = ReverbPreset.entries.firstOrNull { it.name == presetName } ?: ReverbPreset.OFF

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(28.dp),
    title = { Text("Audio", fontWeight = FontWeight.SemiBold) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        SwitchRow("Stereo width", width, setWidth)
        Slider(value = widthAmount, onValueChange = setWidthAmount, valueRange = 1f..2f, enabled = width)
        Text("${(widthAmount * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)

        SwitchRow("8D spatial rotation", rotation, setRotation)
        Text("Speed ${"%.2f".format(speed)} Hz", style = MaterialTheme.typography.labelMedium)
        Slider(value = speed, onValueChange = setSpeed, valueRange = 0.04f..0.60f, enabled = rotation)
        Text("Panning depth ${(depth * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
        Slider(value = depth, onValueChange = setDepth, valueRange = 0f..1f, enabled = rotation)

        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clickable { setPreset(ReverbPreset.entries[(preset.ordinal + 1) % ReverbPreset.entries.size].name) }
              .padding(vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Reverb")
          Text("${preset.title} (tap to change)", style = MaterialTheme.typography.labelMedium)
        }
        Text(
          "More controls, room size and the equalizer are in Settings > Player & Audio.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
  )
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title)
    Switch(checked = checked, onCheckedChange = onChange)
  }
}
