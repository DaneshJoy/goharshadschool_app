package ir.goharshadedu.school.auth

object AuthNonceParser {
    private val NONCE_INPUT_TAG = Regex(
        """<input\b[^>]*\bname\s*=\s*["']nonce["'][^>]*>""",
        RegexOption.IGNORE_CASE,
    )
    private val VALUE_ATTR = Regex("""\bvalue\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val PARAMS_NONCE = Regex(""""nonce"\s*:\s*"([^"\\]+)"""")

    fun parse(html: String): String? {
        val inputTag = NONCE_INPUT_TAG.find(html)?.value
        val inputNonce = inputTag?.let { VALUE_ATTR.find(it)?.groupValues?.get(1) }
        if (!inputNonce.isNullOrBlank()) return inputNonce
        return PARAMS_NONCE.find(html)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
    }
}
