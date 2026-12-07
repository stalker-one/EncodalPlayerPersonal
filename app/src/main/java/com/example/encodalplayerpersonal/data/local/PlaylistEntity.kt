package com.example.encodalplayerpersonal.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playlist_media_cross_ref",
  primaryKeys = ["playlistId", "mediaId"],
  indices = [Index(value = ["mediaId"])],
)
data class PlaylistMediaCrossRef(
  val playlistId: Long,
  val mediaId: Long,
  val addedAt: Long = System.currentTimeMillis(),
)

data class PlaylistWithItems(
  @Embedded val playlist: PlaylistEntity,
  @Relation(
    parentColumn = "id",
    entityColumn = "id",
    associateBy =
      Junction(
        value = PlaylistMediaCrossRef::class,
        parentColumn = "playlistId",
        entityColumn = "mediaId",
      ),
  )
  val items: List<MediaEntryEntity>,
)
