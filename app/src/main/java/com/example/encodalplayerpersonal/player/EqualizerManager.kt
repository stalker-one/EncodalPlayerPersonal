package com.example.encodalplayerpersonal.player

import android.media.audiofx.Equalizer

data class EqBandState(
  val bandIndex: Int,
  val centerFreqHz: Int,
  val levelMb: Int,
)

data class EqualizerUiState(
  val isSupported: Boolean = false,
  val isEnabled: Boolean = false,
  val minLevelMb: Int = -1500,
  val maxLevelMb: Int = 1500,
  val bands: List<EqBandState> = emptyList(),
  val presets: List<String> = emptyList(),
  val activePresetIndex: Int = 0,
)

class EqualizerManager {
  private var equalizer: Equalizer? = null
  private var currentAudioSessionId: Int = 0

  fun attachToAudioSession(audioSessionId: Int): EqualizerUiState {
    if (audioSessionId <= 0) {
      return EqualizerUiState(isSupported = false)
    }
    if (currentAudioSessionId == audioSessionId && equalizer != null) {
      return readState()
    }
    release()
    return try {
      val eq = Equalizer(0, audioSessionId)
      eq.enabled = true
      equalizer = eq
      currentAudioSessionId = audioSessionId
      readState()
    } catch (_: Exception) {
      EqualizerUiState(isSupported = false)
    }
  }

  fun setEnabled(enabled: Boolean): EqualizerUiState {
    try {
      equalizer?.enabled = enabled
    } catch (_: Exception) {}
    return readState()
  }

  fun setBandLevel(bandIndex: Int, levelMb: Int): EqualizerUiState {
    val eq = equalizer ?: return EqualizerUiState(isSupported = false)
    try {
      val range = eq.bandLevelRange
      val clamped = levelMb.coerceIn(range[0].toInt(), range[1].toInt()).toShort()
      eq.setBandLevel(bandIndex.toShort(), clamped)
    } catch (_: Exception) {}
    return readState()
  }

  fun selectPreset(presetIndex: Int): EqualizerUiState {
    val eq = equalizer ?: return EqualizerUiState(isSupported = false)
    try {
      if (presetIndex in 0 until eq.numberOfPresets) {
        eq.usePreset(presetIndex.toShort())
      }
    } catch (_: Exception) {}
    return readState()
  }

  private fun readState(): EqualizerUiState {
    val eq = equalizer ?: return EqualizerUiState(isSupported = false)
    return try {
      val range = eq.bandLevelRange
      val bands =
        (0 until eq.numberOfBands).map { idx ->
          EqBandState(
            bandIndex = idx,
            centerFreqHz = eq.getCenterFreq(idx.toShort()) / 1000,
            levelMb = eq.getBandLevel(idx.toShort()).toInt(),
          )
        }
      val presets = (0 until eq.numberOfPresets).map { idx -> eq.getPresetName(idx.toShort()) }
      EqualizerUiState(
        isSupported = true,
        isEnabled = eq.enabled,
        minLevelMb = range[0].toInt(),
        maxLevelMb = range[1].toInt(),
        bands = bands,
        presets = presets,
        activePresetIndex = eq.currentPreset.toInt().coerceAtLeast(0),
      )
    } catch (_: Exception) {
      EqualizerUiState(isSupported = false)
    }
  }

  fun release() {
    try {
      equalizer?.release()
    } catch (_: Exception) {}
    equalizer = null
    currentAudioSessionId = 0
  }
}
