package echo.music.iad1tya.playback.vibeing

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface HeadsetState {
  /** A stereo headset that can keep left and right apart is connected. [name] is the device name. */
  data class Ready(val name: String, val wireless: Boolean) : HeadsetState

  /** Vibeing must not start (or must stop). [reason] is shown to the user as is. */
  data class Blocked(val reason: String) : HeadsetState
}

/**
 * Decides whether the connected output can really play one song in each ear, and keeps watching for the headset being
 * unplugged. This is a software check: Android reports the device type, not what the hardware does with the two
 * channels, so a "Ready" result is the best that can be known without listening.
 */
class VibeingHeadsetChecker(context: Context) {
  private val appContext = context.applicationContext
  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  private val _state = MutableStateFlow<HeadsetState>(evaluate())
  val state: StateFlow<HeadsetState> = _state

  private val callback =
    object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
    }

  init {
    audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
  }

  fun refresh() {
    _state.value = evaluate()
  }

  fun release() {
    runCatching { audioManager.unregisterAudioDeviceCallback(callback) }
  }

  private fun evaluate(): HeadsetState {
    // Android's "mono audio" accessibility switch folds both channels together for every app.
    val monoSetting = runCatching { Settings.System.getInt(appContext.contentResolver, "master_mono", 0) }.getOrDefault(0)
    if (monoSetting == 1) {
      return HeadsetState.Blocked("Mono audio is switched on in Android accessibility settings, so left and right cannot be separated. Turn it off and try again.")
    }
    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
    val usable = outputs.firstOrNull { it.isUsable() }
    if (usable != null) {
      val wireless = usable.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || usable.type == BLE_HEADSET
      val name = usable.productName?.toString()?.takeIf { it.isNotBlank() } ?: if (wireless) "Bluetooth headset" else "Wired headset"
      return HeadsetState.Ready(name, wireless)
    }
    val onlySco = outputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO } && outputs.none { it.isUsable() }
    return HeadsetState.Blocked(
      when {
        onlySco -> "Your Bluetooth device is in call mode, which is mono. Vibeing Together needs normal music (A2DP) stereo."
        else -> "Connect a stereo headset (wired, USB or Bluetooth music mode). The phone speaker cannot play one song in each ear."
      }
    )
  }

  private fun AudioDeviceInfo.isUsable(): Boolean {
    if (!isSink) return false
    val typeOk =
      when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        BLE_HEADSET -> true
        else -> false
      }
    if (!typeOk) return false
    // A sink that only exposes one channel cannot carry two songs.
    val counts = channelCounts
    return counts.isEmpty() || counts.any { it >= 2 } || channelMasks.isEmpty()
  }

  private companion object {
    // TYPE_BLE_HEADSET is API 31; the constant is 26.
    val BLE_HEADSET = if (Build.VERSION.SDK_INT >= 31) AudioDeviceInfo.TYPE_BLE_HEADSET else -1
  }
}
