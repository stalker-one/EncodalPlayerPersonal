package com.example.encodalplayerpersonal.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playerDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "encodal_player_prefs")

enum class AspectMode(val label: String) {
  FIT("Fit"),
  FILL("Crop / Fill"),
  STRETCH("Stretch"),
  RATIO_16_9("16:9"),
  RATIO_4_3("4:3"),
}

enum class DecoderMode(val label: String) {
  HW("HW Decoder"),
  HW_PLUS("HW+ (Recommended)"),
  SW("SW Decoder"),
}

enum class ThemeMode(val label: String) {
  ADAPTIVE("Adaptive"),
  LIGHT("Light Theme"),
  DARK("Dark Theme"),
}

enum class ListViewMode(val label: String) {
  ALL_FOLDERS("All folders"),
  FILES("Files"),
  FOLDERS("Folders"),
}

data class PlayerSettings(
  val doubleTapSeekSeconds: Int = 10,
  val defaultPlaybackSpeed: Float = 1.0f,
  val defaultAspectMode: AspectMode = AspectMode.FIT,
  val resumePlayback: Boolean = true,
  val brightnessGestureEnabled: Boolean = true,
  val volumeGestureEnabled: Boolean = true,
  val seekGestureEnabled: Boolean = true,
  val backgroundPlayEnabled: Boolean = false,
  val autoPlayNext: Boolean = true,
  val subtitleFontSizeSp: Float = 18f,
  val useDarkTheme: Boolean = true,
  val linkedFolderUris: Set<String> = emptySet(),
  val githubRepo: String = "stalker-one/EncodalPlayerPersonal",
  val onboardingShown: Boolean = false,
  val decoderMode: DecoderMode = DecoderMode.HW_PLUS,
  // Appearance (App Theme screen)
  val themeMode: ThemeMode = ThemeMode.ADAPTIVE,
  /** ARGB accent colour, or 0 to use the built-in palette. */
  val accentColor: Long = 0L,
  /** Multiplies every text size in the app (1.0 = system size). */
  val fontScale: Float = 0.92f,
  val uiScale: Float = 1f,
  /** One of default, grotesk, mono, serif, sans, cursive. */
  val fontFamilyKey: String = "default",
  // List / view options dialog
  val listViewMode: ListViewMode = ListViewMode.ALL_FOLDERS,
  val showLengthOnThumbnail: Boolean = true,
  val showHiddenFiles: Boolean = false,
  val recognizeNoMedia: Boolean = false,
  val fieldShowSize: Boolean = true,
  val fieldShowResolution: Boolean = true,
  val fieldShowNewTag: Boolean = true,
  // Audio
  val skipSilence: Boolean = false,
  // Library view state that must survive an app restart
  val uiSort: String = "",
  val uiSortAscending: Boolean? = null,
  val uiFilter: String = "",
  val uiGridMode: Boolean = false,
  val uiFoldersView: Boolean = true,
  val fieldShowThumbnails: Boolean = true,
  val fieldShowDate: Boolean = false,
  val fieldShowFormat: Boolean = true,
  val telemetryOverlay: Boolean = false,
  val appLanguage: String = "en",
  val subtitleBackdropAlpha: Float = 0.65f,
  /** ARGB of the subtitle text. */
  val subtitleTextColor: Long = 0xFFFFFFFFL,
  // Me page features
  val privatePin: String = "",
  val autoPip: Boolean = true,
  val popupResizeSeconds: Int = 0,
) {
  companion object {
    val Default =
      PlayerSettings(
        doubleTapSeekSeconds = 10,
        defaultPlaybackSpeed = 1.0f,
        defaultAspectMode = AspectMode.FIT,
        resumePlayback = true,
        brightnessGestureEnabled = true,
        volumeGestureEnabled = true,
        seekGestureEnabled = true,
        backgroundPlayEnabled = false,
        autoPlayNext = true,
        subtitleFontSizeSp = 18f,
        useDarkTheme = true,
        linkedFolderUris = emptySet(),
        githubRepo = "stalker-one/EncodalPlayerPersonal",
        onboardingShown = false,
        decoderMode = DecoderMode.HW_PLUS,
      )
  }
}

class PlayerPreferences(private val context: Context) {

