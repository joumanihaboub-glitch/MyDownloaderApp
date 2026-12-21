package com.joumani.mydownloaderapp

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class DownloadRecord(
    val id: String = UUID.randomUUID().toString(),
    val sourcePage: String,
    val mediaUrl: String,
    var fileName: String,
    var status: String = "queued",
    var progress: Int = 0,
    var localUri: String? = null,
    var createdAt: Long = System.currentTimeMillis(),
    var downloadId: Long = -1L
)

object DownloadStoreHolder {
    val store = DownloadStore()
}

class DownloadStore {
    companion object {
        private const val PREFS_NAME = "focus_android_downloads"
        private const val STORAGE_KEY = "focus.downloads.v1"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }

    val items: MutableList<DownloadRecord> = mutableListOf()
    private var errorMessage: String? = null
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(STORAGE_KEY, null) ?: return

        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val local = o.optString("localUri")
                items.add(
                    DownloadRecord(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        sourcePage = o.optString("sourcePage"),
                        mediaUrl = o.optString("mediaUrl"),
                        fileName = o.optString("fileName", "video.mp4"),
                        status = o.optString("status", "queued"),
                        progress = o.optInt("progress", 0),
                        localUri = if (local.isBlank()) null else local,
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        downloadId = o.optLong("downloadId", -1L)
                    )
                )
            }
        } catch (_: Exception) {
            items.clear()
        }
    }

    fun consumeError(): String? {
        val value = errorMessage
        errorMessage = null
        return value
    }

    fun downloadsFolder(context: Context): String {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "Download")
        if (!dir.exists()) dir.mkdirs()
        return dir.absolutePath
    }

    fun enqueue(context: Context, pageUrl: String, mediaUrl: String, suggestedName: String? = null) {
        load(context)
        val parsed = Uri.parse(mediaUrl)
        if (parsed.scheme != "http" && parsed.scheme != "https") {
            errorMessage = "الرابط غير صالح"
            return
        }

        val alreadyActive = items.any {
            it.mediaUrl == mediaUrl && (it.status == "queued" || it.status == "downloading")
        }
        if (alreadyActive) {
            errorMessage = "هذا الملف قيد التحميل بالفعل"
            return
        }

        val folder = File(downloadsFolder(context))
        val finalName = uniqueName(folder, fileNameFrom(mediaUrl, suggestedName))
        val item = DownloadRecord(
            sourcePage = pageUrl,
            mediaUrl = mediaUrl,
            fileName = finalName,
            status = "queued"
        )
        items.add(0, item)

        try {
            val request = DownloadManager.Request(parsed)
            request.setTitle(finalName)
            request.setDescription(if (pageUrl.isBlank()) "تنزيل مباشر" else "من: $pageUrl")
            request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            request.setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                finalName
            )
            request.addRequestHeader("User-Agent", USER_AGENT)
            if (pageUrl.isNotBlank()) request.addRequestHeader("Referer", pageUrl)
            val mime = mimeTypeFor(finalName)
            if (mime != "*/*") request.setMimeType(mime)

            item.downloadId = manager(context).enqueue(request)
            item.status = "downloading"
        } catch (e: Exception) {
            item.status = "failed"
            errorMessage = e.message ?: "فشل بدء التحميل"
        }
        save(context)
    }

    fun refresh(context: Context): Boolean {
        load(context)
        val active = items.filter { it.status == "queued" || it.status == "downloading" }
        val ids = active.map { it.downloadId }.filter { it > 0 }.toLongArray()
        if (ids.isEmpty()) return false

        val query = DownloadManager.Query().setFilterById(*ids)
        val cursor = manager(context).query(query) ?: return false
        var changed = false

        cursor.use { c ->
            val idIndex = c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
            val statusIndex = c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
            val bytesIndex = c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalIndex = c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val localIndex = c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)
            val reasonIndex = c.getColumnIndex(DownloadManager.COLUMN_REASON)

            while (c.moveToNext()) {
                val downloadId = c.getLong(idIndex)
                val item = items.firstOrNull { it.downloadId == downloadId } ?: continue
                val status = c.getInt(statusIndex)
                val total = c.getLong(totalIndex)
                val bytes = c.getLong(bytesIndex)
                val local = if (localIndex >= 0 && !c.isNull(localIndex)) c.getString(localIndex) else null

                val nextStatus: String
                val nextProgress: Int
                when (status) {
                    DownloadManager.STATUS_PENDING -> {
                        nextStatus = "queued"
                        nextProgress = 0
                    }

                    DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED -> {
                        nextStatus = "downloading"
                        nextProgress = if (total > 0) ((bytes * 100) / total).toInt().coerceIn(0, 99) else 1
                    }

                    DownloadManager.STATUS_SUCCESSFUL -> {
                        nextStatus = "completed"
                        nextProgress = 100
                    }

                    DownloadManager.STATUS_FAILED -> {
                        nextStatus = "failed"
                        nextProgress = item.progress
                        val reason = if (reasonIndex >= 0) c.getInt(reasonIndex) else -1
                        errorMessage = when (reason) {
                            DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "الملف موجود بالفعل"
                            DownloadManager.ERROR_INSUFFICIENT_SPACE -> "المساحة غير كافية"
                            DownloadManager.ERROR_DEVICE_NOT_FOUND -> "الجهاز غير متصل"
                            DownloadManager.ERROR_HTTP_DATA_ERROR -> "تعذر قراءة بيانات التحميل"
                            DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "التحليلات كثيرة جداً"
                            else -> "فشل التحميل"
                        }
                    }

                    else -> {
                        nextStatus = item.status
                        nextProgress = item.progress
                    }
                }

                val nextUri = if (!local.isNullOrBlank()) local else item.localUri
                if (item.status != nextStatus || item.progress != nextProgress || item.localUri != nextUri) {
                    item.status = nextStatus
                    item.progress = nextProgress
                    item.localUri = nextUri
                    changed = true
                }
            }
        }

        if (changed) save(context)
        return changed
    }

    fun delete(context: Context, id: String) {
        load(context)
        val item = items.firstOrNull { it.id == id } ?: return
        if (item.downloadId > 0) {
            try {
                manager(context).remove(item.downloadId)
            } catch (_: Exception) {
            }
        }
        val raw = item.localUri
        if (!raw.isNullOrBlank()) {
            try {
                val uri = Uri.parse(raw)
                if (uri.scheme == "file") {
                    val path = uri.path
                    if (!path.isNullOrBlank()) File(path).delete()
                } else {
                    context.contentResolver.delete(uri, null, null)
                }
            } catch (_: Exception) {
            }
        }
        items.remove(item)
        save(context)
    }

    fun clearAll(context: Context) {
        load(context)
        items.toList().forEach { delete(context, it.id) }
    }

    fun uriFor(context: Context, item: DownloadRecord): Uri? {
        val raw = item.localUri ?: return null
        val parsed = Uri.parse(raw)
        if (parsed.scheme == "file") {
            val path = parsed.path ?: return null
            return try {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        return parsed
    }

    fun mimeTypeFor(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when (ext) {
                "m3u8" -> "application/vnd.apple.mpegurl"
                "ts" -> "video/mp2t"
                else -> "*/*"
            }
    }

    private fun manager(context: Context): DownloadManager =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private fun fileNameFrom(mediaUrl: String, suggestedName: String?): String {
        val raw = suggestedName?.takeIf { it.isNotBlank() }
            ?: Uri.parse(mediaUrl).lastPathSegment
            ?: "video-${System.currentTimeMillis()}.mp4"
        return sanitizeFileName(raw)
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name
            .replace(Regex("""[\\/:*?"<>|]"""), "-")
            .trim()
            .ifBlank { "video-${System.currentTimeMillis()}.mp4" }
        return if (cleaned.contains('.')) cleaned else "$cleaned.mp4"
    }

    private fun uniqueName(folder: File, name: String): String {
        folder.mkdirs()
        if (!File(folder, name).exists()) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        for (i in 1..999) {
            val candidate = "$base-$i$ext"
            if (!File(folder, candidate).exists()) return candidate
        }
        return "$base-${System.currentTimeMillis()}$ext"
    }

    private fun save(context: Context) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("sourcePage", item.sourcePage)
                    put("mediaUrl", item.mediaUrl)
                    put("fileName", item.fileName)
                    put("status", item.status)
                    put("progress", item.progress)
                    put("localUri", item.localUri ?: "")
                    put("createdAt", item.createdAt)
                    put("downloadId", item.downloadId)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(STORAGE_KEY, array.toString())
            .apply()
    }
}
