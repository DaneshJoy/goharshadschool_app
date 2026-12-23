package ir.goharshadedu.school.file

private const val MAX_FILENAME_LENGTH = 128
private const val FALLBACK_FILENAME = "download"
private const val MAX_EXTENSION_LENGTH = 16

private val INVALID_FILENAME_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

object DownloadFileNameResolver {
    fun sanitize(candidate: String?): String {
        val decoded = candidate?.trim()?.trim('"')?.trim().orEmpty()
        val leaf = decoded.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = leaf.replace(INVALID_FILENAME_CHARS, "_").trim().trim('.', ' ')
        if (cleaned.isEmpty()) return FALLBACK_FILENAME

        if (cleaned.length <= MAX_FILENAME_LENGTH) return cleaned

        val dotIndex = cleaned.lastIndexOf('.')
        val extension = if (
            dotIndex > 0 &&
            cleaned.length - dotIndex <= MAX_EXTENSION_LENGTH
        ) {
            cleaned.substring(dotIndex)
        } else {
            ""
        }
        val baseLimit = MAX_FILENAME_LENGTH - extension.length
        val base = cleaned.substring(0, baseLimit).trimEnd('.', ' ')
        return base.ifEmpty { FALLBACK_FILENAME } + extension
    }
}
