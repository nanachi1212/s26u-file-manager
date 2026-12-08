package tw.personal.s26ufiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tw.personal.s26ufiles.domain.ArchiveEngine
import tw.personal.s26ufiles.domain.ConflictPolicy
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ArchiveEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `compresses lists and extracts nested folders cleanly`() {
        val srcDir = tempFolder.newFolder("archive_src")
        val folder = File(srcDir, "project").apply { mkdirs() }
        File(folder, "main.txt").writeText("hello s26u")
        File(srcDir, "top.log").writeText("log line")

        val zipFile = File(tempFolder.root, "bundle.zip")
        val compressSummary = ArchiveEngine.compressToZip(
            sources = listOf(folder, File(srcDir, "top.log")),
            outputZip = zipFile,
        )
        assertEquals(2, compressSummary.succeeded)
        assertTrue(zipFile.exists())

        val listed = ArchiveEngine.listZipEntries(zipFile).getOrThrow()
        assertTrue(listed.any { it.entryName == "project/main.txt" })
        assertTrue(listed.any { it.entryName == "top.log" })

        val outDir = tempFolder.newFolder("archive_out")
        val extractSummary = ArchiveEngine.extractZip(
            zipFile = zipFile,
            targetDir = outDir,
            conflictPolicy = ConflictPolicy.RENAME_AUTO,
        )
        assertEquals(2, extractSummary.succeeded)
        assertEquals(0, extractSummary.failed)
        assertEquals("hello s26u", File(outDir, "project/main.txt").readText())
        assertEquals("log line", File(outDir, "top.log").readText())
    }

    @Test
    fun `rejects zip-slip path traversal entries`() {
        val maliciousZip = File(tempFolder.root, "evil.zip")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped.txt"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("safe.txt"))
            zos.write("safe".toByteArray())
            zos.closeEntry()
        }

        val targetDir = tempFolder.newFolder("extract_target")
        val summary = ArchiveEngine.extractZip(
            zipFile = maliciousZip,
            targetDir = targetDir,
        )
        assertEquals(1, summary.failed)
        assertEquals(1, summary.succeeded)
        assertFalse(File(tempFolder.root, "escaped.txt").exists())
        assertTrue(File(targetDir, "safe.txt").exists())
    }
}
