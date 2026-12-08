package tw.personal.s26ufiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tw.personal.s26ufiles.domain.RecycleBinManager
import java.io.File

class RecycleBinManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `moves to trash creates nomedia and restores to original path`() {
        val trashDir = File(tempFolder.root, ".S26UFilesTrash")
        val manager = RecycleBinManager(trashDir)

        val workDir = tempFolder.newFolder("work")
        val doc = File(workDir, "report.txt").apply { writeText("important") }

        val moveSummary = manager.moveToTrash(listOf(doc))
        assertEquals(1, moveSummary.succeeded)
        assertFalse(doc.exists())
        assertTrue(File(trashDir, ".nomedia").exists())

        val trashed = manager.listTrashedItems()
        assertEquals(1, trashed.size)
        assertEquals("report.txt", trashed.first().originalName)

        // Delete original parent directory to verify restore recreates it.
        workDir.delete()
        val restored = manager.restoreItem(trashed.first().id)
        assertTrue(restored.isSuccess)
        assertEquals("important", restored.getOrThrow().readText())
        assertTrue(manager.listTrashedItems().isEmpty())
    }

    @Test
    fun `deletes permanently and empties trash`() {
        val trashDir = File(tempFolder.root, ".S26UFilesTrash2")
        val manager = RecycleBinManager(trashDir)
        val workDir = tempFolder.newFolder("work2")
        val f1 = File(workDir, "a.bin").apply { writeText("1") }
        val f2 = File(workDir, "b.bin").apply { writeText("2") }

        manager.moveToTrash(listOf(f1, f2))
        val items = manager.listTrashedItems()
        assertEquals(2, items.size)

        assertTrue(manager.deletePermanently(items.first().id))
        assertEquals(1, manager.listTrashedItems().size)

        val emptied = manager.emptyTrash()
        assertEquals(1, emptied)
        assertTrue(manager.listTrashedItems().isEmpty())
        assertTrue(File(trashDir, ".nomedia").exists())
    }
}
