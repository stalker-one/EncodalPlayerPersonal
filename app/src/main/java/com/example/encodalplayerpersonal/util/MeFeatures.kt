package com.example.encodalplayerpersonal.util

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Files hidden inside the app's own storage, behind a PIN (not visible to the gallery). */
object PrivateVault {
  data class Entry(val file: File) {
    val name: String
      get() = file.name
    val sizeBytes: Long
      get() = file.length()
    val uriString: String
      get() = Uri.fromFile(file).toString()
  }

  private fun dir(context: Context): File = File(context.filesDir, "private").also { it.mkdirs() }

  fun hash(pin: String): String =
    MessageDigest.getInstance("SHA-256").digest(("encodal:$pin").toByteArray()).joinToString("") { "%02x".format(it) }

  fun list(context: Context): List<Entry> =
    dir(context).listFiles().orEmpty().filter { it.isFile }.sortedByDescending { it.lastModified() }.map { Entry(it) }

  /** Copies each picked file in, then tries to remove the original. Returns (added, originalsRemoved). */
  suspend fun add(context: Context, uris: List<Uri>): Pair<Int, Int> =
    withContext(Dispatchers.IO) {
      var added = 0
      var removed = 0
      uris.forEach { uri ->
        val name = displayName(context, uri) ?: "file_${System.currentTimeMillis()}"
        var target = File(dir(context), name)
        if (target.exists()) target = File(dir(context), "${System.currentTimeMillis()}_$name")
        val ok =
          runCatching {
              context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { out -> input.copyTo(out, 1 shl 20) }
              } != null
            }
            .getOrDefault(false)
        if (ok) {
          added++
          val gone = runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)
          if (gone) removed++
        } else {
          target.delete()
        }
      }
      added to removed
    }

  /** Moves a file back to the public Download/Encodal folder (Android 10+). */
  suspend fun export(context: Context, entry: Entry): Boolean =
    withContext(Dispatchers.IO) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
      runCatching {
          val resolver = context.contentResolver
          val values =
            ContentValues().apply {
              put(MediaStore.MediaColumns.DISPLAY_NAME, entry.name)
              put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/Encodal")
            }
          val item = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
          resolver.openOutputStream(item)?.use { out -> entry.file.inputStream().use { it.copyTo(out, 1 shl 20) } }
          entry.file.delete()
        }
        .getOrDefault(false)
    }

  fun delete(entry: Entry): Boolean = entry.file.delete()

  private fun displayName(context: Context, uri: Uri): String? =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
      if (it.moveToFirst()) it.getString(0) else null
    }
}

/** MediaStore trash (Android 11+): deleted files wait here and can be restored. */
object RecycleBin {
  val supported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

  data class Item(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val mediaType: Int,
    /** Epoch seconds when the system purges it, or 0. */
    val expiresAtSeconds: Long,
  ) {
    val isVideo: Boolean
      get() = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
    val isImage: Boolean
      get() = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
  }

  suspend fun list(context: Context): List<Item> =
    withContext(Dispatchers.IO) {
      if (!supported) return@withContext emptyList()
      runCatching {
          val args =
            Bundle().apply {
              putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
              putString(
                android.content.ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (1,2,3)",
              )
            }
          val projection =
            arrayOf(
              MediaStore.Files.FileColumns._ID,
              MediaStore.Files.FileColumns.DISPLAY_NAME,
              MediaStore.Files.FileColumns.SIZE,
              MediaStore.Files.FileColumns.MEDIA_TYPE,
              MediaStore.MediaColumns.DATE_EXPIRES,
            )
          val out = mutableListOf<Item>()
          context.contentResolver
            .query(MediaStore.Files.getContentUri("external"), projection, args, null)
            ?.use { c ->
              while (c.moveToNext()) {
                val id = c.getLong(0)
                val type = c.getInt(3)
                val base =
                  when (type) {
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    else -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                  }
                out += Item(ContentUris.withAppendedId(base, id), c.getString(1) ?: "File", c.getLong(2), type, c.getLong(4))
              }
            }
          out.toList()
        }
        .getOrDefault(emptyList())
    }

