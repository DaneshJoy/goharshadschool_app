package ir.goharshadedu.school.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFileNameResolverTest {

    @Test
    fun `normal filename is preserved`() {
        assertEquals("report-1403.pdf", DownloadFileNameResolver.sanitize("report-1403.pdf"))
    }

    @Test
    fun `path components are stripped`() {
        assertEquals("passwd", DownloadFileNameResolver.sanitize("../../etc/passwd"))
        assertEquals("file.pdf", DownloadFileNameResolver.sanitize("C:\\Users\\test\\file.pdf"))
    }

    @Test
    fun `illegal and control characters are replaced`() {
        val result = DownloadFileNameResolver.sanitize("bad:name*with?chars\u0000.pdf")
        assertEquals("bad_name_with_chars_.pdf", result)
        assertTrue(result.none { it in "\\/:*?\"<>|" || it.isISOControl() })
    }

    @Test
    fun `empty or dot-only names fall back to default`() {
        assertEquals("download", DownloadFileNameResolver.sanitize(null))
        assertEquals("download", DownloadFileNameResolver.sanitize(""))
        assertEquals("download", DownloadFileNameResolver.sanitize("../../"))
        assertEquals("download", DownloadFileNameResolver.sanitize(" .. "))
    }

    @Test
    fun `persian filename is preserved`() {
        assertEquals("فرم-ثبت-نام.pdf", DownloadFileNameResolver.sanitize("فرم-ثبت-نام.pdf"))
    }

    @Test
    fun `long filename is truncated while preserving extension`() {
        val longName = "a".repeat(200) + ".pdf"
        val result = DownloadFileNameResolver.sanitize(longName)
        assertEquals(128, result.length)
        assertTrue(result.endsWith(".pdf"))
    }

    @Test
    fun `long filename without extension is truncated`() {
        val result = DownloadFileNameResolver.sanitize("b".repeat(200))
        assertEquals(128, result.length)
        assertEquals("b".repeat(128), result)
    }
}
