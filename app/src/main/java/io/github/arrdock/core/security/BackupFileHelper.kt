package io.github.arrdock.core.security

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedBackupFile(
    val name: String,
    val uri: Uri?,
    val file: File?,
    val sizeBytes: Long,
    val modifiedMs: Long
)

/**
 * Zero-permission file-based backup fallback writing directly to Downloads/ArrDock/
 * on Android 10+ via MediaStore.Downloads (or app external files dir on older APIs).
 * Keeps real .json backup files working even on OEM ROMs where SAF DocumentsUI is broken/disabled.
 */
object BackupFileHelper {
    private const val SUBFOLDER = "ArrDock"

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "arrdock-backup-$stamp.json"
    }

    fun saveToDownloads(context: Context, content: String, fileName: String = suggestedFileName()): Result<String> = runCatching {
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create file in Downloads/$SUBFOLDER")
            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Could not open output stream for $fileName")
            val ready = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, ready, null, null)
            "Downloads/$SUBFOLDER/$fileName"
        } else {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
            val dir = File(baseDir, SUBFOLDER).apply { mkdirs() }
            val outFile = File(dir, fileName)
            outFile.writeBytes(bytes)
            outFile.absolutePath
        }
    }

    fun listSavedBackups(context: Context): List<SavedBackupFile> {
        val results = mutableListOf<SavedBackupFile>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val resolver = context.contentResolver
                val projection = arrayOf(
                    MediaStore.Downloads._ID,
                    MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE,
                    MediaStore.Downloads.DATE_MODIFIED,
                    MediaStore.Downloads.RELATIVE_PATH
                )
                val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ? AND ${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
                val args = arrayOf("%$SUBFOLDER%", "%.json")
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    args,
                    "${MediaStore.Downloads.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: continue
                        val size = cursor.getLong(sizeCol)
                        val mod = cursor.getLong(modCol) * 1000L
                        val uri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                        results += SavedBackupFile(name = name, uri = uri, file = null, sizeBytes = size, modifiedMs = mod)
                    }
                }
            }
        }
        // Also check app-specific fallback directory
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val dir = File(baseDir, SUBFOLDER)
        if (dir.isDirectory) {
            dir.listFiles { f -> f.isFile && f.name.endsWith(".json", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { f ->
                    results += SavedBackupFile(
                        name = f.name,
                        uri = null,
                        file = f,
                        sizeBytes = f.length(),
                        modifiedMs = f.lastModified()
                    )
                }
        }
        return results.distinctBy { "${it.name}|${it.sizeBytes}" }.sortedByDescending { it.modifiedMs }
    }

    fun readBackup(context: Context, item: SavedBackupFile): Result<String> = runCatching {
        when {
            item.uri != null -> {
                context.contentResolver.openInputStream(item.uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Could not read ${item.name}")
            }
            item.file != null -> item.file.readText(Charsets.UTF_8)
            else -> error("Invalid backup file reference")
        }
    }
}
