package echo.music.iad1tya.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import echo.music.iad1tya.extensions.toEnum
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Latest DataStore contents, read once at startup and kept fresh by every preference collector. */
internal object PrefSnapshot {
  @Volatile var value: Preferences? = null

  fun get(context: android.content.Context): Preferences? {
    value?.let { return it }
    val loaded =
      try {
        kotlinx.coroutines.runBlocking { context.dataStore.data.first() }
      } catch (e: Exception) {
        null
      }
    if (value == null) value = loaded
    return value
  }
}

@Composable
fun <T> rememberPreference(
  key: Preferences.Key<T>,
  defaultValue: T,
): MutableState<T> {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  fun convert(prefs: Preferences?): T {
    val value =
      try {
        prefs?.get(key)
      } catch (e: Exception) {
        null
      }
    return if (
      value != null &&
        defaultValue != null &&
        (defaultValue !is Set<*>) &&
        value::class != defaultValue::class
    ) {
      defaultValue
    } else {
      (value ?: defaultValue) as T
    }
  }

  // The first frame must already show the SAVED value. Starting from defaultValue made the app flash the default
  // theme (for example the GTA VI one) for a moment before the stored preference arrived.
  val initial = remember(key) { convert(PrefSnapshot.get(context)) }
  val state =
    remember(key) {
        context.dataStore.data
          .map { prefs ->
            PrefSnapshot.value = prefs
            convert(prefs)
          }
          .distinctUntilChanged()
      }
      .collectAsState(initial = initial)

  return remember(key) {
    object : MutableState<T> {
      override var value: T
        get() = state.value
        set(value) {
          coroutineScope.launch { context.dataStore.edit { it[key] = value } }
        }

      override fun component1() = value

      override fun component2(): (T) -> Unit = { value = it }
    }
  }
}

@Composable
inline fun <reified T : Enum<T>> rememberEnumPreference(
  key: Preferences.Key<String>,
  defaultValue: T,
): MutableState<T> {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val state =
    remember(key) {
        context.dataStore.data
          .map { prefs ->
            val value =
              try {
                prefs[key]
              } catch (e: Exception) {
                null
              }
            (if (value != null && value !is String) null else value as String?).toEnum(
              defaultValue = defaultValue
            )
          }
          .distinctUntilChanged()
      }
      .collectAsState(initial = defaultValue)

  return remember(key) {
    object : MutableState<T> {
      override var value: T
        get() = state.value
        set(value) {
          coroutineScope.launch { context.dataStore.edit { it[key] = value.name } }
        }

      override fun component1() = value

      override fun component2(): (T) -> Unit = { value = it }
    }
  }
}
