package tw.personal.s26ufiles.domain

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ZipEntryPreview(
    val entryName: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val compressedSizeBytes: Long,
)

/**
 * Pure-Kotlin ZIP compression, inspection, and Zip-Slip-protected extraction engine.
 */
object ArchiveEngine {
    private const val BUFFER_SIZE = 64 * 1024

    fun listZipEntries(zipFile: File): Result<List<ZipEntryPreview>> {
        if (!zipFile.exists() || !zipFile.isFile) {
            return Result.failure(IllegalArgumentException("找不到 ZIP 檔案"))
        }
        return try {
            val entries = mutableListOf<ZipEntryPreview>()
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entries.add(
                        ZipEntryPreview(
                            entryName = entry.name,
                            isDirectory = entry.isDirectory,
                            sizeBytes = entry.size.coerceAtLeast(0L),
                            compressedSizeBytes = entry.compressedSize.coerceAtLeast(0L),
                        ),
                    )
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            Result.success(entries)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun compressToZip(
        sources: List<File>,
        outputZip: File,
        isCancelled: () -> Boolean = { false },
        onProgress: (OperationProgress) -> Unit = {},
    ): OperationSummary {
        if (sources.isEmpty()) {
            return OperationSummary(failed = 1, errors = listOf("未選取任何壓縮項目"))
        }

        val totalBytes = sources.sumOf { FileOperationsEngine.computeTotalBytes(it) }
        var processedBytes = 0L
        var succeeded = 0
        var failed = 0
        val errors = mutableListOf<String>()

        outputZip.parentFile?.let { parent ->
            if (!parent.exists()) parent.mkdirs()
        }

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZip))).use { zos ->
                for ((index, source) in sources.withIndex()) {
                    if (isCancelled()) {
                        errors.add("使用者已取消壓縮")
                        break
                    }
                    if (!source.exists()) {
                        failed++
                        errors.add("${source.name}：來源不存在")
                        continue
                    }

                    onProgress(
                        OperationProgress(
                            label = "壓縮為 ZIP",
                            currentItemName = source.name,
                            completedItems = index,
                            totalItems = sources.size,
                            processedBytes = processedBytes,
                            totalBytes = totalBytes,
                        ),
                    )

                    addToZip(
                        file = source,
                        entryPath = source.name,
                        zos = zos,
                        isCancelled = isCancelled,
                        onBytesWritten = { written ->
                            processedBytes += written
                            onProgress(
                                OperationProgress(
                                    label = "壓縮為 ZIP",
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
                        errors.add("使用者已取消壓縮")
                        break
                    }
                    succeeded++
                }
            }

            if (isCancelled() || (succeeded == 0 && failed > 0)) {
                outputZip.delete()
            }
        } catch (t: Throwable) {
            outputZip.delete()
            return OperationSummary(
                failed = sources.size,
                errors = listOf("壓縮失敗：${t.message ?: t.javaClass.simpleName}"),
            )
        }

        return OperationSummary(succeeded = succeeded, failed = failed, errors = errors)
    }

    fun extractZip(
        zipFile: File,
        targetDir: File,
        conflictPolicy: ConflictPolicy = ConflictPolicy.RENAME_AUTO,
        isCancelled: () -> Boolean = { false },
        onProgress: (OperationProgress) -> Unit = {},
    ): OperationSummary {
        if (!zipFile.exists() || !zipFile.isFile) {
            return OperationSummary(failed = 1, errors = listOf("找不到 ZIP 檔案"))
        }
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return OperationSummary(failed = 1, errors = listOf("無法建立解壓縮目標資料夾"))
        }

        val targetCanonical = targetDir.canonicalPath
        var succeeded = 0
        var skipped = 0
        var failed = 0
        val errors = mutableListOf<String>()

        try {
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                val buffer = ByteArray(BUFFER_SIZE)
                var entry = zis.nextEntry
                var index = 0
                while (entry != null) {
                    if (isCancelled()) {
                        errors.add("使用者已取消解壓縮")
                        break
                    }

                    val normalizedName = entry.name.replace('\\', '/')
                    val rawDest = File(targetDir, normalizedName)
                    val destCanonical = rawDest.canonicalPath

                    // Strict Zip-Slip traversal protection.
                    if (!destCanonical.startsWith(targetCanonical + File.separator)) {
                        failed++
                        errors.add("安全攔截異常路徑：${entry.name}")
                        zis.closeEntry()
                        entry = zis.nextEntry
                        continue
                    }

                    onProgress(
                        OperationProgress(
                            label = "解壓縮 ZIP",
                            currentItemName = entry.name,
                            completedItems = index,
                            totalItems = index + 1,
                        ),
                    )

                    if (entry.isDirectory) {
                        if (!rawDest.exists() && !rawDest.mkdirs()) {
                            failed++
                            errors.add("無法建立資料夾：${entry.name}")
                        }
                    } else {
                        rawDest.parentFile?.let { parent ->
                            if (!parent.exists()) parent.mkdirs()
                        }

                        val destFile = if (!rawDest.exists()) {
                            rawDest
                        } else {
                            when (conflictPolicy) {
                                ConflictPolicy.RENAME_AUTO -> FileOperationsEngine.resolveAvailableTarget(
                                    rawDest.parentFile ?: targetDir,
                                    rawDest.name,
                                )
                                ConflictPolicy.OVERWRITE -> rawDest
                                ConflictPolicy.SKIP -> null
                            }
                        }

                        if (destFile == null) {
                            skipped++
                        } else {
                            FileOutputStream(destFile).use { fos ->
                                var read = zis.read(buffer)
                                while (read != -1) {
                                    if (isCancelled()) break
                                    fos.write(buffer, 0, read)
                                    read = zis.read(buffer)
                                }
                                fos.flush()
                            }
                            if (isCancelled()) {
                                destFile.delete()
                                errors.add("使用者已取消解壓縮")
                                break
                            }
                            succeeded++
                        }
                    }

                    index++
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (t: Throwable) {
            failed++
            errors.add("解壓縮失敗：${t.message ?: t.javaClass.simpleName}")
        }

        return OperationSummary(
            succeeded = succeeded,
            skipped = skipped,
            failed = failed,
            errors = errors,
        )
    }

    private fun addToZip(
        file: File,
        entryPath: String,
        zos: ZipOutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ) {
        if (isCancelled()) return
        if (file.isDirectory) {
            val dirEntryName = if (entryPath.endsWith("/")) entryPath else "$entryPath/"
            zos.putNextEntry(ZipEntry(dirEntryName))
            zos.closeEntry()
            val children = file.listFiles() ?: return
            for (child in children) {
                if (isCancelled()) return
                addToZip(child, "$entryPath/${child.name}", zos, isCancelled, onBytesWritten)
            }
        } else {
            val entry = ZipEntry(entryPath).apply {
                time = file.lastModified()
            }
            zos.putNextEntry(entry)
            val buffer = ByteArray(BUFFER_SIZE)
            FileInputStream(file).use { fis ->
                var read = fis.read(buffer)
                while (read != -1) {
                    if (isCancelled()) return
                    zos.write(buffer, 0, read)
                    onBytesWritten(read.toLong())
                    read = fis.read(buffer)
                }
            }
            zos.closeEntry()
        }
    }
}
