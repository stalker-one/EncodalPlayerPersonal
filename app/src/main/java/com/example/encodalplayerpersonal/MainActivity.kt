package com.example.encodalplayerpersonal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.activity.result.IntentSenderRequest
import android.app.Activity
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.encodalplayerpersonal.data.local.ThemeMode
import com.example.encodalplayerpersonal.ui.components.MediaActionsSheet
import com.example.encodalplayerpersonal.ui.components.MediaMenuAction
import com.example.encodalplayerpersonal.ui.components.MediaTarget
import com.example.encodalplayerpersonal.ui.components.buildMediaMenu
import com.example.encodalplayerpersonal.ui.components.mediaTargetOf
import com.example.encodalplayerpersonal.ui.navigation.BinRoute
import com.example.encodalplayerpersonal.ui.navigation.CloudRoute
import com.example.encodalplayerpersonal.ui.navigation.ManagerRoute
import com.example.encodalplayerpersonal.ui.navigation.MeRoute
import com.example.encodalplayerpersonal.ui.navigation.PopupRoute
import com.example.encodalplayerpersonal.ui.navigation.PrivateRoute
import com.example.encodalplayerpersonal.ui.navigation.StatusRoute
import com.example.encodalplayerpersonal.ui.screens.BinAction
import com.example.encodalplayerpersonal.ui.screens.CloudDriveScreen
import com.example.encodalplayerpersonal.ui.screens.MediaManagerScreen
import com.example.encodalplayerpersonal.ui.screens.PopupPlayScreen
import com.example.encodalplayerpersonal.ui.screens.PrivateFolderScreen
import com.example.encodalplayerpersonal.ui.screens.RecycleBinScreen
import com.example.encodalplayerpersonal.ui.screens.ScreenTopBar
import com.example.encodalplayerpersonal.ui.screens.StatusSaverScreen
import com.example.encodalplayerpersonal.util.PrivateVault
import com.example.encodalplayerpersonal.util.RecycleBin
import android.app.PictureInPictureParams
import android.util.Rational
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import com.example.encodalplayerpersonal.ui.navigation.MusicRoute
import com.example.encodalplayerpersonal.ui.navigation.SettingsHomeRoute
import com.example.encodalplayerpersonal.ui.navigation.SettingsSectionRoute
import com.example.encodalplayerpersonal.ui.navigation.ThemeRoute
import com.example.encodalplayerpersonal.ui.screens.MeItem
import com.example.encodalplayerpersonal.ui.screens.MeScreen
import com.example.encodalplayerpersonal.ui.screens.MiniPlayer
import com.example.encodalplayerpersonal.ui.screens.MusicPlayerScreen
import com.example.encodalplayerpersonal.ui.screens.MusicScreen
import com.example.encodalplayerpersonal.ui.screens.SettingsHomeScreen
import com.example.encodalplayerpersonal.ui.screens.SettingsSection
import com.example.encodalplayerpersonal.ui.screens.ThemeScreen
import com.example.encodalplayerpersonal.util.MediaFileOps
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.repository.MediaStoreItemType
import com.example.encodalplayerpersonal.ui.components.AddStreamDialog
import com.example.encodalplayerpersonal.ui.components.AddToPlaylistDialog
import com.example.encodalplayerpersonal.ui.components.CreatePlaylistDialog
import com.example.encodalplayerpersonal.ui.components.ImageViewerDialog
import com.example.encodalplayerpersonal.ui.components.MediaInfoDialog
import com.example.encodalplayerpersonal.ui.components.StartupSplashOverlay
import com.example.encodalplayerpersonal.ui.navigation.LibraryRoute
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import com.example.encodalplayerpersonal.ui.navigation.PlayerRoute
import com.example.encodalplayerpersonal.ui.navigation.PlaylistsRoute
import com.example.encodalplayerpersonal.ui.navigation.StreamsRoute
import com.example.encodalplayerpersonal.ui.navigation.TransferPickRoute
import com.example.encodalplayerpersonal.ui.navigation.TransferRoute
import com.example.encodalplayerpersonal.ui.screens.LibraryScreen
import com.example.encodalplayerpersonal.ui.screens.PlayerScreen
import com.example.encodalplayerpersonal.ui.screens.PlaylistsScreen
import com.example.encodalplayerpersonal.ui.screens.SettingsScreen
import com.example.encodalplayerpersonal.ui.screens.StreamsScreen
import com.example.encodalplayerpersonal.ui.screens.TransferScreen
import com.example.encodalplayerpersonal.transfer.TransferViewModel
import com.example.encodalplayerpersonal.ui.theme.EncodalPlayerTheme
import com.example.encodalplayerpersonal.ui.viewmodel.LibraryViewModel
import com.example.encodalplayerpersonal.ui.viewmodel.MediaStoreFilter
import com.example.encodalplayerpersonal.ui.viewmodel.MediaStoreViewModel
import com.example.encodalplayerpersonal.ui.viewmodel.PlayerViewModel

private data class TopLevelTab(
  val route: Any,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
)

class MainActivity : ComponentActivity() {
  private val externalLaunchUri = mutableStateOf<String?>(null)
  private val isInPipModeState = mutableStateOf(false)

  /** Set by the UI while a video is playing and "pop-up when leaving" is enabled. */
  @Volatile var pipArmed = false

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    if (pipArmed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      runCatching {
        enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
      }
    }
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: android.content.res.Configuration,
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isInPipModeState.value = isInPictureInPictureMode
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIntent(intent)

