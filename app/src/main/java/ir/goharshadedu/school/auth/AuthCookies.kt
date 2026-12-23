package ir.goharshadedu.school.auth

object AuthCookies {
    private val LOGGED_IN_COOKIE = Regex(
        """(?:^|;\s*)wordpress_logged_in_[^=;\s]+=[^;\s]+""",
        RegexOption.IGNORE_CASE,
    )
    private val MAX_AGE_ZERO = Regex(""";\s*max-age\s*=\s*0(?:;|$)""", RegexOption.IGNORE_CASE)

    fun isLoggedIn(cookieHeader: String?): Boolean {
        if (cookieHeader.isNullOrBlank()) return false
        return LOGGED_IN_COOKIE.containsMatchIn(cookieHeader)
    }

    fun merge(cookieHeader: String?, setCookieHeaders: List<String>): String {
        val cookies = linkedMapOf<String, String>()
        cookieHeader?.split(';')?.forEach { part ->
            val item = part.trim()
            val separator = item.indexOf('=')
            if (separator > 0) {
                cookies[item.substring(0, separator).trim()] = item.substring(separator + 1).trim()
            }
        }
        setCookieHeaders.forEach { header ->
            val pair = header.substringBefore(';').trim()
            val separator = pair.indexOf('=')
            if (separator > 0) {
                val name = pair.substring(0, separator).trim()
                val value = pair.substring(separator + 1).trim()
                if (value.isEmpty() || MAX_AGE_ZERO.containsMatchIn(header)) {
                    cookies.remove(name)
                } else {
                    cookies[name] = value
                }
            }
        }
        return cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }
}
