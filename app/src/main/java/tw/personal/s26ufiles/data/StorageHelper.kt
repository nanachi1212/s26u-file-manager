package tw.personal.s26ufiles.data

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import tw.personal.s26ufiles.domain.FolderBookmark
import tw.personal.s26ufiles.domain.RecycleBinManager
import tw.personal.s26ufiles.domain.StorageVolumeInfo
import java.io.File

object StorageHelper {

    fun hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()

    fun getPrimaryStoragePath(): String =
        Environment.getExternalStorageDirectory().absolutePath

    fun getTrashDir(): File =
        File(getPrimaryStoragePath(), RecycleBinManager.DEFAULT_TRASH_FOLDER_NAME)

    fun discoverStorageVolumes(context: Context): List<StorageVolumeInfo> {
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val volumes = mutableListOf<StorageVolumeInfo>()

        val systemVolumes = storageManager?.storageVolumes.orEmpty()
        for (vol in systemVolumes) {
            val dir = vol.directory ?: continue
            if (!dir.exists() || !dir.canRead()) continue
            val (total, free) = readStatFs(dir)
            val label = if (vol.isPrimary) {
                "內部儲存空間"
            } else {
                vol.getDescription(context)?.takeIf { it.isNotBlank() } ?: dir.name
            }
            volumes.add(
                StorageVolumeInfo(
                    name = label,
                    path = dir.absolutePath,
                    totalBytes = total,
                    freeBytes = free,
                    isPrimary = vol.isPrimary,
                ),
            )
        }

        if (volumes.isEmpty()) {
            val primary = Environment.getExternalStorageDirectory()
            val (total, free) = readStatFs(primary)
            volumes.add(
                StorageVolumeInfo(
                    name = "內部儲存空間",
                    path = primary.absolutePath,
                    totalBytes = total,
                    freeBytes = free,
                    isPrimary = true,
                ),
            )
        }
        return volumes.sortedByDescending { it.isPrimary }
    }

    fun getDefaultSamsungShortcuts(): List<FolderBookmark> {
        val root = getPrimaryStoragePath()
        val candidates = listOf(
            "internal" to ("內部儲存" to root),
            "download" to ("下載 (Download)" to "$root/Download"),
            "dcim" to ("相機與相簿 (DCIM)" to "$root/DCIM"),
            "screenshots_dcim" to ("螢幕截圖" to "$root/DCIM/Screenshots"),
            "screenshots_pic" to ("螢幕截圖" to "$root/Pictures/Screenshots"),
            "pictures" to ("圖片 (Pictures)" to "$root/Pictures"),
            "documents" to ("文件 (Documents)" to "$root/Documents"),
            "recordings" to ("錄音 (Recordings)" to "$root/Recordings"),
            "movies" to ("影片 (Movies)" to "$root/Movies"),
        )
        val seenNames = mutableSetOf<String>()
        return candidates.mapNotNull { (id, pair) ->
            val (label, path) = pair
            val file = File(path)
            if (file.exists() && file.isDirectory && seenNames.add(label)) {
                FolderBookmark(id = id, name = label, path = path, isDefault = true)
            } else {
                null
            }
        }
    }

    fun readStatFs(dir: File): Pair<Long, Long> {
        return try {
            val stat = StatFs(dir.absolutePath)
            stat.totalBytes to stat.availableBytes
        } catch (_: Throwable) {
            0L to 0L
        }
    }

    fun getMimeType(file: File): String {
        val ext = file.extension.lowercase()
        if (ext.isEmpty()) return "*/*"
        return when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "md" -> "text/markdown"
            "json" -> "application/json"
            "log" -> "text/plain"
            "zip" -> "application/zip"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        }
    }

    fun isTextLikeFile(file: File): Boolean {
        val ext = file.extension.lowercase()
        return ext in setOf(
            "txt", "log", "json", "xml", "md", "csv", "tsv", "yaml", "yml",
            "properties", "ini", "cfg", "conf", "kt", "java", "py", "js", "ts",
            "html", "css", "sh", "ps1", "bat", "gradle", "kts", "sql",
        )
    }

    fun scanMediaPaths(context: Context, paths: List<String>) {
        if (paths.isEmpty()) return
        try {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                paths.toTypedArray(),
                null,
                null,
            )
        } catch (_: Throwable) {
        }
    }

    fun buildOpenFileIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, getMimeType(file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildShareFilesIntent(context: Context, files: List<File>): Intent? {
        val regularFiles = files.filter { it.exists() && it.isFile }
        if (regularFiles.isEmpty()) return null
        val authority = "${context.packageName}.fileprovider"

        return if (regularFiles.size == 1) {
            val single = regularFiles.first()
            val uri = FileProvider.getUriForFile(context, authority, single)
            Intent(Intent.ACTION_SEND).apply {
                type = getMimeType(single)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val uris = ArrayList<Uri>(regularFiles.map { FileProvider.getUriForFile(context, authority, it) })
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}