    val appContainer = (application as EncodalApplication).container

    setContent {
      val libraryViewModel: LibraryViewModel =
        viewModel(
          factory =
            LibraryViewModel.Factory(
              appContainer.mediaRepository,
              appContainer.playerPreferences,
            )
        )
      val mediaStoreViewModel: MediaStoreViewModel =
        viewModel(
          factory = MediaStoreViewModel.Factory(appContainer.mediaStoreRepository)
        )
      val playerViewModel: PlayerViewModel =
        viewModel(
          factory =
            PlayerViewModel.Factory(
              application,
              appContainer.mediaRepository,
              appContainer.playerPreferences,
            )
        )

      val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()

      val systemDark = isSystemInDarkTheme()
      val themeSettings = libraryState.settings
      val dark =
        when (themeSettings.themeMode) {
          ThemeMode.ADAPTIVE -> systemDark
          ThemeMode.LIGHT -> false
          ThemeMode.DARK -> true
        }
      val accent = themeSettings.accentColor.takeIf { it != 0L }?.let { Color(it.toInt()) }
      EncodalPlayerTheme(
        darkTheme = dark,
        accent = accent,
        fontScale = themeSettings.fontScale,
        uiScale = themeSettings.uiScale,
        fontFamilyKey = themeSettings.fontFamilyKey,
      ) {
        EncodalAppShell(
          libraryViewModel = libraryViewModel,
          mediaStoreViewModel = mediaStoreViewModel,
          playerViewModel = playerViewModel,
          externalUri = externalLaunchUri.value,
          onConsumedExternalUri = { externalLaunchUri.value = null },
          isInPipMode = isInPipModeState.value,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(intent: Intent?) {
    if (intent?.action == Intent.ACTION_VIEW) {
      intent.dataString?.let { externalLaunchUri.value = it }
    }
  }
}

@Composable
private fun EncodalAppShell(
  libraryViewModel: LibraryViewModel,
  mediaStoreViewModel: MediaStoreViewModel,
  playerViewModel: PlayerViewModel,
  externalUri: String?,
  onConsumedExternalUri: () -> Unit,
  isInPipMode: Boolean = false,
) {
  val context = LocalContext.current
  val mediaPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
      mediaStoreViewModel.refresh()
    }

  val mediaPermissions =
    remember {
      when {
        Build.VERSION.SDK_INT >= 34 ->
          arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
          )
        Build.VERSION.SDK_INT >= 33 ->
          arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_IMAGES,
          )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
      }
    }

  LaunchedEffect(Unit) {
    val requiredPermissions =
      if (Build.VERSION.SDK_INT >= 34) {
        mediaPermissions.filter {
          it != Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        }
      } else {
        mediaPermissions.toList()
      }
    val hasSelectedVisualMediaAccess =
      Build.VERSION.SDK_INT >= 34 &&
        ContextCompat.checkSelfPermission(
          context,
          Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        ) == PackageManager.PERMISSION_GRANTED

    val missingPermissions =
      requiredPermissions.filter { permission ->
        val isVisualMediaPermission =
          permission == Manifest.permission.READ_MEDIA_IMAGES ||
            permission == Manifest.permission.READ_MEDIA_VIDEO
        !(hasSelectedVisualMediaAccess && isVisualMediaPermission) &&
          ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
      }
    if (missingPermissions.isNotEmpty()) {
      mediaPermissionLauncher.launch(mediaPermissions)
    }
    // The ViewModel observer performs the initial scan when permissions are already granted.
  }

