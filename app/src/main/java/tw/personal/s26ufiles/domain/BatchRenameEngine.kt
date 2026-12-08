package tw.personal.s26ufiles.domain

import java.io.File
import java.util.UUID

enum class BatchRenameMode(val label: String) {
    FIND_REPLACE("尋找取代"),
    PREFIX_SUFFIX("前後綴"),
    SEQUENTIAL("流水號"),
}

data class BatchRenameConfig(
    val mode: BatchRenameMode = BatchRenameMode.FIND_REPLACE,
    val findText: String = "",
    val replaceText: String = "",
    val useRegex: Boolean = false,
    val ignoreCase: Boolean = true,
    val prefix: String = "",
    val suffix: String = "",
    val baseName: String = "檔案_",
    val startNumber: Int = 1,
    val padWidth: Int = 3,
    val preserveExtension: Boolean = true,
)

data class RenamePreviewItem(
    val source: File,
    val originalName: String,
    val newName: String,
    val unchanged: Boolean,
    val error: String? = null,
)

/**
 * Live-preview batch renaming engine with collision detection and two-phase swap safety.
 */
object BatchRenameEngine {

    fun preview(files: List<File>, config: BatchRenameConfig): List<RenamePreviewItem> {
        if (files.isEmpty()) return emptyList()

        val regex = if (config.mode == BatchRenameMode.FIND_REPLACE && config.useRegex && config.findText.isNotEmpty()) {
            try {
                val options = if (config.ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
                Regex(config.findText, options)
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
        val regexInvalid = config.mode == BatchRenameMode.FIND_REPLACE &&
            config.useRegex &&
            config.findText.isNotEmpty() &&
            regex == null

        val batchSourcePaths = files.map { it.absolutePath }.toSet()

        val rawCandidates = files.mapIndexed { index, file ->
            val original = file.name
            if (regexInvalid) {
                return@mapIndexed RenamePreviewItem(
                    source = file,
                    originalName = original,
                    newName = original,
                    unchanged = true,
                    error = "正規表示式語法錯誤",
                )
            }

            val split = splitName(original, isDirectory = file.isDirectory, preserveExtension = config.preserveExtension)
            val newStem = when (config.mode) {
                BatchRenameMode.FIND_REPLACE -> {
                    if (config.findText.isEmpty()) {
                        split.first
                    } else if (regex != null) {
                        regex.replace(split.first, config.replaceText)
                    } else {
                        split.first.replace(config.findText, config.replaceText, ignoreCase = config.ignoreCase)
                    }
                }
                BatchRenameMode.PREFIX_SUFFIX -> "${config.prefix}${split.first}${config.suffix}"
                BatchRenameMode.SEQUENTIAL -> {
                    val num = (config.startNumber + index).toString().padStart(config.padWidth.coerceIn(1, 8), '0')
                    "${config.baseName}$num"
                }
            }

            val candidateName = (newStem + split.second).trim()
            val syntaxError = when {
                !FileOperationsEngine.isValidFileName(candidateName) -> "名稱無效或包含非法字元"
                else -> null
            }

            RenamePreviewItem(
                source = file,
                originalName = original,
                newName = candidateName,
                unchanged = candidateName == original,
                error = syntaxError,
            )
        }

        // Detect duplicate target paths inside the same parent directory.
        val targetPathCounts = rawCandidates
            .filter { it.error == null }
            .groupingBy { item ->
                val parent = item.source.parentFile?.absolutePath.orEmpty()
                "$parent${File.separator}${item.newName}"
            }
            .eachCount()

        return rawCandidates.map { item ->
            if (item.error != null) return@map item
            val parent = item.source.parentFile
            val targetPath = "${parent?.absolutePath.orEmpty()}${File.separator}${item.newName}"
            val duplicateInBatch = (targetPathCounts[targetPath] ?: 0) > 1
            val collidesOutsideBatch = !item.unchanged && parent != null && run {
                val targetFile = File(parent, item.newName)
                targetFile.exists() && targetFile.absolutePath !in batchSourcePaths
            }
            when {
                duplicateInBatch -> item.copy(error = "批次內目標名稱重複")
                collidesOutsideBatch -> item.copy(error = "與同資料夾既有檔案撞名")
                else -> item
            }
        }
    }

    fun execute(previewItems: List<RenamePreviewItem>): OperationSummary {
        val errors = mutableListOf<String>()
        val blocking = previewItems.filter { it.error != null }
        if (blocking.isNotEmpty()) {
            return OperationSummary(
                failed = blocking.size,
                errors = blocking.map { "${it.originalName}：${it.error}" },
            )
        }

        val actionable = previewItems.filter { !it.unchanged }
        if (actionable.isEmpty()) {
            return OperationSummary(skipped = previewItems.size)
        }

        val batchToken = UUID.randomUUID().toString().take(8)
        val tempMappings = mutableListOf<Pair<File, RenamePreviewItem>>()
        var failed = 0

        // Phase 1: Rename actionable sources to unique temporary names to allow swaps safely.
        for ((index, item) in actionable.withIndex()) {
            val parent = item.source.parentFile
            if (parent == null || !item.source.exists()) {
                failed++
                errors.add("${item.originalName}：找不到來源")
                continue
            }
            val tempFile = File(parent, "__s26u_tmp_${batchToken}_${index}_${item.originalName}")
            if (item.source.renameTo(tempFile)) {
                tempMappings.add(tempFile to item)
            } else {
                failed++
                errors.add("${item.originalName}：暫存重新命名失敗")
            }
        }

        // Phase 2: Rename temporary files to final names.
        var succeeded = 0
        for ((tempFile, item) in tempMappings) {
            val parent = tempFile.parentFile!!
            val finalFile = File(parent, item.newName)
            if (!finalFile.exists() && tempFile.renameTo(finalFile)) {
                succeeded++
            } else {
                // Attempt rollback to original name if final rename failed.
                val rollback = File(parent, item.originalName)
                if (!rollback.exists()) {
                    tempFile.renameTo(rollback)
                }
                failed++
                errors.add("${item.originalName} -> ${item.newName}：重新命名失敗")
            }
        }

        return OperationSummary(
            succeeded = succeeded,
            skipped = previewItems.size - actionable.size,
            failed = failed,
            errors = errors,
        )
    }

    private fun splitName(
        name: String,
        isDirectory: Boolean,
        preserveExtension: Boolean,
    ): Pair<String, String> {
        if (isDirectory || !preserveExtension) return name to ""
        val dotIdx = name.lastIndexOf('.')
        return if (dotIdx > 0 && dotIdx < name.length - 1) {
            name.substring(0, dotIdx) to name.substring(dotIdx)
        } else {
            name to ""
        }
    }
}
