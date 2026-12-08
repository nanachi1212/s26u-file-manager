package tw.personal.s26ufiles.domain

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class TrashedItem(
    val id: String,
    val originalPath: String,
    val originalName: String,
    val trashedName: String,
    val deletedAtMillis: Long,
    val sizeBytes: Long,
    val isDirectory: Boolean,
)

/**
 * Soft-delete Recycle Bin isolated from Samsung MediaStore via `.nomedia`, with JSON index persistence.
 */
class RecycleBinManager(private val trashDir: File) {
    private val indexFile: File
        get() = File(trashDir, INDEX_FILE_NAME)

    fun ensureInitialized() {
        if (!trashDir.exists()) {
            trashDir.mkdirs()
        }
        val nomedia = File(trashDir, ".nomedia")
        if (!nomedia.exists()) {
            try {
                nomedia.createNewFile()
            } catch (_: Throwable) {
            }
        }
    }

    @Synchronized
    fun moveToTrash(sources: List<File>): OperationSummary {
        ensureInitialized()
        val items = loadIndex().toMutableList()
        var succeeded = 0
        var failed = 0
        val errors = mutableListOf<String>()

        for (source in sources) {
            if (!source.exists()) {
                failed++
                errors.add("${source.name}：來源不存在")
                continue
            }
            if (source.canonicalPath.startsWith(trashDir.canonicalPath)) {
                failed++
                errors.add("${source.name}：已在回收桶中")
                continue
            }

            val id = UUID.randomUUID().toString()
            val trashedName = "${id}_${source.name}"
            val dest = File(trashDir, trashedName)
            val size = FileOperationsEngine.computeTotalBytes(source)
            val isDir = source.isDirectory

            val moved = if (source.renameTo(dest)) {
                true
            } else {
                val summary = FileOperationsEngine.copyOrMove(
                    sources = listOf(source),
                    targetDir = trashDir,
                    isMove = true,
                    conflictPolicy = ConflictPolicy.RENAME_AUTO,
                )
                if (summary.succeeded == 1) {
                    val copied = File(trashDir, source.name)
                    if (copied.exists() && copied.renameTo(dest)) true else copied.exists()
                } else {
                    false
                }
            }

            if (moved && dest.exists()) {
                items.add(
                    TrashedItem(
                        id = id,
                        originalPath = source.absolutePath,
                        originalName = source.name,
                        trashedName = dest.name,
                        deletedAtMillis = System.currentTimeMillis(),
                        sizeBytes = size,
                        isDirectory = isDir,
                    ),
                )
                succeeded++
            } else {
                failed++
                errors.add("${source.name}：移至回收桶失敗")
            }
        }

        saveIndex(items)
        return OperationSummary(succeeded = succeeded, failed = failed, errors = errors)
    }

    @Synchronized
    fun listTrashedItems(): List<TrashedItem> {
        ensureInitialized()
        val existing = loadIndex().filter { File(trashDir, it.trashedName).exists() }
        saveIndex(existing)
        return existing.sortedByDescending { it.deletedAtMillis }
    }

    @Synchronized
    fun restoreItem(id: String): Result<File> {
        ensureInitialized()
        val items = loadIndex().toMutableList()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) {
            return Result.failure(IllegalArgumentException("找不到回收桶項目"))
        }
        val item = items[index]
        val trashedFile = File(trashDir, item.trashedName)
        if (!trashedFile.exists()) {
            items.removeAt(index)
            saveIndex(items)
            return Result.failure(IllegalStateException("回收桶檔案已遺失"))
        }

        val originalFile = File(item.originalPath)
        val parentDir = originalFile.parentFile
            ?: return Result.failure(IllegalStateException("無法還原至原始路徑"))
        if (!parentDir.exists() && !parentDir.mkdirs()) {
            return Result.failure(IllegalStateException("無法重建原始資料夾：${parentDir.absolutePath}"))
        }

        val target = FileOperationsEngine.resolveAvailableTarget(parentDir, item.originalName)
        val restored = if (trashedFile.renameTo(target)) {
            true
        } else {
            val copyResult = FileOperationsEngine.copyOrMove(
                sources = listOf(trashedFile),
                targetDir = parentDir,
                isMove = true,
                conflictPolicy = ConflictPolicy.RENAME_AUTO,
            )
            if (copyResult.succeeded == 1) {
                val placed = File(parentDir, trashedFile.name)
                if (placed.exists() && placed != target) {
                    placed.renameTo(target)
                }
                target.exists()
            } else {
                false
            }
        }

        return if (restored) {
            items.removeAt(index)
            saveIndex(items)
            Result.success(target)
        } else {
            Result.failure(IllegalStateException("還原檔案失敗"))
        }
    }

    @Synchronized
    fun deletePermanently(id: String): Boolean {
        ensureInitialized()
        val items = loadIndex().toMutableList()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return false
        val item = items[index]
        val trashedFile = File(trashDir, item.trashedName)
        val deleted = FileOperationsEngine.deleteRecursively(trashedFile)
        if (deleted) {
            items.removeAt(index)
            saveIndex(items)
        }
        return deleted
    }

    @Synchronized
    fun emptyTrash(): Int {
        ensureInitialized()
        val items = loadIndex()
        var deletedCount = 0
        val remaining = mutableListOf<TrashedItem>()
        for (item in items) {
            val file = File(trashDir, item.trashedName)
            if (FileOperationsEngine.deleteRecursively(file)) {
                deletedCount++
            } else {
                remaining.add(item)
            }
        }
        // Clean up any orphan files except .nomedia and trash_index.json.
        trashDir.listFiles()?.forEach { child ->
            if (child.name != ".nomedia" && child.name != INDEX_FILE_NAME && remaining.none { it.trashedName == child.name }) {
                FileOperationsEngine.deleteRecursively(child)
            }
        }
        saveIndex(remaining)
        return deletedCount
    }

    private fun loadIndex(): List<TrashedItem> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val text = indexFile.readText(Charsets.UTF_8)
            val arr = JSONArray(text)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                TrashedItem(
                    id = obj.optString("id"),
                    originalPath = obj.optString("originalPath"),
                    originalName = obj.optString("originalName"),
                    trashedName = obj.optString("trashedName"),
                    deletedAtMillis = obj.optLong("deletedAtMillis"),
                    sizeBytes = obj.optLong("sizeBytes"),
                    isDirectory = obj.optBoolean("isDirectory"),
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveIndex(items: List<TrashedItem>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("originalPath", item.originalPath)
                    put("originalName", item.originalName)
                    put("trashedName", item.trashedName)
                    put("deletedAtMillis", item.deletedAtMillis)
                    put("sizeBytes", item.sizeBytes)
                    put("isDirectory", item.isDirectory)
                },
            )
        }
        val tempFile = File(trashDir, "$INDEX_FILE_NAME.tmp")
        tempFile.writeText(arr.toString(), Charsets.UTF_8)
        if (!tempFile.renameTo(indexFile)) {
            indexFile.writeText(arr.toString(), Charsets.UTF_8)
            tempFile.delete()
        }
    }

    companion object {
        const val DEFAULT_TRASH_FOLDER_NAME = ".S26UFilesTrash"
        private const val INDEX_FILE_NAME = "trash_index.json"
    }
}