  val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
  val mediaStoreState by mediaStoreViewModel.uiState.collectAsStateWithLifecycle()
  val updateState by libraryViewModel.updateState.collectAsStateWithLifecycle()
  val deviceAudioFiles = remember(mediaStoreState.folders) {
    mediaStoreState.folders.flatMap { it.audioFiles }.distinctBy { it.id }
  }
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  var showStartupSplash by rememberSaveable { mutableStateOf(externalUri.isNullOrBlank()) }
  var showAddStreamDialog by remember { mutableStateOf(false) }
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }

  // Check for a newer release once per launch and offer to install it without leaving the app.
  val crashContext = androidx.compose.ui.platform.LocalContext.current
  var crashReport by remember {
    mutableStateOf(
      runCatching {
        val f = java.io.File(crashContext.filesDir, "last_crash.txt")
        if (f.exists()) f.readText().also { f.delete() } else null
      }.getOrNull()
    )
  }
  crashReport?.let { report ->
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { crashReport = null },
      title = { Text("App closed unexpectedly last time") },
      text = {
        Column(Modifier.heightIn(max = 260.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
          Text("The intro video is now disabled. Details:", style = MaterialTheme.typography.bodySmall)
          Text(report, style = MaterialTheme.typography.labelSmall)
        }
      },
      confirmButton = { TextButton(onClick = { crashReport = null }) { Text("OK") } },
    )
  }
  var updatePromptDismissed by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(Unit) { libraryViewModel.checkForUpdates() }
  val pendingUpdate = updateState as? com.example.encodalplayerpersonal.util.UpdateCheckResult.UpdateAvailable
  if (pendingUpdate != null && !updatePromptDismissed) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { updatePromptDismissed = true },
      title = { Text("What's new") },
      text = {
        Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
          Text(
            buildString {
              append(pendingUpdate.latestTag.ifBlank { pendingUpdate.releaseTitle })
              if (pendingUpdate.apkSizeBytes > 0L) {
                append("  ·  ")
                append(com.example.encodalplayerpersonal.util.formatFileSize(pendingUpdate.apkSizeBytes))
              }
            },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Column(
            modifier =
              Modifier.heightIn(max = 240.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())
          ) {
            com.example.encodalplayerpersonal.ui.components.ReleaseNotesList(pendingUpdate.releaseNotes)
          }
          com.example.encodalplayerpersonal.ui.components.UpdateActions(
            apkUrl = pendingUpdate.apkDownloadUrl,
            releaseUrl = pendingUpdate.releaseUrl,
          )
        }
      },
      confirmButton = {},
      dismissButton = { TextButton(onClick = { updatePromptDismissed = true }) { Text("Later") } },
    )
  }
  var mediaForInfo by remember { mutableStateOf<MediaEntryEntity?>(null) }
  var mediaForPlaylist by remember { mutableStateOf<MediaEntryEntity?>(null) }
  var mediaForImageViewer by remember { mutableStateOf<MediaEntryEntity?>(null) }

  // Zero-permission Photo Picker for multiple videos & images across all device albums
  val videoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
      libraryViewModel.importPickedUris(uris, folderName = "Media & Photos")
    }

  // Zero-permission SAF multi-file picker (video + audio + images)
  val documentPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
      libraryViewModel.importPickedUris(uris, folderName = "Opened Files")
    }

  // Zero-permission SAF folder tree picker
  val folderPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
      treeUri?.let { libraryViewModel.importFolderTree(it) }
    }

  // Zero-permission SAF external subtitle picker (.srt, .vtt, .ass)
  val subtitlePickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
      uri?.let { playerViewModel.attachExternalSubtitle(it) }
    }

  LaunchedEffect(libraryState.message) {
    val msg = libraryState.message
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      libraryViewModel.clearMessage()
    }
  }

  LaunchedEffect(externalUri) {
    if (!externalUri.isNullOrBlank()) {
      showStartupSplash = false
      com.example.encodalplayerpersonal.util.PendingQueue.siblings = emptyList()
      navController.navigate(PlayerRoute(directUri = externalUri))
      onConsumedExternalUri()
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val isPlayerScreen = currentDestination?.hasRoute<PlayerRoute>() == true
  val isPickerScreen = currentDestination?.hasRoute<TransferPickRoute>() == true

  val tabs =
    listOf(
      TopLevelTab(LibraryRoute, R.string.nav_library, Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen, "nav_library"),
      TopLevelTab(MusicRoute, R.string.nav_playlists, Icons.Filled.Album, Icons.Outlined.Album, "nav_music"),
      TopLevelTab(TransferRoute, R.string.nav_transfer, Icons.Filled.Share, Icons.Outlined.Share, "nav_transfer"),
      TopLevelTab(MeRoute, R.string.nav_me, Icons.Default.Person, Icons.Outlined.Person, "nav_me"),
    )

  val navigateToTab: (Any) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  fun isSelected(route: Any): Boolean =
    when (route) {
      LibraryRoute -> currentDestination?.hasRoute<LibraryRoute>() == true
      MusicRoute -> currentDestination?.hasRoute<MusicRoute>() == true
      TransferRoute -> currentDestination?.hasRoute<TransferRoute>() == true
      StreamsRoute -> currentDestination?.hasRoute<StreamsRoute>() == true
      MeRoute ->
        currentDestination?.hasRoute<MeRoute>() == true ||
          currentDestination?.hasRoute<ThemeRoute>() == true ||
          currentDestination?.hasRoute<SettingsHomeRoute>() == true ||
          currentDestination?.hasRoute<SettingsSectionRoute>() == true
      else -> false
    }

  // ---- mini player (audio only, hidden on the full player)
  val playerUi by playerViewModel.uiState.collectAsStateWithLifecycle()
  val miniEntry = playerUi.currentEntry
  val showMini =
    !isPlayerScreen &&
      miniEntry != null &&
      (miniEntry.isAudioOnly || miniEntry.mimeType.startsWith("audio"))

  val pipOn =
    isPlayerScreen &&
      playerUi.isPlaying &&
      libraryState.settings.autoPip &&
      miniEntry?.let { !it.isAudioOnly && !it.mimeType.startsWith("audio") } == true
  SideEffect { (context as? MainActivity)?.pipArmed = pipOn }

  var binRefresh by remember { mutableIntStateOf(0) }
  var pendingTransferUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

  // ---- media actions (share / rename / delete / extract audio / cut)
  val scope = rememberCoroutineScope()
  var pendingRetry by remember { mutableStateOf<(() -> Unit)?>(null) }
  var renameTarget by remember { mutableStateOf<MediaTarget?>(null) }
  var trimTarget by remember { mutableStateOf<MediaTarget?>(null) }
  var trackMenuTarget by remember { mutableStateOf<MediaTarget?>(null) }
  var showLegal by remember { mutableStateOf(false) }
  var pendingShuffle by remember { mutableStateOf(false) }

  val consentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
      val retry = pendingRetry
      pendingRetry = null
      if (res.resultCode == Activity.RESULT_OK && retry != null) retry()
    }

  fun say(message: String) {
    scope.launch { snackbarHostState.showSnackbar(message) }
  }

  fun handleResult(result: MediaFileOps.Result, retry: (() -> Unit)?) {
    when (result) {
      is MediaFileOps.Result.Done -> {
        say(result.message)
        binRefresh++
        mediaStoreViewModel.refresh()
      }
      is MediaFileOps.Result.Failed -> say(result.message)
      is MediaFileOps.Result.Needs -> {
        pendingRetry = retry
        consentLauncher.launch(IntentSenderRequest.Builder(result.sender).build())
      }
    }
  }

  fun doDelete(target: MediaTarget, consent: Boolean) {
    scope.launch {
      val r = withContext(Dispatchers.IO) { RecycleBin.trash(context, target.uri, consent) }
      handleResult(r) { doDelete(target, true) }
    }
  }

  /** Hard delete (used after a file was copied into the Private Folder). */
  fun doDeleteMany(uris: List<String>, consent: Boolean) {
    scope.launch {
      val r = withContext(Dispatchers.IO) { RecycleBin.trashMany(context, uris, consent) }
      handleResult(r) { doDeleteMany(uris, true) }
    }
  }

  val onBulkAction: (MediaMenuAction, List<MediaTarget>) -> Unit = { action, targets ->
    val local = targets.filter { !it.uri.startsWith("http", ignoreCase = true) }
    when (action) {
      MediaMenuAction.SHARE -> MediaFileOps.shareMany(context, local.map { it.uri })
      MediaMenuAction.DELETE -> doDeleteMany(local.map { it.uri }, false)
      MediaMenuAction.SEND_TRANSFER -> {
        pendingTransferUris = local.map { Uri.parse(it.uri) }
        navigateToTab(TransferRoute)
      }
      else -> Unit
    }
  }

  /** Hard delete (used after a file was copied into the Private Folder). */
  fun doDeletePermanent(target: MediaTarget, consent: Boolean) {
    scope.launch {
      val r = withContext(Dispatchers.IO) { MediaFileOps.delete(context, target.uri, consent) }
      handleResult(r) { doDeletePermanent(target, true) }
    }
  }

  fun doBin(action: BinAction, items: List<RecycleBin.Item>, consent: Boolean) {
    if (items.isEmpty()) return
    val uris = items.map { it.uri }
    val r =
      if (action == BinAction.RESTORE) RecycleBin.restore(context, uris, consent)
      else RecycleBin.deleteForever(context, uris, consent)
    handleResult(r) { doBin(action, items, true) }
  }

  fun doRename(target: MediaTarget, name: String, consent: Boolean) {
    scope.launch {
      val r = withContext(Dispatchers.IO) { MediaFileOps.rename(context, target.uri, name, consent) }
      handleResult(r) { doRename(target, name, true) }
    }
  }

  val onMediaAction: (MediaMenuAction, MediaTarget) -> Unit = { action, target ->
    when (action) {
      MediaMenuAction.SHARE -> MediaFileOps.share(context, target.uri, target.title, target.mimeType)
      MediaMenuAction.RENAME -> renameTarget = target
      MediaMenuAction.DELETE -> doDelete(target, false)
      MediaMenuAction.CUT -> trimTarget = target
      MediaMenuAction.PROPERTIES -> say("${target.title} • ${target.mimeType}")
      MediaMenuAction.SEND_TRANSFER -> {
        pendingTransferUris = listOf(Uri.parse(target.uri))
        navigateToTab(TransferRoute)
      }
      MediaMenuAction.DOWNLOAD_COPY ->
        scope.launch {
          handleResult(MediaFileOps.copyToDownloads(context, target.uri, target.title, target.mimeType), null)
        }
      MediaMenuAction.PRIVATE ->
        scope.launch {
          val (added, removed) = PrivateVault.add(context, listOf(Uri.parse(target.uri)))
          if (added == 0) {
            say("Could not move this file")
          } else if (removed == 0) {
            say("Copied to the Private Folder. Confirm to remove the original.")
            doDeletePermanent(target, false)
          } else {
            say("Moved to the Private Folder")
            mediaStoreViewModel.refresh()
          }
        }
      MediaMenuAction.CONVERT -> {
        say("Extracting audio…")
        scope.launch {
          val r = MediaFileOps.extractAudio(context, target.uri, target.title)
          handleResult(r, null)
        }
      }
      else -> Unit
    }
  }

  val openAudio: (com.example.encodalplayerpersonal.data.repository.DeviceMediaFile) -> Unit = { file ->
    com.example.encodalplayerpersonal.util.PendingQueue.siblings =
      mediaStoreState.folders.firstOrNull { it.bucketId == file.bucketId }?.audioFiles
        ?: listOf(file)
    navController.navigate(PlayerRoute(directUri = file.contentUri, title = file.title, audio = true))
  }

  Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val isExpanded = maxWidth >= 600.dp

    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      containerColor = MaterialTheme.colorScheme.background,
      bottomBar = {
        if (!isPlayerScreen && !isPickerScreen) {
          // The bottom bar keeps the default font, size and interface scale whatever App Theme says.
          androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides com.example.encodalplayerpersonal.ui.theme.LocalBaseDensity.current
          ) {
          MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            typography = com.example.encodalplayerpersonal.ui.theme.EncodalTypography,
            shapes = MaterialTheme.shapes,
          ) {
          Column {
            if (showMini && miniEntry != null) {
              MiniPlayer(
                title = miniEntry.title,
                subtitle = miniEntry.folderName,
                isPlaying = playerUi.isPlaying,
                onTogglePlay = { playerViewModel.togglePlayPause() },
                onOpen = {
                  navController.navigate(PlayerRoute(audio = true))
                },
              )
            }
            if (!isExpanded) {
              NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEach { tab ->
                  val selected = isSelected(tab.route)
                  NavigationBarItem(
                    selected = selected,
                    onClick = { navigateToTab(tab.route) },
                    icon = {
                      Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = stringResource(tab.labelRes),
                      )
                    },
                    label = { Text(stringResource(tab.labelRes)) },
                    modifier = Modifier.testTag(tab.tag),
                  )
                }
              }
            }
          }
          }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier.fillMaxSize()
            .then(if (isPlayerScreen) Modifier else Modifier.padding(innerPadding)),
      ) {
        if (!isPlayerScreen && isExpanded) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            tabs.forEach { tab ->
              val selected = isSelected(tab.route)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes)) },
                modifier = Modifier.testTag(tab.tag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = LibraryRoute,
          enterTransition = { fadeIn(animationSpec = tween(100)) },
          exitTransition = { fadeOut(animationSpec = tween(80)) },
          popEnterTransition = { fadeIn(animationSpec = tween(100)) },
          popExitTransition = { fadeOut(animationSpec = tween(80)) },
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
          composable<LibraryRoute> {
            LibraryScreen(
              uiState = libraryState,
              mediaStoreState = mediaStoreState,
              onPickVideos = {
                videoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
              },
              onOpenDocuments = {
                documentPickerLauncher.launch(arrayOf("video/*", "audio/*", "image/*"))
              },
              onOpenFolder = { folderPickerLauncher.launch(null) },
              onRescanFolders = { libraryViewModel.rescanLinkedFolders() },
              onOpenStreamDialog = { showAddStreamDialog = true },
              onLoadSampleStreams = { libraryViewModel.loadSampleStreams() },
              onPlayMedia = { entry ->
                if (entry.isImage) {
                  mediaForImageViewer = entry
                } else {
                  navController.navigate(PlayerRoute(mediaId = entry.id))
                }
              },
              onPlayDeviceMediaFile = { file ->
                if (file.type == MediaStoreItemType.IMAGE) {
                  mediaForImageViewer = file.toMediaEntryEntity()
                } else {
                  com.example.encodalplayerpersonal.util.PendingQueue.siblings =
                    mediaStoreState.folders.firstOrNull { it.bucketId == file.bucketId }
                      ?.let { f -> if (file.type == MediaStoreItemType.AUDIO) f.audioFiles else f.videos }
                      ?: listOf(file)
                  navController.navigate(
                    PlayerRoute(
                      directUri = file.contentUri,
                      title = file.title,
                    )
                  )
                }
              },
              onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
              onAddToPlaylist = { mediaForPlaylist = it },
              onShowInfo = { mediaForInfo = it },
              onDeleteMedia = { libraryViewModel.deleteMedia(it) },
              onFolderSelected = { libraryViewModel.setFolder(it) },
              onFilterSelected = { libraryViewModel.setFilter(it) },
              onSortSelected = { libraryViewModel.setSortOrder(it) },
              onSearchQueryChanged = { query ->
                libraryViewModel.setSearchQuery(query)
                mediaStoreViewModel.setSearchQuery(query)
              },
              onToggleGridMode = { libraryViewModel.toggleGridMode() },
              onToggleFoldersView = { libraryViewModel.toggleFoldersView() },
              onSelectMediaStoreFolder = { mediaStoreViewModel.selectFolder(it) },
              onMediaStoreFilterSelected = { filter: MediaStoreFilter ->
                mediaStoreViewModel.setFilter(filter)
              },
              onRefreshMediaStore = { mediaStoreViewModel.refresh() },
              isExpandedWidth = isExpanded,
              onOpenTransfer = { navigateToTab(TransferRoute) },
              onOpenSettings = { navigateToTab(MeRoute) },
              onSortAscendingChange = { libraryViewModel.setSortAscending(it) },
              onListViewModeChange = { libraryViewModel.setListViewMode(it) },
              onShowLengthChange = { libraryViewModel.setShowLengthOnThumbnail(it) },
              onShowHiddenChange = { libraryViewModel.setShowHiddenFiles(it) },
              onRecognizeNoMediaChange = { libraryViewModel.setRecognizeNoMedia(it) },
              onFieldsChange = { sz, res, nw -> libraryViewModel.setFieldVisibility(sz, res, nw) },
              onExtrasChange = { t, d, f -> libraryViewModel.setFieldExtras(t, d, f) },
              onMediaAction = onMediaAction,
              onBulkAction = onBulkAction,
            )
          }

          composable<MusicRoute> {
            MusicScreen(
              audioFiles = deviceAudioFiles,
              currentUri = playerUi.currentEntry?.uri,
              playlistsContent = {
                PlaylistsScreen(
                  playlists = libraryState.playlists,
                  recentlyPlayed = libraryState.recentlyPlayed,
                  favoritesCount = libraryState.allItems.count { it.isFavorite },
                  onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                  onPlayPlaylist = { pl ->
                    val first = pl.items.firstOrNull()
                    if (first != null) {
                      navController.navigate(
                        PlayerRoute(mediaId = first.id, playlistId = pl.playlist.id, audio = true)
                      )
                    }
                  },
                  onDeletePlaylist = { libraryViewModel.deletePlaylist(it) },
                  onPlayRecent = { entry ->
                    navController.navigate(PlayerRoute(mediaId = entry.id, audio = entry.isAudioOnly))
                  },
                  audioFiles = deviceAudioFiles,
                  onPlayDeviceAudio = openAudio,
                )
              },
              onPlayTrack = { file, _ -> openAudio(file) },
              onShuffleAll = { list ->
                list.randomOrNull()?.let {
                  pendingShuffle = true
                  openAudio(it)
                }
              },
              onTrackMenu = { trackMenuTarget = mediaTargetOf(it) },
              onRefresh = { mediaStoreViewModel.refresh() },
            )
          }

          composable<StreamsRoute> {
            Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Streams", subtitle = "Network and local-network playback", onBack = null)
            StreamsScreen(
              modifier = Modifier.weight(1f),
              streams = libraryState.streams,
              onAddAndPlayStream = { url, title ->
                libraryViewModel.addStream(url, title) { entry ->
                  navController.navigate(PlayerRoute(mediaId = entry.id))
                }
              },
              onLoadSampleStreams = { libraryViewModel.loadSampleStreams() },
              onPlayStream = { entry -> navController.navigate(PlayerRoute(mediaId = entry.id)) },
              onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
              onAddToPlaylist = { mediaForPlaylist = it },
              onShowInfo = { mediaForInfo = it },
              onDeleteStream = { libraryViewModel.deleteMedia(it) },
            )
            }
          }

          composable<PlaylistsRoute> {
            Column(modifier = Modifier.fillMaxSize()) {
              ScreenTopBar(title = "Video Playlists", onBack = { navController.popBackStack() })
              PlaylistsScreen(
                playlists = libraryState.playlists,
                recentlyPlayed = libraryState.recentlyPlayed,
                onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                onPlayPlaylist = { pl ->
                  val first = pl.items.firstOrNull()
                  if (first != null) {
                    navController.navigate(PlayerRoute(mediaId = first.id, playlistId = pl.playlist.id))
                  }
                },
                onDeletePlaylist = { libraryViewModel.deletePlaylist(it) },
                onPlayRecent = { entry -> navController.navigate(PlayerRoute(mediaId = entry.id)) },
                audioFiles = deviceAudioFiles,
                onPlayDeviceAudio = openAudio,
                modifier = Modifier.weight(1f),
              )
            }
          }

          composable<PrivateRoute> {
            PrivateFolderScreen(
              hasPin = libraryState.settings.privatePin.isNotBlank(),
              verify = { PrivateVault.hash(it) == libraryState.settings.privatePin },
              onSetPin = { libraryViewModel.setPrivatePin(PrivateVault.hash(it)) },
              onPlay = { uri, title -> navController.navigate(PlayerRoute(directUri = uri, title = title)) },
              onBack = { navController.popBackStack() },
            )
          }

          composable<BinRoute> {
            RecycleBinScreen(
              refreshKey = binRefresh,
              onAction = { action, items -> doBin(action, items, false) },
              onBack = { navController.popBackStack() },
            )
          }

          composable<StatusRoute> {
            StatusSaverScreen(
              onPlay = { uri, title -> navController.navigate(PlayerRoute(directUri = uri, title = title)) },
              onBack = { navController.popBackStack() },
            )
          }

          composable<CloudRoute> {
            CloudDriveScreen(
              linkedFolders = libraryState.settings.linkedFolderUris,
              onConnect = { folderPickerLauncher.launch(null) },
              onUnlink = { libraryViewModel.unlinkFolder(it) },
              onBack = { navController.popBackStack() },
            )
          }

          composable<PopupRoute> {
            PopupPlayScreen(
              autoPip = libraryState.settings.autoPip,
              onAutoPipChange = { libraryViewModel.setAutoPip(it) },
              onBack = { navController.popBackStack() },
            )
          }

          composable<ManagerRoute> {
            MediaManagerScreen(
              state = mediaStoreState,
              onVideos = { navigateToTab(LibraryRoute) },
              onMusic = { navigateToTab(MusicRoute) },
              onImages = { navigateToTab(LibraryRoute) },
              onBin = { navController.navigate(BinRoute) { launchSingleTop = true } },
              onPrivate = { navController.navigate(PrivateRoute) { launchSingleTop = true } },
              onBack = { navController.popBackStack() },
            )
          }

          composable<MeRoute> {
            MeScreen(
              onItem = { item ->
                when (item) {
                  MeItem.FILE_TRANSFER -> navigateToTab(TransferRoute)
                  MeItem.PRIVATE_FOLDER -> navController.navigate(PrivateRoute) { launchSingleTop = true }
                  MeItem.VIDEO_PLAYLISTS -> navController.navigate(PlaylistsRoute) { launchSingleTop = true }
                  MeItem.MEDIA_MANAGER -> navController.navigate(ManagerRoute) { launchSingleTop = true }
                  MeItem.LOCAL_NETWORK -> navigateToTab(StreamsRoute)
                  MeItem.MUSIC_PLAYER -> navigateToTab(MusicRoute)
                  MeItem.CLOUD_DRIVE -> navController.navigate(CloudRoute) { launchSingleTop = true }
                  MeItem.RECYCLE_BIN -> navController.navigate(BinRoute) { launchSingleTop = true }
                  MeItem.STATUS_SAVER -> navController.navigate(StatusRoute) { launchSingleTop = true }
                  MeItem.POPUP_PLAY -> navController.navigate(PopupRoute) { launchSingleTop = true }
                }
              },
              onAppTheme = { navController.navigate(ThemeRoute) { launchSingleTop = true } },
              onSettings = { navController.navigate(SettingsHomeRoute) { launchSingleTop = true } },
              onLegal = { showLegal = true },
              onHelp = {
                runCatching {
                  context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/stalker-one/EncodalPlayerPersonal/issues"))
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                }
              },
            )
          }

          composable<ThemeRoute> {
            ThemeScreen(
              settings = libraryState.settings,
              onChoose = { mode, accent -> libraryViewModel.setThemeChoice(mode, accent) },
              onTextStyle = { scale, family -> libraryViewModel.setTextStyle(scale, family) },
              onUiScale = { libraryViewModel.setUiScale(it) },
              onBack = { navController.popBackStack() },
            )
          }

          composable<SettingsHomeRoute> {
            SettingsHomeScreen(
              onOpenSection = { navController.navigate(SettingsSectionRoute(it.name)) },
              onBack = { navController.popBackStack() },
            )
          }

          composable<SettingsSectionRoute> { entry ->
            val route: SettingsSectionRoute = entry.toRoute()
            val section = SettingsSection.entries.firstOrNull { it.name == route.section } ?: SettingsSection.entries.first()
            SettingsScreen(
              settings = libraryState.settings,
              updateState = updateState,
              section = section,
              onBack = { navController.popBackStack() },
              onDoubleTapSeekChange = { libraryViewModel.updateDoubleTapSeek(it) },
              onDefaultSpeedChange = { libraryViewModel.updateDefaultSpeed(it) },
              onDefaultAspectChange = { libraryViewModel.updateDefaultAspect(it) },
              onResumePlaybackChange = { libraryViewModel.setResumePlayback(it) },
              onBrightnessGestureChange = { libraryViewModel.setBrightnessGesture(it) },
              onVolumeGestureChange = { libraryViewModel.setVolumeGesture(it) },
              onSeekGestureChange = { libraryViewModel.setSeekGesture(it) },
              onBackgroundPlayChange = { libraryViewModel.setBackgroundPlay(it) },
              onAutoPlayNextChange = { libraryViewModel.setAutoPlayNext(it) },
              onSubtitleFontSizeChange = { libraryViewModel.setSubtitleFontSize(it) },
              onDecoderModeChange = { libraryViewModel.setDecoderMode(it) },
              onOpenFolderPicker = { folderPickerLauncher.launch(null) },
              onRescanFolders = { libraryViewModel.rescanLinkedFolders() },
              onUnlinkFolder = { libraryViewModel.unlinkFolder(it) },
              onUpdateGithubRepo = { libraryViewModel.updateGithubRepo(it) },
              onCheckForUpdates = { libraryViewModel.checkForUpdates() },
              onSkipSilenceChange = { libraryViewModel.setSkipSilence(it) },
              onListViewModeChange = { libraryViewModel.setListViewMode(it) },
              onShowLengthChange = { libraryViewModel.setShowLengthOnThumbnail(it) },
              onShowHiddenChange = { libraryViewModel.setShowHiddenFiles(it) },
              onRecognizeNoMediaChange = { libraryViewModel.setRecognizeNoMedia(it) },
              onFieldsChange = { sz, res, nw -> libraryViewModel.setFieldVisibility(sz, res, nw) },
              onExtrasChange = { th, dt, fm -> libraryViewModel.setFieldExtras(th, dt, fm) },
              onTelemetryChange = { libraryViewModel.setTelemetryOverlay(it) },
              onLanguageChange = { libraryViewModel.setAppLanguage(it) },
              onSubtitleStyleChange = { a, c -> libraryViewModel.setSubtitleStyle(a, c) },
            )
          }

          composable<TransferRoute> {
            val transferViewModel: TransferViewModel =
              viewModel(
                factory = TransferViewModel.Factory(context.applicationContext as android.app.Application)
              )
            LaunchedEffect(pendingTransferUris) {
              if (pendingTransferUris.isNotEmpty()) {
                transferViewModel.onFilesPicked(pendingTransferUris)
                pendingTransferUris = emptyList()
              }
            }
            TransferScreen(
              viewModel = transferViewModel,
              onBack = null,
              onOpenPicker = { navController.navigate(TransferPickRoute) },
            )
          }

          composable<TransferPickRoute> {
            com.example.encodalplayerpersonal.ui.screens.SelectFilesScreen(
              folders = mediaStoreState.folders,
              onBack = { navController.popBackStack() },
              onNext = { uris ->
                pendingTransferUris = uris
                navController.popBackStack()
              },
            )
          }

          composable<PlayerRoute> { backStackEntry ->
            val route: PlayerRoute = backStackEntry.toRoute()
            LaunchedEffect(route) {
              // A bare route (mini-player tap) re-opens the current playback without reloading it.
              if (route.mediaId != -1L || route.directUri != null) {
                playerViewModel.loadPlayback(
                  mediaId = route.mediaId,
                  directUri = route.directUri,
                  titleHint = route.title,
                  playlistId = route.playlistId,
                )
              }
              if (pendingShuffle) {
                pendingShuffle = false
                if (!playerViewModel.uiState.value.shuffleEnabled) playerViewModel.toggleShuffle()
              }
            }
            if (route.audio) {
              MusicPlayerScreen(
                viewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onShare = { e -> MediaFileOps.share(context, e.uri, e.title, e.mimeType) },
                onToggleFavorite = { e -> libraryViewModel.toggleFavorite(e) },
              )
            } else {
              PlayerScreen(
                viewModel = playerViewModel,
                onPickExternalSubtitle = {
                  subtitlePickerLauncher.launch(
                    arrayOf("application/x-subrip", "text/vtt", "text/plain", "*/*")
                  )
                },
                onSubtitleSizeChange = { libraryViewModel.setSubtitleFontSize(it) },
                onBack = { navController.popBackStack() },
                onShare = { e -> MediaFileOps.share(context, e.uri, e.title, e.mimeType) },
                isInPipMode = isInPipMode,
              )
            }
          }
        }
      }
    }
  }

  if (showAddStreamDialog) {
    AddStreamDialog(
      onDismiss = { showAddStreamDialog = false },
      onConfirm = { url, title ->
        showAddStreamDialog = false
        libraryViewModel.addStream(url, title) { entry ->
          navController.navigate(PlayerRoute(mediaId = entry.id))
        }
      },
    )
  }

  if (showCreatePlaylistDialog) {
    CreatePlaylistDialog(
      onDismiss = { showCreatePlaylistDialog = false },
      onCreate = { name ->
        showCreatePlaylistDialog = false
        libraryViewModel.createPlaylist(name)
      },
    )
  }

  mediaForInfo?.let { entry ->
    MediaInfoDialog(entry = entry, onDismiss = { mediaForInfo = null })
  }

    mediaForPlaylist?.let { entry ->
      AddToPlaylistDialog(
        playlists = libraryState.playlists,
        onSelectPlaylist = { playlistId ->
          libraryViewModel.addToPlaylist(playlistId, entry.id)
          mediaForPlaylist = null
        },
        onCreateNew = {
          mediaForPlaylist = null
          showCreatePlaylistDialog = true
        },
        onDismiss = { mediaForPlaylist = null },
      )
    }

    mediaForImageViewer?.let { entry ->
      val latest = libraryState.allItems.firstOrNull { it.id == entry.id } ?: entry
      ImageViewerDialog(
        entry = latest,
        onToggleFavorite = { libraryViewModel.toggleFavorite(latest) },
        onShowInfo = { mediaForInfo = latest },
        onDismiss = { mediaForImageViewer = null },
      )
    }

    trackMenuTarget?.let { t ->
      MediaActionsSheet(
        title = t.title,
        subtitle = t.mimeType.substringAfter('/', "").uppercase(),
        onDismiss = { trackMenuTarget = null },
        actions =
          buildMediaMenu(t) { action ->
            trackMenuTarget = null
            when (action) {
              MediaMenuAction.PLAY ->
                deviceAudioFiles.firstOrNull { it.contentUri == t.uri }?.let(openAudio)
              else -> onMediaAction(action, t)
            }
          },
      )
    }

    renameTarget?.let { t ->
      var name by remember(t) { mutableStateOf(t.title) }
      AlertDialog(
        onDismissRequest = { renameTarget = null },
        title = { Text("Rename") },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
        confirmButton = {
          TextButton(
            onClick = {
              renameTarget = null
              if (name.isNotBlank()) doRename(t, name.trim(), false)
            }
          ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
      )
    }

    trimTarget?.let { t ->
      var durationMs by remember(t) { mutableStateOf(0L) }
      var range by remember(t) { mutableStateOf(0f..1f) }
      LaunchedEffect(t) {
        durationMs =
          withContext(Dispatchers.IO) {
            runCatching {
                val r = android.media.MediaMetadataRetriever()
                try {
                  r.setDataSource(context, Uri.parse(t.uri))
                  r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
                } finally {
                  r.release()
                }
              }
              .getOrDefault(0L)
          }
      }
      AlertDialog(
        onDismissRequest = { trimTarget = null },
        title = { Text("Cut") },
        text = {
          Column {
            Text(
              "${com.example.encodalplayerpersonal.util.formatDuration((durationMs * range.start).toLong())} – " +
                com.example.encodalplayerpersonal.util.formatDuration((durationMs * range.endInclusive).toLong())
            )
            RangeSlider(value = range, onValueChange = { range = it }, enabled = durationMs > 0)
            Text("Saved as a new file; the original is kept.", style = MaterialTheme.typography.bodySmall)
          }
        },
        confirmButton = {
          TextButton(
            enabled = durationMs > 0,
            onClick = {
              trimTarget = null
              val s0 = (durationMs * range.start).toLong()
              val e0 = (durationMs * range.endInclusive).toLong()
              say("Cutting…")
              scope.launch { handleResult(MediaFileOps.trim(context, t.uri, t.title, s0, e0), null) }
            },
          ) { Text("Cut") }
        },
        dismissButton = { TextButton(onClick = { trimTarget = null }) { Text("Cancel") } },
      )
    }

    if (showLegal) {
      AlertDialog(
        onDismissRequest = { showLegal = false },
        title = { Text("Legal") },
        text = { Text("Encodal Player is open-source software provided as is, without warranty. Media stays on your device; file transfers go directly between devices on your local network.") },
        confirmButton = { TextButton(onClick = { showLegal = false }) { Text("OK") } },
      )
    }

    StartupSplashOverlay(
      visible = showStartupSplash,
      onFinished = { showStartupSplash = false },
    )
  }
}
