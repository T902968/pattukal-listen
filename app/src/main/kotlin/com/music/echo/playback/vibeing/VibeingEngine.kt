package echo.music.iad1tya.playback.vibeing

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import com.music.innertube.models.SongItem
import echo.music.iad1tya.extensions.toMediaItem
import timber.log.Timber

/** Everything the Vibeing screen shows for one ear. Plain Compose state, written only on the main thread. */
class EarState(val ear: Ear) {
  val queue = mutableStateListOf<SongItem>()
  var index by mutableIntStateOf(-1)
  var isPlaying by mutableStateOf(false)
  var isBuffering by mutableStateOf(false)
  var volume by mutableFloatStateOf(1f)
  var error by mutableStateOf<String?>(null)
  val current: SongItem?
    get() = queue.getOrNull(index)
}

/**
 * Two independent ExoPlayers, one per ear. Each has its own queue, position, volume and error state and its own audio
 * sink ending in an [EarLockProcessor], so player 1 is written only into the left channel and player 2 only into the
 * right channel of the PCM that reaches Android. Android then mixes the two 16-bit stereo streams into one stereo output
 * for the headset, which cannot bleed one song into the other ear because each stream holds digital silence on the
 * other side.
 *
 * Audio focus is handled once for the pair (ExoPlayer's own focus handling is switched off, otherwise the second player
 * would take focus from the first and pause it). Loss of focus or of the headset pauses both players.
 *
 * Must be created and used on the main thread. Call [release] when leaving the feature.
 */
@UnstableApi
class VibeingEngine(context: Context, dataSourceFactory: DataSource.Factory) {
  private val appContext = context.applicationContext
  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  val headset = VibeingHeadsetChecker(appContext)

  val left = EarState(Ear.LEFT)
  val right = EarState(Ear.RIGHT)

  private val leftPlayer = buildPlayer(Ear.LEFT, left, dataSourceFactory)
  private val rightPlayer = buildPlayer(Ear.RIGHT, right, dataSourceFactory)
  private var focusRequest: AudioFocusRequest? = null
  private var released = false

  private fun state(ear: Ear) = if (ear == Ear.LEFT) left else right

  private fun player(ear: Ear) = if (ear == Ear.LEFT) leftPlayer else rightPlayer

  private fun buildPlayer(ear: Ear, state: EarState, dataSourceFactory: DataSource.Factory): ExoPlayer {
    val renderers =
      object : DefaultRenderersFactory(appContext) {
        override fun buildAudioSink(
          context: Context,
          enableFloatOutput: Boolean,
          enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink =
          DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(false)
            .setEnableAudioTrackPlaybackParams(false)
            .setAudioProcessors(arrayOf(EarLockProcessor(ear)))
            .build()
      }
    val player =
      ExoPlayer.Builder(appContext, renderers)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, DefaultExtractorsFactory()))
        .setAudioAttributes(
          AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
          false, // focus is handled by the engine
        )
        .setHandleAudioBecomingNoisy(true)
        .build()
    player.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          state.isPlaying = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          state.isBuffering = playbackState == Player.STATE_BUFFERING
          if (playbackState == Player.STATE_ENDED) state.isPlaying = false
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          state.index = player.currentMediaItemIndex
          state.error = null
        }

        override fun onPlayerError(error: PlaybackException) {
          Timber.w(error, "Vibeing %s ear failed", ear)
          state.error = "This song could not be played"
          // Skip on so one bad stream does not silence the ear.
          if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.prepare()
            player.play()
          }
        }
      }
    )
    return player
  }

  /** Replaces this ear's queue with [song] and plays it. The other ear is untouched. */
  fun playNow(ear: Ear, song: SongItem) {
    if (released) return
    val s = state(ear)
    s.queue.clear()
    s.queue.add(song)
    s.index = 0
    s.error = null
    val p = player(ear)
    p.setMediaItems(listOf(song.toMediaItem()), 0, 0L)
    p.prepare()
    play(ear)
  }

  /** Adds [song] to the end of this ear's own queue (starts it if the ear is idle). */
  fun enqueue(ear: Ear, song: SongItem) {
    if (released) return
    val s = state(ear)
    if (s.queue.any { it.id == song.id }) return
    if (s.queue.isEmpty()) {
      playNow(ear, song)
      return
    }
    s.queue.add(song)
    val p = player(ear)
    p.addMediaItem(song.toMediaItem())
    if (p.playbackState == Player.STATE_ENDED) {
      p.seekToNextMediaItem()
      play(ear)
    }
  }

  fun play(ear: Ear) {
    if (released || state(ear).queue.isEmpty()) return
    requestFocus()
    val p = player(ear)
    if (p.playbackState == Player.STATE_IDLE) p.prepare()
    p.play()
  }

  fun pause(ear: Ear) = player(ear).pause()

  fun togglePlay(ear: Ear) {
    if (player(ear).playWhenReady && player(ear).playbackState != Player.STATE_ENDED) pause(ear) else play(ear)
  }

  fun next(ear: Ear) {
    val p = player(ear)
    if (p.hasNextMediaItem()) {
      p.seekToNextMediaItem()
      play(ear)
    }
  }

  fun previous(ear: Ear) {
    val p = player(ear)
    // Past three seconds, previous restarts the song like every music player.
    if (p.currentPosition > 3000 || !p.hasPreviousMediaItem()) p.seekTo(0) else p.seekToPreviousMediaItem()
    play(ear)
  }

  fun playQueueIndex(ear: Ear, index: Int) {
    val p = player(ear)
    if (index in 0 until p.mediaItemCount) {
      p.seekTo(index, 0L)
      play(ear)
    }
  }

  fun seekTo(ear: Ear, positionMs: Long) = player(ear).seekTo(positionMs.coerceAtLeast(0L))

  fun setVolume(ear: Ear, volume: Float) {
    val v = volume.coerceIn(0f, 1f)
    state(ear).volume = v
    player(ear).volume = v
  }

  fun positionMs(ear: Ear): Long = player(ear).currentPosition

  fun durationMs(ear: Ear): Long = player(ear).duration.takeIf { it != C.TIME_UNSET } ?: 0L

  fun bufferedMs(ear: Ear): Long = player(ear).bufferedPosition

  fun pauseAll() {
    leftPlayer.pause()
    rightPlayer.pause()
  }

  private fun requestFocus() {
    if (focusRequest != null) return
    val request =
      AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
          PlatformAudioAttributes.Builder()
            .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
            .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        )
        .setOnAudioFocusChangeListener { change ->
          when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
              pauseAll()
              if (change == AudioManager.AUDIOFOCUS_LOSS) focusRequest = null
            }
          }
        }
        .build()
    if (audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) focusRequest = request
  }

  fun release() {
    if (released) return
    released = true
    headset.release()
    focusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
    focusRequest = null
    leftPlayer.release()
    rightPlayer.release()
  }
}
