package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AudioNormalizationKey
import echo.music.iad1tya.constants.AudioOffload
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.AudioQualityKey
import echo.music.iad1tya.constants.AudioQualityMobileKey
import echo.music.iad1tya.constants.AutoDownloadOnLikeKey
import echo.music.iad1tya.constants.AutoLoadMoreKey
import echo.music.iad1tya.constants.AutoSkipNextOnErrorKey
import echo.music.iad1tya.constants.AutomixCrossfadeKey
import echo.music.iad1tya.constants.AutomixDebugOverlayKey
import echo.music.iad1tya.constants.CrossfadeDurationKey
import echo.music.iad1tya.constants.CrossfadeEnabledKey
import echo.music.iad1tya.constants.CrossfadeGaplessKey
import echo.music.iad1tya.constants.DisableLoadMoreWhenRepeatAllKey
import echo.music.iad1tya.constants.DownloadOnWifiOnlyKey
import echo.music.iad1tya.constants.DownloadWithMetadataKey
import echo.music.iad1tya.constants.EnableBitPerfectUsbDacKey
import echo.music.iad1tya.constants.VarispeedKey
import echo.music.iad1tya.constants.EnableExportAsMp3Key
import echo.music.iad1tya.constants.EnableGoogleCastKey
import echo.music.iad1tya.constants.UsbDacVolumeModeKey
import echo.music.iad1tya.constants.HistoryDuration
import echo.music.iad1tya.constants.KeepScreenOn
import echo.music.iad1tya.constants.PauseOnMute
import echo.music.iad1tya.constants.PersistentQueueKey
import echo.music.iad1tya.constants.PersistentShuffleAcrossQueuesKey
import echo.music.iad1tya.constants.PreloadLyricsEnabledKey
import echo.music.iad1tya.constants.PreloadNextSongEnabledKey
import echo.music.iad1tya.constants.PreloadNextSongLimitKey
import echo.music.iad1tya.constants.PreventDuplicateTracksInQueueKey
import echo.music.iad1tya.constants.RememberShuffleAndRepeatKey
import echo.music.iad1tya.constants.ResumeOnBluetoothConnectKey
import echo.music.iad1tya.constants.SeekExtraSeconds
import echo.music.iad1tya.constants.ShufflePlaylistFirstKey
import echo.music.iad1tya.constants.SimilarContent
import echo.music.iad1tya.constants.SkipSilenceInstantKey
import echo.music.iad1tya.constants.SkipSilenceKey
import echo.music.iad1tya.constants.StopMusicOnTaskClearKey
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.EnumDialog
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null
) {
  val scrollState = androidx.compose.foundation.rememberScrollState()

  val (audioQuality, onAudioQualityChange) =
    rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.OPUS)
  val (audioQualityMobile, onAudioQualityMobileChange) =
    rememberEnumPreference(AudioQualityMobileKey, defaultValue = AudioQuality.OPUS)

  val (crossfadeEnabled, onCrossfadeEnabledChange) =
    rememberPreference(CrossfadeEnabledKey, defaultValue = false)
  val (vibeingEnabled, onVibeingEnabledChange) =
    rememberPreference(echo.music.iad1tya.constants.VibeingEnabledKey, defaultValue = true)
  val (crossfadeDuration, onCrossfadeDurationChange) =
    rememberPreference(CrossfadeDurationKey, defaultValue = 5f)
  val (automixCrossfade, onAutomixCrossfadeChange) =
    rememberPreference(AutomixCrossfadeKey, defaultValue = false)
  val (automixDebugOverlay, onAutomixDebugOverlayChange) =
    rememberPreference(AutomixDebugOverlayKey, defaultValue = false)
  val (crossfadeGapless, onCrossfadeGaplessChange) =
    rememberPreference(CrossfadeGaplessKey, defaultValue = true)
  val (persistentQueue, onPersistentQueueChange) =
    rememberPreference(PersistentQueueKey, defaultValue = true)
  val (skipSilence, onSkipSilenceChange) = rememberPreference(SkipSilenceKey, defaultValue = false)
  val (skipSilenceInstant, onSkipSilenceInstantChange) =
    rememberPreference(SkipSilenceInstantKey, defaultValue = false)
  val (audioNormalization, onAudioNormalizationChange) =
    rememberPreference(AudioNormalizationKey, defaultValue = true)
  val (audioLoudnessPreset, onAudioLoudnessPresetChange) =
    rememberEnumPreference(
      echo.music.iad1tya.constants.AudioLoudnessPresetKey,
      defaultValue = echo.music.iad1tya.constants.AudioLoudnessPreset.NORMAL
    )
  var showLoudnessPresetDialog by remember { mutableStateOf(false) }

  val spatialNew = echo.music.iad1tya.ui.component.rememberNewFeature(echo.music.iad1tya.ui.component.NewFeatures.SPATIAL_AUDIO)
  val monoNew = echo.music.iad1tya.ui.component.rememberNewFeature(echo.music.iad1tya.ui.component.NewFeatures.MONO_AUDIO)
  val playerAudioNew = echo.music.iad1tya.ui.component.rememberNewFeature(echo.music.iad1tya.ui.component.NewFeatures.PLAYER_AUDIO)
  val (monoAudio, onMonoAudioChange) =
    rememberPreference(echo.music.iad1tya.constants.MonoAudioKey, defaultValue = false)
  // Opening Player & Audio retires the dot on its Settings entry.
  androidx.compose.runtime.LaunchedEffect(Unit) { playerAudioNew.markSeen() }
  val (spatialAudio, onSpatialAudioChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialAudioKey, defaultValue = false)
  val (spatialWidth, onSpatialWidthChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialWidthKey, defaultValue = 1.4f)
  val (spatialRotation, onSpatialRotationChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialRotationEnabledKey, defaultValue = false)
  val (rotationSpeed, onRotationSpeedChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialRotationSpeedKey, defaultValue = 0.14f)
  val (rotationDepth, onRotationDepthChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialRotationDepthKey, defaultValue = 0.75f)
  val (reverbPresetName, onReverbPresetChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialReverbPresetKey, defaultValue = "OFF")
  val (reverbRoom, onReverbRoomChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialReverbRoomKey, defaultValue = -1f)
  val (reverbWet, onReverbWetChange) =
    rememberPreference(echo.music.iad1tya.constants.SpatialReverbWetKey, defaultValue = -1f)
  val reverbPreset =
    echo.music.iad1tya.eq.audio.ReverbPreset.entries.firstOrNull { it.name == reverbPresetName }
      ?: echo.music.iad1tya.eq.audio.ReverbPreset.OFF

  val (audioOffload, onAudioOffloadChange) =
    rememberPreference(key = AudioOffload, defaultValue = false)

  val (floatOutput, onFloatOutputChange) =
    rememberPreference(key = echo.music.iad1tya.constants.FloatOutputKey, defaultValue = false)
  val outputInfo by echo.music.iad1tya.playback.AudioOutputInfo.text.collectAsState()

  val (enableBitPerfectUsbDac, onEnableBitPerfectUsbDacChange) =
    rememberPreference(key = EnableBitPerfectUsbDacKey, defaultValue = false)
  val (varispeedMode, onVarispeedModeChange) = rememberPreference(key = VarispeedKey, defaultValue = false)

  val (usbDacVolumeMode, onUsbDacVolumeModeChange) =
    rememberPreference(key = UsbDacVolumeModeKey, defaultValue = "PURE_BIT_PERFECT")

  val (preloadNextSongEnabled, onPreloadNextSongEnabledChange) =
    rememberPreference(key = PreloadNextSongEnabledKey, defaultValue = true)

  val (preloadNextSongLimit, onPreloadNextSongLimitChange) =
    rememberPreference(key = PreloadNextSongLimitKey, defaultValue = 10)

  val (preloadLyricsEnabled, onPreloadLyricsEnabledChange) =
    rememberPreference(key = PreloadLyricsEnabledKey, defaultValue = true)

  val (dataSaverEnabled, onDataSaverEnabledChange) =
    rememberPreference(key = echo.music.iad1tya.constants.DataSaverEnabledKey, defaultValue = false)

  val (enableExportAsMp3, onEnableExportAsMp3Change) =
    rememberPreference(key = EnableExportAsMp3Key, defaultValue = false)

  val context = androidx.compose.ui.platform.LocalContext.current

  val (enableGoogleCast, onEnableGoogleCastChange) =
    rememberPreference(key = EnableGoogleCastKey, defaultValue = true)

  val (seekExtraSeconds, onSeekExtraSeconds) =
    rememberPreference(SeekExtraSeconds, defaultValue = false)

  val (autoLoadMore, onAutoLoadMoreChange) =
    rememberPreference(AutoLoadMoreKey, defaultValue = true)
  val (disableLoadMoreWhenRepeatAll, onDisableLoadMoreWhenRepeatAllChange) =
    rememberPreference(DisableLoadMoreWhenRepeatAllKey, defaultValue = false)
  val (autoDownloadOnLike, onAutoDownloadOnLikeChange) =
    rememberPreference(AutoDownloadOnLikeKey, defaultValue = false)
  val (downloadOnWifiOnly, onDownloadOnWifiOnlyChange) =
    rememberPreference(DownloadOnWifiOnlyKey, defaultValue = false)
  val (downloadWithMetadata, onDownloadWithMetadataChange) =
    rememberPreference(DownloadWithMetadataKey, defaultValue = true)
  val (similarContentEnabled, similarContentEnabledChange) =
    rememberPreference(key = SimilarContent, defaultValue = true)
  val (autoSkipNextOnError, onAutoSkipNextOnErrorChange) =
    rememberPreference(AutoSkipNextOnErrorKey, defaultValue = false)
  val (persistentShuffleAcrossQueues, onPersistentShuffleAcrossQueuesChange) =
    rememberPreference(PersistentShuffleAcrossQueuesKey, defaultValue = false)
  val (rememberShuffleAndRepeat, onRememberShuffleAndRepeatChange) =
    rememberPreference(RememberShuffleAndRepeatKey, defaultValue = true)
  val (shufflePlaylistFirst, onShufflePlaylistFirstChange) =
    rememberPreference(ShufflePlaylistFirstKey, defaultValue = false)
  val (preventDuplicateTracksInQueue, onPreventDuplicateTracksInQueueChange) =
    rememberPreference(PreventDuplicateTracksInQueueKey, defaultValue = false)
  val (stopMusicOnTaskClear, onStopMusicOnTaskClearChange) =
    rememberPreference(StopMusicOnTaskClearKey, defaultValue = true)
  val (pauseOnMute, onPauseOnMuteChange) = rememberPreference(PauseOnMute, defaultValue = false)
  val (resumeOnBluetoothConnect, onResumeOnBluetoothConnectChange) =
    rememberPreference(ResumeOnBluetoothConnectKey, defaultValue = false)
  val (keepScreenOn, onKeepScreenOnChange) = rememberPreference(KeepScreenOn, defaultValue = false)
  val (historyDuration, onHistoryDurationChange) =
    rememberPreference(HistoryDuration, defaultValue = 1f)

  var showAudioQualityDialog by remember { mutableStateOf(false) }
  var showAudioQualityMobileDialog by remember { mutableStateOf(false) }
  var showDownloadQualityDialog by remember { mutableStateOf(false) }
  var showPlaybackEngineDialog by remember { mutableStateOf(false) }

  val (playbackEngine, onPlaybackEngineChange) =
    rememberEnumPreference(
      echo.music.iad1tya.constants.PlaybackEngineKey,
      defaultValue = echo.music.iad1tya.constants.PlaybackEngine.AUTO
    )

  val (downloadQuality, onDownloadQualityChange) =
    rememberEnumPreference(
      echo.music.iad1tya.constants.DownloadQualityKey,
      defaultValue = echo.music.iad1tya.constants.DownloadQuality.YOUTUBE
    )

  if (showAudioQualityDialog) {
    EnumDialog(
      onDismiss = { showAudioQualityDialog = false },
      onSelect = { onAudioQualityChange(it); showAudioQualityDialog = false },
      title = "Wi-Fi audio quality",
      current = audioQuality,
      values = AudioQuality.selectableValues,
      valueText = { it.label },
      valueDescription = { "${it.detail} · ${it.mbPerHour}" }
    )
  }
  if (showAudioQualityMobileDialog) {
    EnumDialog(
      onDismiss = { showAudioQualityMobileDialog = false },
      onSelect = { onAudioQualityMobileChange(it); showAudioQualityMobileDialog = false },
      title = "Mobile data audio quality",
      current = audioQualityMobile,
      values = AudioQuality.selectableValues,
      valueText = { it.label },
      valueDescription = { "${it.detail} · ${it.mbPerHour}" }
    )
  }
  if (showDownloadQualityDialog) {
    EnumDialog(
      onDismiss = { showDownloadQualityDialog = false },
      onSelect = {
        onDownloadQualityChange(it)
        showDownloadQualityDialog = false
      },
      title = stringResource(R.string.download_quality_title),
      current = downloadQuality,
      values = listOf(echo.music.iad1tya.constants.DownloadQuality.YOUTUBE),
      valueText = {
        when (it) {
          echo.music.iad1tya.constants.DownloadQuality.YOUTUBE -> "YouTube Music (AAC/Default)"
          else -> ""
        }
      }
    )
  }

  if (showLoudnessPresetDialog) {
    EnumDialog(
      onDismiss = { showLoudnessPresetDialog = false },
      onSelect = {
        onAudioLoudnessPresetChange(it)
        showLoudnessPresetDialog = false
      },
      title = stringResource(R.string.audio_loudness_preset),
      current = audioLoudnessPreset,
      values =
        listOf(
          echo.music.iad1tya.constants.AudioLoudnessPreset.QUIET,
          echo.music.iad1tya.constants.AudioLoudnessPreset.NORMAL,
          echo.music.iad1tya.constants.AudioLoudnessPreset.LOUD,
          echo.music.iad1tya.constants.AudioLoudnessPreset.AGGRESSIVE
        ),
      valueText = {
        when (it) {
          echo.music.iad1tya.constants.AudioLoudnessPreset.QUIET ->
            stringResource(R.string.loudness_preset_quiet)
          echo.music.iad1tya.constants.AudioLoudnessPreset.NORMAL ->
            stringResource(R.string.loudness_preset_normal)
          echo.music.iad1tya.constants.AudioLoudnessPreset.LOUD ->
            stringResource(R.string.loudness_preset_loud)
          echo.music.iad1tya.constants.AudioLoudnessPreset.AGGRESSIVE ->
            stringResource(R.string.loudness_preset_aggressive)
        }
      }
    )
  }

  if (showPlaybackEngineDialog) {
    EnumDialog(
      onDismiss = { showPlaybackEngineDialog = false },
      onSelect = {
        onPlaybackEngineChange(it)
        echo.music.iad1tya.utils.YTPlayerUtils.playbackEngine = it
        showPlaybackEngineDialog = false
      },
      title = "Playback Engine",
      current = playbackEngine,
      values =
        listOf(
          echo.music.iad1tya.constants.PlaybackEngine.POTOKEN,
          echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE,
          echo.music.iad1tya.constants.PlaybackEngine.AUTO
        ),
      valueText = {
        when (it) {
          echo.music.iad1tya.constants.PlaybackEngine.POTOKEN -> "eXtended InnerTube"
          echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE -> "BravePipe (NewPipe)"
          echo.music.iad1tya.constants.PlaybackEngine.AUTO -> "Auto (Try Both)"
        }
      },
      valueDescription = {
        when (it) {
          echo.music.iad1tya.constants.PlaybackEngine.POTOKEN ->
            "Uses WebView PoToken + CipherDeobfuscator. Most reliable and future-proof."
          echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE ->
            "Uses NewPipe extractor for stream resolution. Lightweight but may break with YouTube updates."
          echo.music.iad1tya.constants.PlaybackEngine.AUTO ->
            "Tries PoToken first, falls back to BravePipe if it fails."
        }
      }
    )
  }

  Column(
    Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
      )
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp)
  ) {
    var showCrossfadeBetaDialog by remember { mutableStateOf(false) }

    if (showCrossfadeBetaDialog) {
      DefaultDialog(
        onDismiss = { showCrossfadeBetaDialog = false },
        title = { Text(stringResource(R.string.crossfade_beta_title)) },
        buttons = {
          TextButton(onClick = { showCrossfadeBetaDialog = false }) {
            Text(stringResource(R.string.cancel))
          }
          TextButton(
            onClick = {
              showCrossfadeBetaDialog = false
              onCrossfadeEnabledChange(true)
            }
          ) {
            Text(stringResource(R.string.enable))
          }
        }
      ) {
        Text(stringResource(R.string.crossfade_beta_message))
      }
    }

    Spacer(
      Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top))
    )

    Spacer(modifier = Modifier.height(16.dp))

    Material3SettingsGroup(
      scrollState = scrollState,
      title = "Data Saver",
      items =
        buildList {
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == "Data Saver Mode (Beta)"),
              icon = painterResource(R.drawable.offline),
              title = { Text("Data Saver Mode (Beta)") },
              description = {
                Text(
                  "Disable lyrics, videos, preloading, background syncs, and force Opus audio to save data."
                )
              },
              trailingContent = {
                Switch(
                  checked = dataSaverEnabled,
                  onCheckedChange = onDataSaverEnabledChange,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (dataSaverEnabled) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onDataSaverEnabledChange(!dataSaverEnabled) }
            )
          )
        }
    )

    Spacer(modifier = Modifier.height(16.dp))

    Material3SettingsGroup(
      scrollState = scrollState,
      title = stringResource(R.string.player),
      items =
        buildList {
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("Vibeing Together") },
              description = { Text("Show it in the player menu. Turning it off also ends an active session.") },
              trailingContent = {
                Switch(
                  checked = vibeingEnabled,
                  onCheckedChange = {
                    onVibeingEnabledChange(it)
                    if (!it) echo.music.iad1tya.playback.vibeing.VibeingSession.exit()
                  }
                )
              },
              onClick = {
                onVibeingEnabledChange(!vibeingEnabled)
                if (vibeingEnabled) echo.music.iad1tya.playback.vibeing.VibeingSession.exit()
              }
            )
          )
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.audio_quality)),
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("Wi-Fi audio quality") },
              description = { Text("${audioQuality.label} · ${audioQuality.mbPerHour}") },
              onClick = { showAudioQualityDialog = true }
            )
          )
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("Mobile data audio quality") },
              description = { Text("${audioQualityMobile.label} · ${audioQualityMobile.mbPerHour}") },
              onClick = { showAudioQualityMobileDialog = true }
            )
          )
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.download_quality_title)),
              icon = painterResource(R.drawable.download),
              title = { Text(stringResource(R.string.download_quality_title)) },
              description = {
                Text(
                  when (downloadQuality) {
                    echo.music.iad1tya.constants.DownloadQuality.YOUTUBE ->
                      "YouTube Music (AAC/Default)"
                    else -> "YouTube Music (AAC/Default)"
                  }
                )
              },
              onClick = { showDownloadQualityDialog = true }
            )
          )

          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == "Download with metadata"),
              icon = painterResource(R.drawable.download),
              title = { Text("Download with metadata") },
              description = { Text("Downloads lyrics when downloading a song") },
              trailingContent = {
                Switch(
                  checked = downloadWithMetadata,
                  onCheckedChange = onDownloadWithMetadataChange,
                  thumbContent = {
                    if (downloadWithMetadata) {
                      Icon(
                        painter = painterResource(id = R.drawable.check),
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                      )
                    } else {
                      Icon(
                        painter = painterResource(id = R.drawable.close),
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                      )
                    }
                  }
                )
              },
              onClick = { onDownloadWithMetadataChange(!downloadWithMetadata) }
            )
          )

          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.download_on_wifi_only)),
              icon = painterResource(R.drawable.download),
              title = { Text(stringResource(R.string.download_on_wifi_only)) },
              description = { Text(stringResource(R.string.download_on_wifi_only_desc)) },
              trailingContent = {
                Switch(
                  checked = downloadOnWifiOnly,
                  onCheckedChange = onDownloadOnWifiOnlyChange,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (downloadOnWifiOnly) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onDownloadOnWifiOnlyChange(!downloadOnWifiOnly) }
            )
          )

          add(
            Material3SettingsItem(
              isHighlighted = false,
              icon = painterResource(R.drawable.tune),
              title = { Text("Playback Engine") },
              description = {
                Text(
                  when (playbackEngine) {
                    echo.music.iad1tya.constants.PlaybackEngine.POTOKEN -> "eXtended InnerTube"
                    echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE -> "BravePipe (NewPipe)"
                    echo.music.iad1tya.constants.PlaybackEngine.AUTO -> "Auto (Try Both)"
                  }
                )
              },
              onClick = { showPlaybackEngineDialog = true }
            )
          )

          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.crossfade)),
              icon = painterResource(R.drawable.linear_scale),
              title = { Text(stringResource(R.string.crossfade)) },
              description = { Text(stringResource(R.string.crossfade_desc)) },
              trailingContent = {
                Switch(
                  checked = crossfadeEnabled,
                  onCheckedChange = {
                    if (!crossfadeEnabled) {
                      showCrossfadeBetaDialog = true
                    } else {
                      onCrossfadeEnabledChange(false)
                      onAutomixCrossfadeChange(false)
                    }
                  },
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (crossfadeEnabled) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = {
                if (!crossfadeEnabled) {
                  showCrossfadeBetaDialog = true
                } else {
                  onCrossfadeEnabledChange(false)
                  onAutomixCrossfadeChange(false)
                }
              }
            )
          )
          if (crossfadeEnabled) {
            add(
              Material3SettingsItem(
                isHighlighted = (highlightKey == stringResource(R.string.crossfade_duration)),
                icon = painterResource(R.drawable.timer),
                title = { Text(stringResource(R.string.crossfade_duration)) },
                description = {
                  Column {
                    Text(
                      pluralStringResource(
                        R.plurals.seconds,
                        crossfadeDuration.toInt(),
                        crossfadeDuration.toInt()
                      )
                    )
                    Slider(
                      value = crossfadeDuration,
                      onValueChange = onCrossfadeDurationChange,
                      valueRange = 1f..15f,
                      steps = 14
                    )
                  }
                }
              )
            )
            add(
              Material3SettingsItem(
                isHighlighted = (highlightKey == stringResource(R.string.crossfade_gapless)),
                icon = painterResource(R.drawable.album),
                title = { Text(stringResource(R.string.crossfade_gapless)) },
                description = { Text(stringResource(R.string.crossfade_gapless_desc)) },
                trailingContent = {
                  Switch(
                    checked = crossfadeGapless,
                    onCheckedChange = onCrossfadeGaplessChange,
                    thumbContent = {
                      Icon(
                        painter =
                          painterResource(
                            id = if (crossfadeGapless) R.drawable.check else R.drawable.close
                          ),
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                      )
                    }
                  )
                },
                onClick = { onCrossfadeGaplessChange(!crossfadeGapless) }
              )
            )
          }

          add(
            Material3SettingsItem(
              isHighlighted = highlightKey == stringResource(R.string.automix),
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text(stringResource(R.string.automix)) },
              description = { Text(stringResource(R.string.automix_desc)) },
              trailingContent = {
                Switch(
                  checked = automixCrossfade,
                  onCheckedChange = {
                    onAutomixCrossfadeChange(it)
                    if (it) {
                      onCrossfadeEnabledChange(true)
                    } else {
                      onCrossfadeEnabledChange(false)
                    }
                  },
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (automixCrossfade) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = {
                val newValue = !automixCrossfade
                onAutomixCrossfadeChange(newValue)
                if (newValue) {
                  onCrossfadeEnabledChange(true)
                } else {
                  onCrossfadeEnabledChange(false)
                }
              }
            )
          )
          if (automixCrossfade) {
            add(
              Material3SettingsItem(
                isHighlighted = highlightKey == stringResource(R.string.automix_debug),
                icon = painterResource(R.drawable.bug_report),
                title = { Text(stringResource(R.string.automix_debug)) },
                description = { Text(stringResource(R.string.automix_debug_desc)) },
                trailingContent = {
                  Switch(
                    checked = automixDebugOverlay,
                    onCheckedChange = onAutomixDebugOverlayChange,
                    thumbContent = {
                      Icon(
                        painter =
                          painterResource(
                            id = if (automixDebugOverlay) R.drawable.check else R.drawable.close
                          ),
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                      )
                    }
                  )
                },
                onClick = { onAutomixDebugOverlayChange(!automixDebugOverlay) }
              )
            )
          }

          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == "Pattukal Flex Speed 🎚️"),
              icon = painterResource(R.drawable.speed),
              title = { Text("Pattukal Flex Speed 🎚️") },
              description = { Text("Link pitch to playback speed in the player controls") },
              trailingContent = {
                Switch(
                  checked = varispeedMode,
                  onCheckedChange = onVarispeedModeChange,
                  thumbContent = {
                    Icon(
                      painter = painterResource(id = if (varispeedMode) R.drawable.check else R.drawable.close),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onVarispeedModeChange(!varispeedMode) }
            )
          )

          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == "Pattukal Hi-Fi Output 🎧"),
              icon = painterResource(R.drawable.volume_up),
              title = { Text("Pattukal Hi-Fi Output 🎧") },
              description = { Text("Bit-perfect UAC1/UAC2 output where supported by your USB DAC") },
              trailingContent = {
                Switch(
                  checked = enableBitPerfectUsbDac,
                  onCheckedChange = onEnableBitPerfectUsbDacChange,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (enableBitPerfectUsbDac) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onEnableBitPerfectUsbDacChange(!enableBitPerfectUsbDac) }
            )
          )

          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.history_duration)),
              icon = painterResource(R.drawable.history),
              title = { Text(stringResource(R.string.history_duration)) },
              description = {
                Slider(
                  value = historyDuration,
                  onValueChange = { onHistoryDurationChange(it.roundToInt().toFloat()) },
                  valueRange = 1f..100f,
                  steps = 9
                )
              },
              trailingContent = { Text(text = historyDuration.roundToInt().toString()) }
            )
          )
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.skip_silence)),
              icon = painterResource(R.drawable.fast_forward),
              title = { Text(stringResource(R.string.skip_silence)) },
              description = { Text(stringResource(R.string.skip_silence_desc)) },
              trailingContent = {
                Switch(
                  checked = skipSilence,
                  onCheckedChange = onSkipSilenceChange,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (skipSilence) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onSkipSilenceChange(!skipSilence) }
            )
          )
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.skip_silence_instant)),
              icon = painterResource(R.drawable.skip_next),
              title = { Text(stringResource(R.string.skip_silence_instant)) },
              description = { Text(stringResource(R.string.skip_silence_instant_desc)) },
              trailingContent = {
                Switch(
                  checked = skipSilenceInstant,
                  onCheckedChange = { onSkipSilenceInstantChange(it) },
                  enabled = skipSilence,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (skipSilenceInstant) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { if (skipSilence) onSkipSilenceInstantChange(!skipSilenceInstant) }
            )
          )
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.audio_normalization)),
              icon = painterResource(R.drawable.volume_up),
              title = { Text(stringResource(R.string.audio_normalization)) },
              description = { Text(stringResource(R.string.audio_normalization_desc)) },
              trailingContent = {
                Switch(
                  checked = audioNormalization,
                  onCheckedChange = onAudioNormalizationChange,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (audioNormalization) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onAudioNormalizationChange(!audioNormalization) }
            )
          )
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.audio_loudness_preset)),
              icon = painterResource(R.drawable.volume_up),
              title = { Text(stringResource(R.string.audio_loudness_preset)) },
              description = {
                Text(
                  when (audioLoudnessPreset) {
                    echo.music.iad1tya.constants.AudioLoudnessPreset.QUIET ->
                      stringResource(R.string.loudness_preset_quiet)
                    echo.music.iad1tya.constants.AudioLoudnessPreset.NORMAL ->
                      stringResource(R.string.loudness_preset_normal)
                    echo.music.iad1tya.constants.AudioLoudnessPreset.LOUD ->
                      stringResource(R.string.loudness_preset_loud)
                    echo.music.iad1tya.constants.AudioLoudnessPreset.AGGRESSIVE ->
                      stringResource(R.string.loudness_preset_aggressive)
                  }
                )
              },
              onClick = { showLoudnessPresetDialog = true }
            )
          )
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("Mono audio") },
              description = { Text("Mixes left and right into one signal for both ears. Useful with one earbud.") },
              showBadge = monoNew.isNew,
              trailingContent = {
                Switch(
                  checked = monoAudio,
                  onCheckedChange = {
                    onMonoAudioChange(it)
                    monoNew.markSeen()
                  },
                )
              },
              onClick = {
                onMonoAudioChange(!monoAudio)
                monoNew.markSeen()
              }
            )
          )
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.audio_offload)),
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text(stringResource(R.string.audio_offload)) },
              description = {
                Text(
                  if (crossfadeEnabled) stringResource(R.string.audio_offload_disabled_by_crossfade)
                  else stringResource(R.string.audio_offload_description)
                )
              },
              trailingContent = {
                Switch(
                  checked = if (crossfadeEnabled) false else audioOffload,
                  onCheckedChange = onAudioOffloadChange,
                  enabled = !crossfadeEnabled,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id =
                            if (!crossfadeEnabled && audioOffload) R.drawable.check
                            else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { if (!crossfadeEnabled) onAudioOffloadChange(!audioOffload) }
            )
          )

          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("32-bit float output") },
              description = {
                Text(
                  "Asks Android for float audio output where the device supports it. Off by default; " +
                    "it does not by itself make music sound better. Takes effect after restarting the app."
                )
              },
              trailingContent = {
                Switch(
                  checked = floatOutput,
                  onCheckedChange = onFloatOutputChange,
                  thumbContent = {
                    Icon(
                      painter = painterResource(id = if (floatOutput) R.drawable.check else R.drawable.close),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onFloatOutputChange(!floatOutput) }
            )
          )
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.info),
              title = { Text("Output info") },
              description = {
                Text(outputInfo ?: "Play a song to see what the audio output was opened with")
              },
              onClick = null
            )
          )

          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == "Preload Next Song"),
              icon = painterResource(R.drawable.skip_next),
              title = { Text("Preload Next Song") },
              description = { Text("Cache the next song for gapless playback") },
              trailingContent = {
                Switch(
                  checked = preloadNextSongEnabled,
                  onCheckedChange = onPreloadNextSongEnabledChange,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (preloadNextSongEnabled) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onPreloadNextSongEnabledChange(!preloadNextSongEnabled) }
            )
          )

          if (preloadNextSongEnabled) {
            add(
              Material3SettingsItem(
                isHighlighted = (highlightKey == "Preload Limit"),
                icon = painterResource(R.drawable.library_music),
                title = { Text("Preload Limit") },
                description = {
                  Slider(
                    value = preloadNextSongLimit.toFloat(),
                    onValueChange = { onPreloadNextSongLimitChange(it.roundToInt()) },
                    valueRange = 1f..10f,
                    steps = 9
                  )
                },
                trailingContent = { Text(text = preloadNextSongLimit.toString()) }
              )
            )

            add(
              Material3SettingsItem(
                isHighlighted = (highlightKey == "Preload Lyrics"),
                icon = painterResource(R.drawable.queue_music),
                title = { Text("Preload Lyrics") },
                description = { Text("Also cache lyrics for the preloaded songs") },
                trailingContent = {
                  Switch(
                    checked = preloadLyricsEnabled,
                    onCheckedChange = onPreloadLyricsEnabledChange,
                    thumbContent = {
                      Icon(
                        painter =
                          painterResource(
                            id = if (preloadLyricsEnabled) R.drawable.check else R.drawable.close
                          ),
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                      )
                    }
                  )
                },
                onClick = { onPreloadLyricsEnabledChange(!preloadLyricsEnabled) }
              )
            )
          }

          if (BuildConfig.CAST_AVAILABLE) {
            add(
              Material3SettingsItem(
                isHighlighted = (highlightKey == stringResource(R.string.google_cast)),
                icon = painterResource(R.drawable.cast),
                title = { Text(stringResource(R.string.google_cast)) },
                description = { Text(stringResource(R.string.google_cast_description)) },
                trailingContent = {
                  Switch(
                    checked = enableGoogleCast,
                    onCheckedChange = onEnableGoogleCastChange,
                    thumbContent = {
                      Icon(
                        painter =
                          painterResource(
                            id = if (enableGoogleCast) R.drawable.check else R.drawable.close
                          ),
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                      )
                    }
                  )
                },
                onClick = { onEnableGoogleCastChange(!enableGoogleCast) }
              )
            )
          }
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.seek_seconds_addup)),
              icon = painterResource(R.drawable.arrow_forward),
              title = { Text(stringResource(R.string.seek_seconds_addup)) },
              description = { Text(stringResource(R.string.seek_seconds_addup_description)) },
              trailingContent = {
                Switch(
                  checked = seekExtraSeconds,
                  onCheckedChange = onSeekExtraSeconds,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (seekExtraSeconds) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = { onSeekExtraSeconds(!seekExtraSeconds) }
            )
          )
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.echo_equalizer)),
              icon = painterResource(R.drawable.echoequlizer),
              title = { Text(stringResource(R.string.echo_equalizer)) },
              description = { Text(stringResource(R.string.echo_equalizer_desc)) },
              onClick = { navController.navigate("settings/equalizer") { launchSingleTop = true } }
            )
          )
        }
    )

    Spacer(modifier = Modifier.height(16.dp))

    // Spatial Audio is its own feature, separate from the ordinary player and audio settings above.
    Material3SettingsGroup(
      scrollState = scrollState,
      title = "Spatial Audio",
      items =
        buildList {
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == stringResource(R.string.spatial_audio)),
              showBadge = spatialNew.isNew,
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text(stringResource(R.string.spatial_audio)) },
              description = { Text(stringResource(R.string.spatial_audio_desc)) },
              trailingContent = {
                Switch(
                  checked = spatialAudio,
                  onCheckedChange = onSpatialAudioChange,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(
                          id = if (spatialAudio) R.drawable.check else R.drawable.close
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = {
                onSpatialAudioChange(!spatialAudio)
                spatialNew.markSeen()
              }
            )
          )
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("Stereo width") },
              description = {
                Slider(
                  value = spatialWidth,
                  onValueChange = onSpatialWidthChange,
                  valueRange = 1f..2f,
                  enabled = spatialAudio,
                )
              },
              trailingContent = { Text("${(spatialWidth * 100).roundToInt()}%") }
            )
          )
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("8D spatial rotation") },
              showBadge = spatialNew.isNew,
              description = { Text("Slowly circles the sound around your head. Best with headphones.") },
              trailingContent = {
                Switch(
                  checked = spatialRotation,
                  onCheckedChange = onSpatialRotationChange,
                  thumbContent = {
                    Icon(
                      painter =
                        painterResource(id = if (spatialRotation) R.drawable.check else R.drawable.close),
                      contentDescription = null,
                      modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                  }
                )
              },
              onClick = {
                onSpatialRotationChange(!spatialRotation)
                spatialNew.markSeen()
              }
            )
          )
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("Rotation speed") },
              description = {
                Slider(
                  value = rotationSpeed,
                  onValueChange = onRotationSpeedChange,
                  valueRange = 0.04f..0.60f,
                  enabled = spatialRotation,
                )
              },
              trailingContent = { Text("${"%.2f".format(rotationSpeed)} Hz") }
            )
          )
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("Stereo panning depth") },
              description = {
                Slider(
                  value = rotationDepth,
                  onValueChange = onRotationDepthChange,
                  valueRange = 0f..1f,
                  enabled = spatialRotation,
                )
              },
              trailingContent = { Text("${(rotationDepth * 100).roundToInt()}%") }
            )
          )
          add(
            Material3SettingsItem(
              icon = painterResource(R.drawable.graphic_eq),
              title = { Text("Spatial reverb") },
              description = { Text("${reverbPreset.title}: ${reverbPreset.subtitle}. Tap to change.") },
              onClick = {
                val all = echo.music.iad1tya.eq.audio.ReverbPreset.entries
                val next = all[(reverbPreset.ordinal + 1) % all.size]
                onReverbPresetChange(next.name)
                // a new preset starts from its own room size and wetness
                onReverbRoomChange(-1f)
                onReverbWetChange(-1f)
              }
            )
          )
          if (reverbPreset != echo.music.iad1tya.eq.audio.ReverbPreset.OFF) {
            val room = if (reverbRoom < 0f) reverbPreset.defaultRoomSize else reverbRoom
            val wet = if (reverbWet < 0f) reverbPreset.defaultWet else reverbWet
            add(
              Material3SettingsItem(
                icon = painterResource(R.drawable.graphic_eq),
                title = { Text("Room size") },
                description = {
                  Slider(value = room, onValueChange = onReverbRoomChange, valueRange = 0f..0.96f)
                },
                trailingContent = { Text("${(room * 100).roundToInt()}%") }
              )
            )
            add(
              Material3SettingsItem(
                icon = painterResource(R.drawable.graphic_eq),
                title = { Text("Reverb amount") },
                description = {
                  Slider(value = wet, onValueChange = onReverbWetChange, valueRange = 0f..0.75f)
                },
                trailingContent = { Text("${(wet * 100).roundToInt()}%") }
              )
            )
          }
        }
    )

    Spacer(modifier = Modifier.height(16.dp))

    Material3SettingsGroup(
      scrollState = scrollState,
      title = stringResource(R.string.queue),
      items =
        listOf(
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.persistent_queue)),
            icon = painterResource(R.drawable.queue_music),
            title = { Text(stringResource(R.string.persistent_queue)) },
            description = { Text(stringResource(R.string.persistent_queue_desc)) },
            trailingContent = {
              Switch(
                checked = persistentQueue,
                onCheckedChange = onPersistentQueueChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (persistentQueue) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onPersistentQueueChange(!persistentQueue) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.auto_load_more)),
            icon = painterResource(R.drawable.playlist_add),
            title = { Text(stringResource(R.string.auto_load_more)) },
            description = { Text(stringResource(R.string.auto_load_more_desc)) },
            trailingContent = {
              Switch(
                checked = autoLoadMore,
                onCheckedChange = onAutoLoadMoreChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (autoLoadMore) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onAutoLoadMoreChange(!autoLoadMore) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.auto_download_on_like)),
            icon = painterResource(R.drawable.download),
            title = { Text(stringResource(R.string.auto_download_on_like)) },
            description = { Text(stringResource(R.string.auto_download_on_like_desc)) },
            trailingContent = {
              Switch(
                checked = autoDownloadOnLike,
                onCheckedChange = onAutoDownloadOnLikeChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (autoDownloadOnLike) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onAutoDownloadOnLikeChange(!autoDownloadOnLike) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.enable_similar_content)),
            icon = painterResource(R.drawable.similar),
            title = { Text(stringResource(R.string.enable_similar_content)) },
            description = { Text(stringResource(R.string.similar_content_desc)) },
            trailingContent = {
              Switch(
                checked = similarContentEnabled,
                onCheckedChange = similarContentEnabledChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (similarContentEnabled) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { similarContentEnabledChange(!similarContentEnabled) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.persistent_shuffle_title)),
            icon = painterResource(R.drawable.shuffle),
            title = { Text(stringResource(R.string.persistent_shuffle_title)) },
            description = { Text(stringResource(R.string.persistent_shuffle_desc)) },
            trailingContent = {
              Switch(
                checked = persistentShuffleAcrossQueues,
                onCheckedChange = onPersistentShuffleAcrossQueuesChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id =
                          if (persistentShuffleAcrossQueues) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onPersistentShuffleAcrossQueuesChange(!persistentShuffleAcrossQueues) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.remember_shuffle_and_repeat)),
            icon = painterResource(R.drawable.shuffle),
            title = { Text(stringResource(R.string.remember_shuffle_and_repeat)) },
            description = { Text(stringResource(R.string.remember_shuffle_and_repeat_desc)) },
            trailingContent = {
              Switch(
                checked = rememberShuffleAndRepeat,
                onCheckedChange = onRememberShuffleAndRepeatChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (rememberShuffleAndRepeat) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onRememberShuffleAndRepeatChange(!rememberShuffleAndRepeat) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.shuffle_playlist_first)),
            icon = painterResource(R.drawable.shuffle),
            title = { Text(stringResource(R.string.shuffle_playlist_first)) },
            description = { Text(stringResource(R.string.shuffle_playlist_first_desc)) },
            trailingContent = {
              Switch(
                checked = shufflePlaylistFirst,
                onCheckedChange = onShufflePlaylistFirstChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (shufflePlaylistFirst) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onShufflePlaylistFirstChange(!shufflePlaylistFirst) }
          ),
          Material3SettingsItem(
            isHighlighted =
              (highlightKey == stringResource(R.string.prevent_duplicate_tracks_in_queue)),
            icon = painterResource(R.drawable.queue_music),
            title = { Text(stringResource(R.string.prevent_duplicate_tracks_in_queue)) },
            description = { Text(stringResource(R.string.prevent_duplicate_tracks_in_queue_desc)) },
            trailingContent = {
              Switch(
                checked = preventDuplicateTracksInQueue,
                onCheckedChange = onPreventDuplicateTracksInQueueChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id =
                          if (preventDuplicateTracksInQueue) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onPreventDuplicateTracksInQueueChange(!preventDuplicateTracksInQueue) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.auto_skip_next_on_error)),
            icon = painterResource(R.drawable.skip_next),
            title = { Text(stringResource(R.string.auto_skip_next_on_error)) },
            description = { Text(stringResource(R.string.auto_skip_next_on_error_desc)) },
            trailingContent = {
              Switch(
                checked = autoSkipNextOnError,
                onCheckedChange = onAutoSkipNextOnErrorChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (autoSkipNextOnError) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onAutoSkipNextOnErrorChange(!autoSkipNextOnError) }
          )
        )
    )

    Spacer(modifier = Modifier.height(16.dp))

    Material3SettingsGroup(
      scrollState = scrollState,
      title = stringResource(R.string.misc),
      items =
        listOf(
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.stop_music_on_task_clear)),
            icon = painterResource(R.drawable.clear_all),
            title = { Text(stringResource(R.string.stop_music_on_task_clear)) },
            description = { Text(stringResource(R.string.stop_music_on_task_clear_desc)) },
            trailingContent = {
              Switch(
                checked = stopMusicOnTaskClear,
                onCheckedChange = onStopMusicOnTaskClearChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (stopMusicOnTaskClear) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onStopMusicOnTaskClearChange(!stopMusicOnTaskClear) }
          ),
          Material3SettingsItem(
            isHighlighted =
              (highlightKey == stringResource(R.string.pause_music_when_media_is_muted)),
            icon = painterResource(R.drawable.volume_off_pause),
            title = { Text(stringResource(R.string.pause_music_when_media_is_muted)) },
            description = { Text(stringResource(R.string.pause_music_when_media_is_muted_desc)) },
            trailingContent = {
              Switch(
                checked = pauseOnMute,
                onCheckedChange = onPauseOnMuteChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(id = if (pauseOnMute) R.drawable.check else R.drawable.close),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onPauseOnMuteChange(!pauseOnMute) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.resume_on_bluetooth_connect)),
            icon = painterResource(R.drawable.bluetooth),
            title = { Text(stringResource(R.string.resume_on_bluetooth_connect)) },
            description = { Text(stringResource(R.string.resume_on_bluetooth_connect_desc)) },
            trailingContent = {
              Switch(
                checked = resumeOnBluetoothConnect,
                onCheckedChange = onResumeOnBluetoothConnectChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (resumeOnBluetoothConnect) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onResumeOnBluetoothConnectChange(!resumeOnBluetoothConnect) }
          ),
          Material3SettingsItem(
            isHighlighted =
              (highlightKey == stringResource(R.string.keep_screen_on_when_player_is_expanded)),
            icon = painterResource(R.drawable.screenshot),
            title = { Text(stringResource(R.string.keep_screen_on_when_player_is_expanded)) },
            description = {
              Text(stringResource(R.string.keep_screen_on_when_player_is_expanded_desc))
            },
            trailingContent = {
              Switch(
                checked = keepScreenOn,
                onCheckedChange = onKeepScreenOnChange,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (keepScreenOn) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onKeepScreenOnChange(!keepScreenOn) }
          ),
          Material3SettingsItem(
            isHighlighted = (highlightKey == stringResource(R.string.export_desc)),
            icon = painterResource(R.drawable.file_export),
            title = { Text(stringResource(R.string.export_desc)) },
            description = { Text("Show 'Export as MP3' in menus") },
            trailingContent = {
              Switch(
                checked = enableExportAsMp3,
                onCheckedChange = onEnableExportAsMp3Change,
                thumbContent = {
                  Icon(
                    painter =
                      painterResource(
                        id = if (enableExportAsMp3) R.drawable.check else R.drawable.close
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                  )
                }
              )
            },
            onClick = { onEnableExportAsMp3Change(!enableExportAsMp3) }
          )
        )
    )
    Spacer(modifier = Modifier.height(16.dp))

    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
      )
    )
  }

  TopAppBar(
    title = { Text(stringResource(R.string.player_and_audio)) },
    navigationIcon = {
      IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
      }
    }
  )
}