  private object Keys {
    val DOUBLE_TAP_SEEK = intPreferencesKey("double_tap_seek_seconds")
    val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
    val DEFAULT_ASPECT = stringPreferencesKey("default_aspect_mode")
    val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
    val BRIGHTNESS_GESTURE = booleanPreferencesKey("brightness_gesture")
    val VOLUME_GESTURE = booleanPreferencesKey("volume_gesture")
    val SEEK_GESTURE = booleanPreferencesKey("seek_gesture")
    val BACKGROUND_PLAY = booleanPreferencesKey("background_play")
    val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
    val SUBTITLE_FONT_SIZE = floatPreferencesKey("subtitle_font_size")
    val USE_DARK_THEME = booleanPreferencesKey("use_dark_theme")
    val LINKED_FOLDERS = stringSetPreferencesKey("linked_folder_uris")
    val GITHUB_REPO = stringPreferencesKey("github_repo")
    val ONBOARDING_SHOWN = booleanPreferencesKey("onboarding_shown")
    val DECODER_MODE = stringPreferencesKey("decoder_mode")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val ACCENT_COLOR = longPreferencesKey("accent_color")
    val FONT_SCALE = floatPreferencesKey("font_scale")
    val UI_SCALE = floatPreferencesKey("ui_scale")
    val FONT_FAMILY = stringPreferencesKey("font_family")
    val LIST_VIEW_MODE = stringPreferencesKey("list_view_mode")
    val SHOW_LENGTH_ON_THUMB = booleanPreferencesKey("show_length_on_thumbnail")
    val SHOW_HIDDEN = booleanPreferencesKey("show_hidden_files")
    val RECOGNIZE_NOMEDIA = booleanPreferencesKey("recognize_nomedia")
    val FIELD_SIZE = booleanPreferencesKey("field_size")
    val FIELD_RESOLUTION = booleanPreferencesKey("field_resolution")
    val FIELD_NEW_TAG = booleanPreferencesKey("field_new_tag")
    val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
    val UI_SORT = stringPreferencesKey("ui_sort")
    val UI_SORT_ASC = booleanPreferencesKey("ui_sort_asc")
    val UI_FILTER = stringPreferencesKey("ui_filter")
    val UI_GRID = booleanPreferencesKey("ui_grid")
    val UI_FOLDERS_VIEW = booleanPreferencesKey("ui_folders_view")
    val FIELD_THUMBS = booleanPreferencesKey("field_thumbs")
    val FIELD_DATE = booleanPreferencesKey("field_date")
    val FIELD_FORMAT = booleanPreferencesKey("field_format")
    val TELEMETRY = booleanPreferencesKey("telemetry_overlay")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val SUB_ALPHA = floatPreferencesKey("subtitle_backdrop_alpha")
    val SUB_COLOR = longPreferencesKey("subtitle_text_color")
    val PRIVATE_PIN = stringPreferencesKey("private_pin")
    val AUTO_PIP = booleanPreferencesKey("auto_pip")
  }

