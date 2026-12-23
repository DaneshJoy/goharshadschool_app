package ir.goharshadedu.school.file

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class FileChooserMimeTypesTest {

    private val extensionMap = mapOf(
        "pdf" to "application/pdf",
        "jpg" to "image/jpeg",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    )

    private val mapper: (String) -> String? = { extensionMap[it] }

    @Test
    fun `missing accept types default to wildcard`() {
        assertArrayEquals(arrayOf("*/*"), FileChooserMimeTypes.normalize(null, mapper))
        assertArrayEquals(arrayOf("*/*"), FileChooserMimeTypes.normalize(emptyArray(), mapper))
    }

    @Test
    fun `valid mime types are normalized and deduplicated`() {
        val result = FileChooserMimeTypes.normalize(
            arrayOf("Application/PDF", " application/pdf ", "image/*"),
            mapper,
        )
        assertArrayEquals(arrayOf("application/pdf", "image/*"), result)
    }

    @Test
    fun `extension tokens are mapped to mime types`() {
        val result = FileChooserMimeTypes.normalize(
            arrayOf(".PDF", "jpg", ".docx", "application/pdf"),
            mapper,
        )
        assertArrayEquals(
            arrayOf(
                "application/pdf",
                "image/jpeg",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            ),
            result,
        )
    }

    @Test
    fun `wildcard accept type wins over specific types`() {
        val result = FileChooserMimeTypes.normalize(
            arrayOf("application/pdf", "*/*", "image/*"),
            mapper,
        )
        assertArrayEquals(arrayOf("*/*"), result)
    }

    @Test
    fun `invalid and unknown tokens fall back to wildcard`() {
        val result = FileChooserMimeTypes.normalize(
            arrayOf("", "not-a-mime", ".unknown", "bad/mime/type", "image/"),
            mapper,
        )
        assertArrayEquals(arrayOf("*/*"), result)
    }

    @Test
    fun `valid types are kept when mixed with invalid tokens`() {
        val result = FileChooserMimeTypes.normalize(
            arrayOf("not-a-mime", ".unknown", "application/pdf", "image/"),
            mapper,
        )
        assertArrayEquals(arrayOf("application/pdf"), result)
    }
}
