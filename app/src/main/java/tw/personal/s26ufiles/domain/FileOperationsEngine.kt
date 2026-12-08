package tw.personal.s26ufiles.domain

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Core pure-Kotlin local filesystem engine: listing, create, rename, copy/move, and recursive search.
 */
object FileOperationsEngine {
    private const val BUFFER_SIZE = 64 * 1024

    fun listDirectory(dir: File): List<FileEntry> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val children = dir.listFiles() ?: return emptyList()
        return children.map { FileEntry.fromFile(it) }
    }

    fun isValidFileName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.isNotEmpty() &&
            trimmed != "." &&
            trimmed != ".." &&
            !trimmed.contains('/') &&
            !trimmed.contains('\\') &&
            !trimmed.contains('\u0000')
    }

    fun createFolder(parentDir: File, name: String): Result<File> {
        val cleanName = name.trim()
        if (!isValidFileName(cleanName)) {
            return Result.failure(IllegalArgumentException("資料夾名稱無效"))
        }
        val target = File(parentDir, cleanName)
        if (target.exists()) {
            return Result.failure(IllegalStateException("同名檔案或資料夾已存在"))
        }
        return if (target.mkdirs()) {
            Result.success(target)
        } else {
            Result.failure(IllegalStateException("無法建立資料夾：$cleanName"))
        }
    }

    fun createEmptyFile(parentDir: File, name: String): Result<File> {
        val cleanName = name.trim()
        if (!isValidFileName(cleanName)) {
            return Result.failure(IllegalArgumentException("檔案名稱無效"))
        }
        val target = File(parentDir, cleanName)
        if (target.exists()) {
            return Result.failure(IllegalStateException("同名檔案或資料夾已存在"))
        }
        return try {
            if (target.createNewFile()) {
                Result.success(target)
            } else {
                Result.failure(IllegalStateException("無法建立檔案：$cleanName"))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun renameSingle(source: File, newName: String): Result<File> {
        val cleanName = newName.trim()
        if (!isValidFileName(cleanName)) {
            return Result.failure(IllegalArgumentException("名稱格式無效"))
        }
        val parent = source.parentFile
            ?: return Result.failure(IllegalStateException("找不到上層目錄"))
        if (!source.exists()) {
            return Result.failure(IllegalStateException("來源項目不存在"))
        }
        if (source.name == cleanName) {
            return Result.success(source)
        }
        val dest = File(parent, cleanName)
        if (dest.exists()) {
            return Result.failure(IllegalStateException("目標名稱已存在：$cleanName"))
        }
        return if (source.renameTo(dest)) {
            Result.success(dest)
        } else {
            Result.failure(IllegalStateException("重新命名失敗"))
        }
    }

    fun copyOrMove(
        sources: List<File>,
        targetDir: File,
        isMove: Boolean,
        conflictPolicy: ConflictPolicy = ConflictPolicy.RENAME_AUTO,
        isCancelled: () -> Boolean = { false },
        onProgress: (OperationProgress) -> Unit = {},
    ): OperationSummary {
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return OperationSummary(failed = sources.size, errors = listOf("無法建立目標資料夾"))
        }
        val targetCanonical = targetDir.canonicalPath
        val totalBytes = sources.sumOf { computeTotalBytes(it) }
        var processedBytes = 0L
        var succeeded = 0
        var skipped = 0
        var failed = 0
        val errors = mutableListOf<String>()
        val label = if (isMove) "搬移檔案" else "複製檔案"

        for ((index, source) in sources.withIndex()) {
            if (isCancelled()) {
                errors.add("使用者已取消操作")
                break
            }

            onProgress(
                OperationProgress(
                    label = label,
                    currentItemName = source.name,
                    completedItems = index,
                    totalItems = sources.size,
                    processedBytes = processedBytes,
                    totalBytes = totalBytes,
                ),
            )

            if (!source.exists()) {
                failed++
                errors.add("${source.name}：來源不存在")
                continue
            }

            val sourceCanonical = source.canonicalPath
            if (source.isDirectory && (
                    targetCanonical == sourceCanonical ||
                        targetCanonical.startsWith(sourceCanonical + File.separator)
                    )
            ) {
                failed++
                errors.add("${source.name}：無法將資料夾複製或搬移到自身內部")
                continue
            }

            if (isMove && source.parentFile?.canonicalPath == targetCanonical) {
                skipped++
                continue
            }

            val dest = resolveTargetForConflict(targetDir, source.name, conflictPolicy)
            if (dest == null) {
                skipped++
                continue
            }

            if (conflictPolicy == ConflictPolicy.OVERWRITE && dest.exists()) {
                if (dest.canonicalPath == sourceCanonical) {
                    skipped++
                    continue
                }
                if (!deleteRecursively(dest)) {
                    failed++
                    errors.add("${source.name}：無法覆寫既有目標")
                    continue
                }
            }

            if (isMove && source.renameTo(dest)) {
                succeeded++
                processedBytes += computeTotalBytes(dest)
                continue
            }

            try {
                copyNode(
                    source = source,
                    dest = dest,
                    isCancelled = isCancelled,
                    onBytesCopied = { chunk ->
                        processedBytes += chunk
                        onProgress(
                            OperationProgress(
                                label = label,
                                currentItemName = source.name,
                                completedItems = index,
                                totalItems = sources.size,
                                processedBytes = processedBytes,
                                totalBytes = totalBytes,
                            ),
                        )
                    },
                )
                if (isCancelled()) {
                    deleteRecursively(dest)
                    errors.add("使用者已取消操作")
                    break
                }
                if (isMove) {
                    if (!deleteRecursively(source)) {
                        failed++
                        errors.add("${source.name}：已複製但無法刪除來源")
                        continue
                    }
                }
                succeeded++
            } catch (t: Throwable) {
                if (!isMove) {
                    deleteRecursively(dest)
                }
                failed++
                errors.add("${source.name}：${t.message ?: t.javaClass.simpleName}")
            }
        }

        onProgress(
            OperationProgress(
                label = label,
                currentItemName = "",
                completedItems = sources.size,
                totalItems = sources.size,
                processedBytes = processedBytes,
                totalBytes = totalBytes,
            ),
        )

        return OperationSummary(
            succeeded = succeeded,
            skipped = skipped,
            failed = failed,
            errors = errors,
        )
    }

    fun deletePermanently(targets: List<File>): OperationSummary {
        var succeeded = 0
        var failed = 0
        val errors = mutableListOf<String>()
        for (target in targets) {
            if (!target.exists()) {
                failed++
                errors.add("${target.name}：項目不存在")
                continue
            }
            if (deleteRecursively(target)) {
                succeeded++
            } else {
                failed++
                errors.add("${target.name}：刪除失敗")
            }
        }
        return OperationSummary(succeeded = succeeded, failed = failed, errors = errors)
    }

    fun searchRecursive(
        rootDir: File,
        query: String,
        includeHidden: Boolean,
        maxResults: Int = 500,
        isCancelled: () -> Boolean = { false },
    ): List<FileEntry> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty() || !rootDir.exists() || !rootDir.isDirectory) return emptyList()

        val results = mutableListOf<FileEntry>()
        val queue = ArrayDeque<File>()
        queue.addLast(rootDir)

        while (queue.isNotEmpty() && results.size < maxResults && !isCancelled()) {
            val current = queue.removeFirst()
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (isCancelled() || results.size >= maxResults) break
                val hidden = child.name.startsWith('.')
                if (!includeHidden && hidden) continue

                if (child.name.lowercase().contains(needle)) {
                    results.add(FileEntry.fromFile(child))
                }
                if (child.isDirectory) {
                    queue.addLast(child)
                }
            }
        }
        return results
    }

    fun resolveAvailableTarget(targetDir: File, desiredName: String): File {
        val candidate = File(targetDir, desiredName)
        if (!candidate.exists()) return candidate

        val dotIndex = desiredName.lastIndexOf('.')
        val hasExt = dotIndex > 0 && dotIndex < desiredName.length - 1
        val stem = if (hasExt) desiredName.substring(0, dotIndex) else desiredName
        val ext = if (hasExt) desiredName.substring(dotIndex) else ""

        var counter = 1
        while (true) {
            val numbered = File(targetDir, "$stem ($counter)$ext")
            if (!numbered.exists()) return numbered
            counter++
        }
    }

    fun deleteRecursively(file: File): Boolean {
        if (!file.exists()) return true
        if (file.isDirectory) {
            val children = file.listFiles()
            if (children != null) {
                for (child in children) {
                    if (!deleteRecursively(child)) return false
                }
            }
        }
        return file.delete()
    }

    fun computeTotalBytes(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.addLast(file)
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory) stack.addLast(child) else total += child.length()
            }
        }
        return total
    }

    private fun resolveTargetForConflict(
        targetDir: File,
        name: String,
        policy: ConflictPolicy,
    ): File? {
        val direct = File(targetDir, name)
        if (!direct.exists()) return direct
        return when (policy) {
            ConflictPolicy.RENAME_AUTO -> resolveAvailableTarget(targetDir, name)
            ConflictPolicy.OVERWRITE -> direct
            ConflictPolicy.SKIP -> null
        }
    }

    private fun copyNode(
        source: File,
        dest: File,
        isCancelled: () -> Boolean,
        onBytesCopied: (Long) -> Unit,
    ) {
        if (source.isDirectory) {
            if (!dest.exists() && !dest.mkdirs()) {
                throw IllegalStateException("無法建立資料夾：${dest.name}")
            }
            val children = source.listFiles() ?: return
            for (child in children) {
                if (isCancelled()) return
                copyNode(child, File(dest, child.name), isCancelled, onBytesCopied)
            }
        } else {
            dest.parentFile?.let { parent ->
                if (!parent.exists()) parent.mkdirs()
            }
            val buffer = ByteArray(BUFFER_SIZE)
            FileInputStream(source).use { input ->
                FileOutputStream(dest).use { output ->
                    var read = input.read(buffer)
                    while (read != -1) {
                        if (isCancelled()) return
                        output.write(buffer, 0, read)
                        onBytesCopied(read.toLong())
                        read = input.read(buffer)
                    }
                    output.flush()
                }
            }
            val lastMod = source.lastModified()
            if (lastMod > 0L) {
                dest.setLastModified(lastMod)
            }
        }
    }
}