  val settingsFlow: Flow<PlayerSettings> =
    context.playerDataStore.data.map { prefs ->
      val aspectName = prefs[Keys.DEFAULT_ASPECT] ?: AspectMode.FIT.name
      val aspectMode =
        AspectMode.entries.firstOrNull { it.name == aspectName } ?: AspectMode.FIT
      PlayerSettings(
        doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK] ?: 10,
        defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
        defaultAspectMode = aspectMode,
        resumePlayback = prefs[Keys.RESUME_PLAYBACK] ?: true,
        brightnessGestureEnabled = prefs[Keys.BRIGHTNESS_GESTURE] ?: true,
        volumeGestureEnabled = prefs[Keys.VOLUME_GESTURE] ?: true,
        seekGestureEnabled = prefs[Keys.SEEK_GESTURE] ?: true,
        backgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY] ?: false,
        autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
        subtitleFontSizeSp = prefs[Keys.SUBTITLE_FONT_SIZE] ?: 18f,
        useDarkTheme = prefs[Keys.USE_DARK_THEME] ?: true,
        linkedFolderUris = prefs[Keys.LINKED_FOLDERS] ?: emptySet(),
        githubRepo = prefs[Keys.GITHUB_REPO] ?: "stalker-one/EncodalPlayerPersonal",
        onboardingShown = prefs[Keys.ONBOARDING_SHOWN] ?: false,
        decoderMode =
          DecoderMode.entries.firstOrNull { it.name == prefs[Keys.DECODER_MODE] }
            ?: DecoderMode.HW_PLUS,
        // No stored choice yet: follow the system (Adaptive), but honour an older dark/light toggle.
        themeMode =
          ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
            ?: prefs[Keys.USE_DARK_THEME]?.let { if (it) ThemeMode.DARK else ThemeMode.LIGHT }
            ?: ThemeMode.ADAPTIVE,
        accentColor = prefs[Keys.ACCENT_COLOR] ?: 0L,
        fontScale = prefs[Keys.FONT_SCALE] ?: 0.92f,
        uiScale = prefs[Keys.UI_SCALE] ?: 1f,
        fontFamilyKey = prefs[Keys.FONT_FAMILY] ?: "default",
        listViewMode =
          ListViewMode.entries.firstOrNull { it.name == prefs[Keys.LIST_VIEW_MODE] }
            ?: ListViewMode.ALL_FOLDERS,
        showLengthOnThumbnail = prefs[Keys.SHOW_LENGTH_ON_THUMB] ?: true,
        showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
        recognizeNoMedia = prefs[Keys.RECOGNIZE_NOMEDIA] ?: false,
        fieldShowSize = prefs[Keys.FIELD_SIZE] ?: true,
        fieldShowResolution = prefs[Keys.FIELD_RESOLUTION] ?: true,
        fieldShowNewTag = prefs[Keys.FIELD_NEW_TAG] ?: true,
        skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
        uiSort = prefs[Keys.UI_SORT] ?: "",
        uiSortAscending = prefs[Keys.UI_SORT_ASC],
        uiFilter = prefs[Keys.UI_FILTER] ?: "",
        uiGridMode = prefs[Keys.UI_GRID] ?: false,
        uiFoldersView = prefs[Keys.UI_FOLDERS_VIEW] ?: true,
        fieldShowThumbnails = prefs[Keys.FIELD_THUMBS] ?: true,
        fieldShowDate = prefs[Keys.FIELD_DATE] ?: false,
        fieldShowFormat = prefs[Keys.FIELD_FORMAT] ?: true,
        telemetryOverlay = prefs[Keys.TELEMETRY] ?: false,
        appLanguage = prefs[Keys.APP_LANGUAGE] ?: "en",
        subtitleBackdropAlpha = prefs[Keys.SUB_ALPHA] ?: 0.65f,
        subtitleTextColor = prefs[Keys.SUB_COLOR] ?: 0xFFFFFFFFL,
        privatePin = prefs[Keys.PRIVATE_PIN] ?: "",
        autoPip = prefs[Keys.AUTO_PIP] ?: true,
      )
    }

  suspend fun setUiSort(sortName: String, ascending: Boolean) {
    context.playerDataStore.edit {
      it[Keys.UI_SORT] = sortName
      it[Keys.UI_SORT_ASC] = ascending
    }
  }

  suspend fun setUiAscending(ascending: Boolean) {
    context.playerDataStore.edit { it[Keys.UI_SORT_ASC] = ascending }
  }

  suspend fun setUiFilter(filterName: String) {
    context.playerDataStore.edit { it[Keys.UI_FILTER] = filterName }
  }

  suspend fun setUiGridMode(grid: Boolean) {
    context.playerDataStore.edit { it[Keys.UI_GRID] = grid }
  }

  suspend fun setUiFoldersView(folders: Boolean) {
    context.playerDataStore.edit { it[Keys.UI_FOLDERS_VIEW] = folders }
  }

  suspend fun setPrivatePin(pin: String) {
    context.playerDataStore.edit { it[Keys.PRIVATE_PIN] = pin }
  }

  suspend fun setAutoPip(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.AUTO_PIP] = enabled }
  }

  suspend fun updateDoubleTapSeek(seconds: Int) {
    context.playerDataStore.edit { it[Keys.DOUBLE_TAP_SEEK] = seconds }
  }

  suspend fun updateDefaultSpeed(speed: Float) {
    context.playerDataStore.edit { it[Keys.DEFAULT_SPEED] = speed }
  }

  suspend fun updateDefaultAspect(mode: AspectMode) {
    context.playerDataStore.edit { it[Keys.DEFAULT_ASPECT] = mode.name }
  }

  suspend fun setResumePlayback(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.RESUME_PLAYBACK] = enabled }
  }

  suspend fun setBrightnessGesture(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.BRIGHTNESS_GESTURE] = enabled }
  }

  suspend fun setVolumeGesture(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.VOLUME_GESTURE] = enabled }
  }

  suspend fun setSeekGesture(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.SEEK_GESTURE] = enabled }
  }

  suspend fun setBackgroundPlay(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.BACKGROUND_PLAY] = enabled }
  }

  suspend fun setAutoPlayNext(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
  }

  suspend fun setSubtitleFontSize(sizeSp: Float) {
    context.playerDataStore.edit { it[Keys.SUBTITLE_FONT_SIZE] = sizeSp }
  }

  suspend fun setUseDarkTheme(dark: Boolean) {
    context.playerDataStore.edit {
      it[Keys.USE_DARK_THEME] = dark
      it[Keys.THEME_MODE] = (if (dark) ThemeMode.DARK else ThemeMode.LIGHT).name
    }
  }

  suspend fun addLinkedFolderUri(uri: String) {
    context.playerDataStore.edit { prefs ->
      val current = prefs[Keys.LINKED_FOLDERS] ?: emptySet()
      prefs[Keys.LINKED_FOLDERS] = current + uri
    }
  }

  suspend fun removeLinkedFolderUri(uri: String) {
    context.playerDataStore.edit { prefs ->
      val current = prefs[Keys.LINKED_FOLDERS] ?: emptySet()
      prefs[Keys.LINKED_FOLDERS] = current - uri
    }
  }

  suspend fun setGithubRepo(repo: String) {
    context.playerDataStore.edit { it[Keys.GITHUB_REPO] = repo.trim() }
  }

  suspend fun setOnboardingShown(shown: Boolean) {
    context.playerDataStore.edit { it[Keys.ONBOARDING_SHOWN] = shown }
  }

  suspend fun setDecoderMode(mode: DecoderMode) {
    context.playerDataStore.edit { it[Keys.DECODER_MODE] = mode.name }
  }

  suspend fun setUiScale(scale: Float) {
    context.playerDataStore.edit { it[Keys.UI_SCALE] = scale.coerceIn(0.7f, 1.15f) }
  }

  suspend fun setTextStyle(scale: Float, family: String) {
    context.playerDataStore.edit {
      it[Keys.FONT_SCALE] = scale
      it[Keys.FONT_FAMILY] = family
    }
  }

  suspend fun setThemeChoice(mode: ThemeMode, accent: Long) {
    context.playerDataStore.edit {
      it[Keys.THEME_MODE] = mode.name
      it[Keys.ACCENT_COLOR] = accent
      it[Keys.USE_DARK_THEME] = mode == ThemeMode.DARK
    }
  }

  suspend fun setListViewMode(mode: ListViewMode) {
    context.playerDataStore.edit { it[Keys.LIST_VIEW_MODE] = mode.name }
  }

  suspend fun setShowLengthOnThumbnail(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.SHOW_LENGTH_ON_THUMB] = enabled }
  }

  suspend fun setShowHiddenFiles(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.SHOW_HIDDEN] = enabled }
  }

  suspend fun setRecognizeNoMedia(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.RECOGNIZE_NOMEDIA] = enabled }
  }

  suspend fun setFieldVisibility(size: Boolean, resolution: Boolean, newTag: Boolean) {
    context.playerDataStore.edit {
      it[Keys.FIELD_SIZE] = size
      it[Keys.FIELD_RESOLUTION] = resolution
      it[Keys.FIELD_NEW_TAG] = newTag
    }
  }

  suspend fun setFieldExtras(thumbnails: Boolean, date: Boolean, format: Boolean) {
    context.playerDataStore.edit {
      it[Keys.FIELD_THUMBS] = thumbnails
      it[Keys.FIELD_DATE] = date
      it[Keys.FIELD_FORMAT] = format
    }
  }

  suspend fun setTelemetryOverlay(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.TELEMETRY] = enabled }
  }

  suspend fun setAppLanguage(tag: String) {
    context.playerDataStore.edit { it[Keys.APP_LANGUAGE] = tag }
  }

  suspend fun setSubtitleStyle(backdropAlpha: Float, textColor: Long) {
    context.playerDataStore.edit {
      it[Keys.SUB_ALPHA] = backdropAlpha
      it[Keys.SUB_COLOR] = textColor
    }
  }

  suspend fun setSkipSilence(enabled: Boolean) {
    context.playerDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
  }
}
