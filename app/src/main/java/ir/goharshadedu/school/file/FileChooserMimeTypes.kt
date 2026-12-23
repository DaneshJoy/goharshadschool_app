package ir.goharshadedu.school.file

import java.util.Locale

object FileChooserMimeTypes {
    private const val WILDCARD = "*/*"
    private val MIME_PATTERN =
        Regex("^[a-z0-9][a-z0-9!#\\$&^_.+-]*/(\\*|[a-z0-9][a-z0-9!#\\$&^_.+-]*)$")

    fun normalize(
        acceptTypes: Array<String>?,
        extensionToMimeType: (String) -> String?,
    ): Array<String> {
        val result = linkedSetOf<String>()

        for (acceptType in acceptTypes.orEmpty()) {
            val token = acceptType.trim().lowercase(Locale.ROOT)
            if (token.isEmpty()) continue
            if (token == WILDCARD) return arrayOf(WILDCARD)

            if ('/' in token) {
                if (MIME_PATTERN.matches(token)) result += token
                continue
            }

            val extension = token.removePrefix(".").trim()
            if (extension.isEmpty()) continue
            val mimeType = extensionToMimeType(extension)
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase(Locale.ROOT)
            if (!mimeType.isNullOrEmpty() && MIME_PATTERN.matches(mimeType)) {
                result += mimeType
            }
        }

        return if (result.isEmpty()) arrayOf(WILDCARD) else result.toTypedArray()
    }
}
