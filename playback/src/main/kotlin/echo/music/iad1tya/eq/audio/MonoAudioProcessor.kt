package echo.music.iad1tya.eq.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Mono audio: downmixes stereo to one signal, (L + R) / 2, sent to both ears. Useful with one earbud,
 * for hearing differences, or old mono-mixed recordings.
 *
 * Written for Pattukal (Echo Music has no channel-downmix feature to port). The switch is eased in
 * and out over ~20 ms so toggling it mid-song never clicks. Only 16-bit PCM with two channels is
 * touched; any other format leaves the processor inactive, so it can never break playback.
 * No allocation in [queueInput] beyond growing the output buffer.
 */
@UnstableApi
class MonoAudioProcessor : AudioProcessor {

  @Volatile var enabled: Boolean = false

  /** 0 = untouched stereo, 1 = fully mono. Moves towards the target a little each frame. */
  private var mix = 0f
  private var step = 1f / 882f

  private var channelCount = 0
  private var active = false
  private var outputBuffer: ByteBuffer = EMPTY_BUFFER
  private var inputEnded = false

  override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
    channelCount = inputAudioFormat.channelCount
    active = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && channelCount == 2
    step = 1f / (0.02f * inputAudioFormat.sampleRate.coerceAtLeast(8000))
    return inputAudioFormat
  }

  override fun isActive(): Boolean = active

  override fun queueInput(inputBuffer: ByteBuffer) {
    val size = inputBuffer.remaining()
    if (size == 0) return
    if (outputBuffer.capacity() < size) {
      outputBuffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
    } else {
      outputBuffer.clear()
    }

    val target = if (enabled) 1f else 0f
    if (mix == target) {
      if (target == 0f) {
        // Off and settled: copy through untouched.
        outputBuffer.put(inputBuffer)
      } else {
        while (inputBuffer.remaining() >= 4) {
          val mid = ((inputBuffer.getShort().toInt() + inputBuffer.getShort().toInt()) shr 1).toShort()
          outputBuffer.putShort(mid)
          outputBuffer.putShort(mid)
        }
      }
    } else {
      // Easing between stereo and mono.
      while (inputBuffer.remaining() >= 4) {
        val left = inputBuffer.getShort().toInt()
        val right = inputBuffer.getShort().toInt()
        mix = if (mix < target) minOf(mix + step, target) else maxOf(mix - step, target)
        val mid = (left + right) * 0.5f
        outputBuffer.putShort((left + (mid - left) * mix).toInt().toShort())
        outputBuffer.putShort((right + (mid - right) * mix).toInt().toShort())
      }
    }
    // Any trailing partial frame is passed through so no audio is dropped.
    if (inputBuffer.hasRemaining()) outputBuffer.put(inputBuffer)
    outputBuffer.flip()
  }

  override fun getOutput(): ByteBuffer {
    val buffer = outputBuffer
    outputBuffer = EMPTY_BUFFER
    return buffer
  }

  override fun isEnded(): Boolean = inputEnded && outputBuffer.remaining() == 0

  @Deprecated("Deprecated in Java")
  override fun flush() {
    outputBuffer = EMPTY_BUFFER
    inputEnded = false
    mix = if (enabled) 1f else 0f
  }

  override fun reset() {
    @Suppress("DEPRECATION") flush()
    channelCount = 0
    active = false
  }

  override fun queueEndOfStream() {
    inputEnded = true
  }

  private companion object {
    val EMPTY_BUFFER: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
  }
}
