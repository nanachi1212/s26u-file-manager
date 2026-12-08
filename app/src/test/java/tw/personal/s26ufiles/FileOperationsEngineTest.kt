package tw.personal.s26ufiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tw.personal.s26ufiles.domain.ConflictPolicy
import tw.personal.s26ufiles.domain.FileOperationsEngine
import java.io.File

class FileOperationsEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `validates file names and creates folders and files`() {
        val root = tempFolder.newFolder("root")
        assertFalse(FileOperationsEngine.isValidFileName(""))
        assertFalse(FileOperationsEngine.isValidFileName(".."))
        assertFalse(FileOperationsEngine.isValidFileName("a/b"))

        val folderResult = FileOperationsEngine.createFolder(root, "我的資料")
        assertTrue(folderResult.isSuccess)
        assertTrue(File(root, "我的資料").isDirectory)

        val fileResult = FileOperationsEngine.createEmptyFile(root, "readme.txt")
        assertTrue(fileResult.isSuccess)
        assertTrue(File(root, "readme.txt").isFile)
    }

    @Test
    fun `copies and moves nested folders and handles auto-rename conflicts`() {
        val srcDir = tempFolder.newFolder("src")
        val dstDir = tempFolder.newFolder("dst")

        val album = File(srcDir, "Album").apply { mkdirs() }
        File(album, "photo.jpg").writeText("new-bytes")
        File(dstDir, "Album").apply { mkdirs() }.let {
            File(it, "old.jpg").writeText("old-bytes")
        }

        val copySummary = FileOperationsEngine.copyOrMove(
            sources = listOf(album),
            targetDir = dstDir,
            isMove = false,
            conflictPolicy = ConflictPolicy.RENAME_AUTO,
        )
        assertEquals(1, copySummary.succeeded)
        assertEquals(0, copySummary.failed)
        assertTrue(File(dstDir, "Album (1)/photo.jpg").exists())
        assertTrue(album.exists())

        val single = File(srcDir, "note.txt").apply { writeText("hello") }
        val moveSummary = FileOperationsEngine.copyOrMove(
            sources = listOf(single),
            targetDir = dstDir,
            isMove = true,
            conflictPolicy = ConflictPolicy.RENAME_AUTO,
        )
        assertEquals(1, moveSummary.succeeded)
        assertFalse(single.exists())
        assertEquals("hello", File(dstDir, "note.txt").readText())
    }

    @Test
    fun `blocks copying or moving a folder into itself or descendant`() {
        val root = tempFolder.newFolder("parent")
        val child = File(root, "child").apply { mkdirs() }

        val summary = FileOperationsEngine.copyOrMove(
            sources = listOf(root),
            targetDir = child,
            isMove = false,
        )
        assertEquals(1, summary.failed)
        assertTrue(summary.errors.first().contains("自身內部"))
    }

    @Test
    fun `recursive search finds nested matches and respects hidden flag`() {
        val root = tempFolder.newFolder("search")
        val sub = File(root, "docs/2026").apply { mkdirs() }
        File(sub, "invoice_dec.pdf").writeText("pdf")
        File(root, ".hidden_invoice.txt").writeText("secret")

        val noHidden = FileOperationsEngine.searchRecursive(
            rootDir = root,
            query = "invoice",
            includeHidden = false,
        )
        assertEquals(listOf("invoice_dec.pdf"), noHidden.map { it.name })

        val withHidden = FileOperationsEngine.searchRecursive(
            rootDir = root,
            query = "invoice",
            includeHidden = true,
        )
        assertEquals(setOf("invoice_dec.pdf", ".hidden_invoice.txt"), withHidden.map { it.name }.toSet())
    }
}
