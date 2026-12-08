package echo.music.iad1tya.ui.component

import androidx.compose.runtime.Composable
import echo.music.iad1tya.constants.SeenNewFeaturesKey
import echo.music.iad1tya.utils.rememberPreference

/**
 * The "new feature" red dots. Only features added in the current update are listed here, so existing
 * features never carry a dot. Each id includes the update it arrived in; shipping a later update just
 * adds new ids (and drops these), so users only see dots for what is new to them. A dot goes away the
 * moment its feature is opened and stays gone: the seen ids are saved in preferences.
 */
object NewFeatures {
  private const val UPDATE = "2026.12"

  /** Settings > Player & Audio entry, until that screen has been opened. */
  const val PLAYER_AUDIO = "$UPDATE:player_audio"
  /** Spatial Audio (width, 8D rotation, reverb). */
  const val SPATIAL_AUDIO = "$UPDATE:spatial_audio"
  /** Mono audio. */
  const val MONO_AUDIO = "$UPDATE:mono_audio"
}

/** Whether [id] still deserves a red dot, and how to mark it seen (call when the feature is opened). */
class NewFeatureState(val isNew: Boolean, val markSeen: () -> Unit)

@Composable
fun rememberNewFeature(id: String): NewFeatureState {
  val (seen, setSeen) = rememberPreference(SeenNewFeaturesKey, defaultValue = "")
  val ids = seen.split(',').filter { it.isNotEmpty() }
  return NewFeatureState(
    isNew = id !in ids,
    markSeen = { if (id !in ids) setSeen((ids + id).joinToString(",")) },
  )
}
