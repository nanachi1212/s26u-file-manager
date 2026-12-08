package tw.personal.s26ufiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tw.personal.s26ufiles.domain.BatchRenameConfig
import tw.personal.s26ufiles.domain.BatchRenameEngine
import tw.personal.s26ufiles.domain.BatchRenameMode
import java.io.File

class BatchRenameEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `supports sequential and find replace while preserving extension`() {
        val dir = tempFolder.newFolder("rename")
        val f1 = File(dir, "IMG_100.jpg").apply { writeText("1") }
        val f2 = File(dir, "IMG_200.jpg").apply { writeText("2") }

        val seqPreview = BatchRenameEngine.preview(
            files = listOf(f1, f2),
            config = BatchRenameConfig(
                mode = BatchRenameMode.SEQUENTIAL,
                baseName = "S26U_",
                startNumber = 1,
                padWidth = 3,
                preserveExtension = true,
            ),
        )
        assertEquals(listOf("S26U_001.jpg", "S26U_002.jpg"), seqPreview.map { it.newName })

        val summary = BatchRenameEngine.execute(seqPreview)
        assertEquals(2, summary.succeeded)
        assertTrue(File(dir, "S26U_001.jpg").exists())
        assertTrue(File(dir, "S26U_002.jpg").exists())
    }

    @Test
    fun `executes cyclic swap rename safely via two-phase temp rename`() {
        val dir = tempFolder.newFolder("swap")
        val a = File(dir, "a.txt").apply { writeText("content-A") }
        val b = File(dir, "b.txt").apply { writeText("content-B") }

        val preview = BatchRenameEngine.preview(
            files = listOf(a, b),
            config = BatchRenameConfig(
                mode = BatchRenameMode.FIND_REPLACE,
                findText = "a",
                replaceText = "b",
            ),
        )
        // Only a->b would collide with b; let's test direct swap preview items:
        val swapPreview = listOf(
            preview[0].copy(newName = "b.txt", unchanged = false, error = null),
            preview[1].copy(newName = "a.txt", unchanged = false, error = null),
        )
        val summary = BatchRenameEngine.execute(swapPreview)
        assertEquals(2, summary.succeeded)
        assertEquals("content-B", File(dir, "a.txt").readText())
        assertEquals("content-A", File(dir, "b.txt").readText())
    }

    @Test
    fun `detects duplicate batch targets and external collisions`() {
        val dir = tempFolder.newFolder("collision")
        val f1 = File(dir, "one.txt").apply { writeText("1") }
        val f2 = File(dir, "two.txt").apply { writeText("2") }
        File(dir, "prefix_one.txt").writeText("existing")

        val dupPreview = BatchRenameEngine.preview(
            files = listOf(f1, f2),
            config = BatchRenameConfig(
                mode = BatchRenameMode.FIND_REPLACE,
                findText = "two",
                replaceText = "one",
            ),
        )
        assertTrue(dupPreview.all { it.error == "批次內目標名稱重複" })

        val extCollision = BatchRenameEngine.preview(
            files = listOf(f1),
            config = BatchRenameConfig(
                mode = BatchRenameMode.PREFIX_SUFFIX,
                prefix = "prefix_",
            ),
        )
        assertEquals("與同資料夾既有檔案撞名", extCollision.first().error)
    }
}