  /** Moves a file to the bin. The system sheet performs it once the user agrees. */
  fun trash(context: Context, uri: String, consentGranted: Boolean): MediaFileOps.Result {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return MediaFileOps.delete(context, uri, consentGranted)
    return if (consentGranted) {
      MediaFileOps.Result.Done("Moved to Recycle Bin")
    } else {
      MediaFileOps.Result.Needs(
        MediaStore.createTrashRequest(context.contentResolver, listOf(Uri.parse(uri)), true).intentSender
      )
    }
  }

  /** Bulk version of [trash] for multi-select. */
  fun trashMany(context: Context, uris: List<String>, consentGranted: Boolean): MediaFileOps.Result {
    val parsed = uris.map { Uri.parse(it) }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      if (consentGranted) return MediaFileOps.Result.Done("Deleted")
      parsed.forEach { MediaFileOps.delete(context, it.toString(), false) }
      return MediaFileOps.Result.Done("Deleted")
    }
    return if (consentGranted) MediaFileOps.Result.Done("Moved ${parsed.size} items to Recycle Bin")
    else MediaFileOps.Result.Needs(MediaStore.createTrashRequest(context.contentResolver, parsed, true).intentSender)
  }

  fun restore(context: Context, uris: List<Uri>, consentGranted: Boolean): MediaFileOps.Result {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return MediaFileOps.Result.Failed("Requires Android 11+")
    return if (consentGranted) {
      MediaFileOps.Result.Done("Restored")
    } else {
      MediaFileOps.Result.Needs(MediaStore.createTrashRequest(context.contentResolver, uris, false).intentSender)
    }
  }

  fun deleteForever(context: Context, uris: List<Uri>, consentGranted: Boolean): MediaFileOps.Result {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      uris.forEach { MediaFileOps.delete(context, it.toString(), consentGranted) }
      return MediaFileOps.Result.Done("Deleted permanently")
    }
    return if (consentGranted) {
      MediaFileOps.Result.Done("Deleted permanently")
    } else {
      MediaFileOps.Result.Needs(MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender)
    }
  }
}

/** Lists WhatsApp statuses from a folder the user granted, and saves them to the gallery. */
object StatusSaver {
  data class Status(val uri: Uri, val name: String, val mime: String, val sizeBytes: Long, val modified: Long) {
    val isVideo: Boolean
      get() = mime.startsWith("video/")
  }

  private const val PREFS = "encodal_me"
  private const val KEY_TREE = "status_tree"

  fun savedTree(context: Context): Uri? =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TREE, null)?.let(Uri::parse)

  fun saveTree(context: Context, uri: Uri?) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
      if (uri == null) remove(KEY_TREE) else putString(KEY_TREE, uri.toString())
    }.apply()
  }

  /** Where the file picker should start so the user only has to press "Use this folder". */
  fun initialPickerUri(): Uri {
    val path =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses"
      } else {
        "primary:WhatsApp/Media/.Statuses"
      }
    return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", path)
  }

  suspend fun list(context: Context, tree: Uri): List<Status> =
    withContext(Dispatchers.IO) {
      runCatching {
          val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
          val out = mutableListOf<Status>()
          context.contentResolver
            .query(
              children,
              arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
              ),
              null,
              null,
              null,
            )
            ?.use { c ->
              while (c.moveToNext()) {
                val mime = c.getString(2) ?: continue
                if (!mime.startsWith("image/") && !mime.startsWith("video/")) continue
                out += Status(
                  DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)),
                  c.getString(1) ?: "status",
                  mime,
                  c.getLong(3),
                  c.getLong(4),
                )
              }
            }
          out.sortedByDescending { it.modified }
        }
        .getOrDefault(emptyList())
    }

  suspend fun save(context: Context, status: Status): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
          val resolver = context.contentResolver
          val collection =
            if (status.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
          val values =
            ContentValues().apply {
              put(MediaStore.MediaColumns.DISPLAY_NAME, status.name)
              put(MediaStore.MediaColumns.MIME_TYPE, status.mime)
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                  MediaStore.MediaColumns.RELATIVE_PATH,
                  if (status.isVideo) "Movies/Encodal Status" else "Pictures/Encodal Status",
                )
              }
            }
          val item = resolver.insert(collection, values) ?: return@runCatching false
          resolver.openInputStream(status.uri)?.use { input ->
            resolver.openOutputStream(item)?.use { out -> input.copyTo(out, 1 shl 20) }
          }
          true
        }
        .getOrDefault(false)
    }
}
