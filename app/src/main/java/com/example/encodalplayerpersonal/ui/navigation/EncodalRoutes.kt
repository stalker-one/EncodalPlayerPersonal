package com.example.encodalplayerpersonal.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object LibraryRoute

@Serializable data object PlaylistsRoute

@Serializable data object StreamsRoute

@Serializable data object SettingsRoute

@Serializable data object TransferRoute

@Serializable data object TransferPickRoute

@Serializable data object MusicRoute

@Serializable data object PrivateRoute

@Serializable data object BinRoute

@Serializable data object StatusRoute

@Serializable data object CloudRoute

@Serializable data object PopupRoute

@Serializable data object ManagerRoute

@Serializable data object MeRoute

@Serializable data object ThemeRoute

@Serializable data object SettingsHomeRoute

@Serializable data class SettingsSectionRoute(val section: String)

@Serializable
data class PlayerRoute(
  val mediaId: Long = -1L,
  val directUri: String? = null,
  val title: String? = null,
  val playlistId: Long = -1L,
  val audio: Boolean = false,
)
