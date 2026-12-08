package tw.personal.s26ufiles

import org.junit.Assert.assertEquals
import org.junit.Test
import tw.personal.s26ufiles.domain.FileEntry
import tw.personal.s26ufiles.domain.FileFilterAndSort
import tw.personal.s26ufiles.domain.FileSortField
import tw.personal.s26ufiles.domain.SortOrder

class FileFilterAndSortTest {

    private val entries = listOf(
        FileEntry("/a", "beta.txt", false, 500L, 2_000L, "txt", false, 0),
        FileEntry("/b", "alpha.jpg", false, 2_000L, 1_000L, "jpg", false, 0),
        FileEntry("/c", "FolderZ", true, 0L, 3_000L, "", false, 12),
        FileEntry("/d", "FolderA", true, 0L, 1_500L, "", false, 3),
        FileEntry("/e", ".secret", false, 100L, 5_000L, "secret", true, 0),
    )

    @Test
    fun `keeps folders first and filters hidden and search query`() {
        val visible = FileFilterAndSort.filterAndSort(
            entries = entries,
            query = "",
            showHidden = false,
            sortField = FileSortField.NAME,
            sortOrder = SortOrder.ASC,
        )
        assertEquals(listOf("FolderA", "FolderZ", "alpha.jpg", "beta.txt"), visible.map { it.name })

        val hiddenSearched = FileFilterAndSort.filterAndSort(
            entries = entries,
            query = "sec",
            showHidden = true,
            sortField = FileSortField.NAME,
            sortOrder = SortOrder.ASC,
        )
        assertEquals(listOf(".secret"), hiddenSearched.map { it.name })
    }

    @Test
    fun `sorts descending by size while keeping folders first`() {
        val sorted = FileFilterAndSort.filterAndSort(
            entries = entries,
            query = "",
            showHidden = false,
            sortField = FileSortField.SIZE,
            sortOrder = SortOrder.DESC,
        )
        assertEquals(listOf("FolderZ", "FolderA", "alpha.jpg", "beta.txt"), sorted.map { it.name })
    }
}
