package ir.goharshadedu.school.file

import java.util.Locale

object DownloadFileTypes {
    private val GENERIC_MIME_TYPES = setOf(
        "application/octet-stream",
        "application/download",
        "application/force-download",
        "binary/octet-stream",
    )

    private val DOCUMENT_MIME_TYPES = setOf(
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "application/vnd.oasis.opendocument.text",
        "application/vnd.oasis.opendocument.spreadsheet",
        "application/vnd.oasis.opendocument.presentation",
        "application/rtf",
        "text/plain",
        "text/csv",
    )

    private val DOCUMENT_EXTENSIONS = setOf(
        "pdf",
        "doc",
        "docx",
        "xls",
        "xlsx",
        "ppt",
        "pptx",
        "odt",
        "ods",
        "odp",
        "rtf",
        "txt",
        "csv",
    )

    fun normalizeMimeType(mimeType: String?): String? {
        val normalized = mimeType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return normalized.takeIf { it !in GENERIC_MIME_TYPES }
    }

    fun extensionOf(fileName: String?): String? {
        val name = fileName?.trim().orEmpty()
        val dotIndex = name.lastIndexOf('.')
        if (dotIndex <= 0 || dotIndex == name.lastIndex) return null
        return name.substring(dotIndex + 1).lowercase(Locale.ROOT)
    }

    fun isDocument(mimeType: String?, fileName: String?): Boolean {
        val normalizedMime = normalizeMimeType(mimeType)
        if (normalizedMime != null && normalizedMime in DOCUMENT_MIME_TYPES) return true
        val extension = extensionOf(fileName) ?: return false
        return extension in DOCUMENT_EXTENSIONS
    }

    fun resolveMimeType(
        reportedMimeType: String?,
        fileName: String?,
        extensionToMimeType: (String) -> String?,
    ): String? {
        normalizeMimeType(reportedMimeType)?.let { return it }
        val extension = extensionOf(fileName) ?: return null
        return normalizeMimeType(extensionToMimeType(extension))
    }
}
