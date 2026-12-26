package echo.music.iad1tya.playback.vibeing

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

enum class Ear { LEFT, RIGHT }

/**
 * Vibeing Together: sends a whole song to ONE ear only.
 *
 * The song is first folded to mono, (L + R) / 2, so nothing that was panned to the other side is lost, and that mono
 * signal is written to the chosen channel while the opposite channel is exact digital silence. Output is always
 * 16-bit stereo, so a mono source also ends up in one ear. Because the silence is written into the PCM itself, the
 * separation does not depend on any Android mixer setting; it only depends on the output device keeping left and right
 * apart (see [VibeingHeadsetChecker]).
 *
 * Only 16-bit PCM with one or two channels is accepted. Anything else throws [AudioProcessor.UnhandledAudioFormatException]
 * instead of silently mixing both songs into both ears.
 */
@UnstableApi
class EarLockProcessor(private val ear: Ear) : BaseAudioProcessor() {
  private var inChannels = 2

  override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
    if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
      throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
    }
    inChannels = inputAudioFormat.channelCount
    return AudioProcessor.AudioFormat(inputAudioFormat.sampleRate, 2, C.ENCODING_PCM_16BIT)
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val frames = inputBuffer.remaining() / (2 * inChannels)
    if (frames == 0) {
      inputBuffer.position(inputBuffer.limit())
      return
    }
    val out = replaceOutputBuffer(frames * 4)
    val left = ear == Ear.LEFT
    repeat(frames) {
      val mid =
        if (inChannels == 2) (inputBuffer.getShort().toInt() + inputBuffer.getShort().toInt()) shr 1
        else inputBuffer.getShort().toInt()
      val s = mid.toShort()
      if (left) {
        out.putShort(s)
        out.putShort(0)
      } else {
        out.putShort(0)
        out.putShort(s)
      }
    }
    out.flip()
  }
}
