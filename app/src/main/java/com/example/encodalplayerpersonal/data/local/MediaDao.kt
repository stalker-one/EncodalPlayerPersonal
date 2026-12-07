package com.example.encodalplayerpersonal.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
  @Query("SELECT * FROM media_entries ORDER BY addedAt DESC")
  fun observeAllMedia(): Flow<List<MediaEntryEntity>>

  @Query("SELECT * FROM media_entries WHERE isStream = 1 ORDER BY lastPlayedAt DESC, addedAt DESC")
  fun observeStreams(): Flow<List<MediaEntryEntity>>

  @Query("SELECT * FROM media_entries WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 20")
  fun observeRecentlyPlayed(): Flow<List<MediaEntryEntity>>

  @Query("SELECT * FROM media_entries WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 1")
  fun observeLastPlayed(): Flow<MediaEntryEntity?>

  @Query("SELECT uri FROM media_entries")
  suspend fun getAllMediaUris(): List<String>

  @Query("SELECT * FROM media_entries WHERE id = :id LIMIT 1")
  suspend fun getMediaById(id: Long): MediaEntryEntity?

  @Query("SELECT * FROM media_entries WHERE uri = :uri LIMIT 1")
  suspend fun getMediaByUri(uri: String): MediaEntryEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertMediaIgnore(entry: MediaEntryEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertMediaAll(entries: List<MediaEntryEntity>): List<Long>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMedia(entry: MediaEntryEntity): Long

  @Query(
    """
    UPDATE media_entries
    SET lastPositionMs = :positionMs,
        durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END,
        lastPlayedAt = :playedAt
    WHERE id = :id
    """
  )
  suspend fun updatePlaybackProgress(
    id: Long,
    positionMs: Long,
    durationMs: Long,
    playedAt: Long = System.currentTimeMillis(),
  )

  @Query("UPDATE media_entries SET isFavorite = :isFavorite WHERE id = :id")
  suspend fun setFavorite(id: Long, isFavorite: Boolean)

  @Query("UPDATE media_entries SET subtitleUri = :subtitleUri, subtitleLabel = :subtitleLabel WHERE id = :id")
  suspend fun setExternalSubtitle(id: Long, subtitleUri: String?, subtitleLabel: String?)

  @Query("DELETE FROM media_entries WHERE id = :id")
  suspend fun deleteMediaById(id: Long)

  @Transaction
  @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
  fun observePlaylistsWithItems(): Flow<List<PlaylistWithItems>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(playlist: PlaylistEntity): Long

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylistById(playlistId: Long)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun addMediaToPlaylist(crossRef: PlaylistMediaCrossRef)

  @Query("DELETE FROM playlist_media_cross_ref WHERE playlistId = :playlistId AND mediaId = :mediaId")
  suspend fun removeMediaFromPlaylist(playlistId: Long, mediaId: Long)
}
