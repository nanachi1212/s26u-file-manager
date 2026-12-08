package tw.personal.s26ufiles.domain

import java.util.Locale

/**
 * Filters hidden files/search queries and sorts with directories always placed before files.
 */
object FileFilterAndSort {
    fun filterAndSort(
        entries: List<FileEntry>,
        query: String,
        showHidden: Boolean,
        sortField: FileSortField,
        sortOrder: SortOrder,
    ): List<FileEntry> {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        val filtered = entries.asSequence()
            .filter { showHidden || !it.isHidden }
            .filter { entry ->
                normalizedQuery.isEmpty() ||
                    entry.name.lowercase(Locale.ROOT).contains(normalizedQuery)
            }
            .toList()

        val fieldComparator = Comparator<FileEntry> { a, b ->
            if (a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }

            val baseCmp = when (sortField) {
                FileSortField.NAME -> a.name.lowercase(Locale.ROOT)
                    .compareTo(b.name.lowercase(Locale.ROOT))
                FileSortField.MODIFIED -> a.lastModified.compareTo(b.lastModified)
                FileSortField.SIZE -> {
                    val aMetric = if (a.isDirectory) a.childCount.toLong() else a.sizeBytes
                    val bMetric = if (b.isDirectory) b.childCount.toLong() else b.sizeBytes
                    aMetric.compareTo(bMetric)
                }
                FileSortField.TYPE -> {
                    val extCmp = a.extension.compareTo(b.extension)
                    if (extCmp != 0) extCmp else a.name.lowercase(Locale.ROOT)
                        .compareTo(b.name.lowercase(Locale.ROOT))
                }
            }

            val ordered = if (sortOrder == SortOrder.ASC) baseCmp else -baseCmp
            if (ordered != 0) {
                ordered
            } else {
                a.name.lowercase(Locale.ROOT).compareTo(b.name.lowercase(Locale.ROOT))
            }
        }

        return filtered.sortedWith(fieldComparator)
    }
}
