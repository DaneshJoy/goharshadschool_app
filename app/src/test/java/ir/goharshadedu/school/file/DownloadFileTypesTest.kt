package ir.goharshadedu.school.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFileTypesTest {

    private val extensionMap = mapOf(
        "pdf" to "application/pdf",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "png" to "image/png",
    )

    private val mapper: (String) -> String? = { extensionMap[it] }

    @Test
    fun `specific mime type is normalized`() {
        assertEquals("application/pdf", DownloadFileTypes.normalizeMimeType("Application/PDF"))
        assertEquals("text/plain", DownloadFileTypes.normalizeMimeType("text/plain; charset=utf-8"))
    }

    @Test
    fun `generic and blank mime types are rejected`() {
        assertNull(DownloadFileTypes.normalizeMimeType(null))
        assertNull(DownloadFileTypes.normalizeMimeType(""))
        assertNull(DownloadFileTypes.normalizeMimeType("application/octet-stream"))
        assertNull(DownloadFileTypes.normalizeMimeType("binary/octet-stream"))
        assertNull(DownloadFileTypes.normalizeMimeType("application/force-download"))
    }

    @Test
    fun `extension extraction handles normal and invalid names`() {
        assertEquals("pdf", DownloadFileTypes.extensionOf("file.PDF"))
        assertEquals("gz", DownloadFileTypes.extensionOf("archive.tar.gz"))
        assertNull(DownloadFileTypes.extensionOf("README"))
        assertNull(DownloadFileTypes.extensionOf(".hidden"))
        assertNull(DownloadFileTypes.extensionOf("file."))
        assertNull(DownloadFileTypes.extensionOf(null))
    }

    @Test
    fun `documents are detected by mime type`() {
        assertTrue(DownloadFileTypes.isDocument("application/pdf", null))
        assertTrue(DownloadFileTypes.isDocument("text/plain; charset=utf-8", "notes.txt"))
        assertTrue(
            DownloadFileTypes.isDocument(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "letter.docx",
            ),
        )
    }

    @Test
    fun `documents are detected by filename when mime is missing or generic`() {
        assertTrue(DownloadFileTypes.isDocument(null, "form.pdf"))
        assertTrue(DownloadFileTypes.isDocument("application/octet-stream", "form.PDF"))
        assertTrue(DownloadFileTypes.isDocument("application/force-download", "report.docx"))
    }

    @Test
    fun `non document files are not auto opened`() {
        assertFalse(DownloadFileTypes.isDocument("application/zip", "archive.zip"))
        assertFalse(DownloadFileTypes.isDocument("image/png", "image.png"))
        assertFalse(DownloadFileTypes.isDocument(null, "file"))
    }

    @Test
    fun `reported specific mime type takes precedence`() {
        assertEquals(
            "application/pdf",
            DownloadFileTypes.resolveMimeType("application/pdf", "file.bin", mapper),
        )
    }

    @Test
    fun `generic or missing mime type is inferred from filename`() {
        assertEquals(
            "application/pdf",
            DownloadFileTypes.resolveMimeType("application/octet-stream", "form.pdf", mapper),
        )
        assertEquals(
            "image/png",
            DownloadFileTypes.resolveMimeType(null, "logo.png", mapper),
        )
    }

    @Test
    fun `unknown extension with generic mime returns null`() {
        assertNull(DownloadFileTypes.resolveMimeType("application/octet-stream", "file.bin", mapper))
        assertNull(DownloadFileTypes.resolveMimeType(null, null, mapper))
    }
}
