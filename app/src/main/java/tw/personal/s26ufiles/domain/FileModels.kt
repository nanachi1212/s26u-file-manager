package tw.personal.s26ufiles.domain

import java.io.File

data class FileEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
    val isHidden: Boolean,
    val childCount: Int = 0,
) {
    companion object {
        fun fromFile(file: File): FileEntry {
            val isDir = file.isDirectory
            val name = file.name
            val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
            val count = if (isDir) {
                try {
                    file.list()?.size ?: 0
                } catch (_: Throwable) {
                    0
                }
            } else {
                0
            }
            return FileEntry(
                path = file.absolutePath,
                name = name,
                isDirectory = isDir,
                sizeBytes = if (isDir) 0L else file.length(),
                lastModified = file.lastModified(),
                extension = ext,
                isHidden = name.startsWith('.'),
                childCount = count,
            )
        }
    }
}

enum class FileSortField(val label: String) {
    NAME("名稱"),
    MODIFIED("修改時間"),
    SIZE("大小"),
    TYPE("類型"),
}

enum class SortOrder(val label: String) {
    ASC("遞增"),
    DESC("遞減"),
}

enum class ViewMode(val label: String) {
    LIST("清單"),
    GRID("網格"),
}

enum class ConflictPolicy(val label: String) {
    RENAME_AUTO("自動重新命名"),
    OVERWRITE("覆寫"),
    SKIP("略過"),
}

data class OperationProgress(
    val label: String,
    val currentItemName: String,
    val completedItems: Int,
    val totalItems: Int,
    val processedBytes: Long = 0L,
    val totalBytes: Long = 0L,
)

data class OperationSummary(
    val succeeded: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val errors: List<String> = emptyList(),
)

data class StorageVolumeInfo(
    val name: String,
    val path: String,
    val totalBytes: Long,
    val freeBytes: Long,
    val isPrimary: Boolean,
)

data class FolderBookmark(
    val id: String,
    val name: String,
    val path: String,
    val isDefault: Boolean = false,
)
