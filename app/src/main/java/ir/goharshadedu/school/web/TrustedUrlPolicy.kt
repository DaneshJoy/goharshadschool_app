package ir.goharshadedu.school.web

import java.util.Locale

enum class NavigationDecision {
    ALLOW_IN_WEBVIEW,
    OPEN_EXTERNALLY,
    BLOCK,
}

class TrustedUrlPolicy(
    trustedHosts: Set<String> = DEFAULT_TRUSTED_HOSTS,
    externalSchemes: Set<String> = DEFAULT_EXTERNAL_SCHEMES,
) {
    private val trustedHosts = trustedHosts.mapTo(mutableSetOf()) { it.lowercase(Locale.ROOT) }
    private val externalSchemes = externalSchemes.mapTo(mutableSetOf()) { it.lowercase(Locale.ROOT) }

    fun decide(
        scheme: String?,
        host: String?,
        isForMainFrame: Boolean,
    ): NavigationDecision {
        val normalizedScheme = scheme?.lowercase(Locale.ROOT)
        val normalizedHost = host?.lowercase(Locale.ROOT)

        if (
            normalizedScheme == HTTPS &&
            normalizedHost != null &&
            normalizedHost in trustedHosts
        ) {
            return NavigationDecision.ALLOW_IN_WEBVIEW
        }

        if (!isForMainFrame) {
            return NavigationDecision.BLOCK
        }

        val isWebUrl = normalizedScheme == HTTP || normalizedScheme == HTTPS
        val hasWebHost = !normalizedHost.isNullOrBlank()
        val isExternalScheme = normalizedScheme != null && normalizedScheme in externalSchemes

        return if ((isWebUrl && hasWebHost) || isExternalScheme) {
            NavigationDecision.OPEN_EXTERNALLY
        } else {
            NavigationDecision.BLOCK
        }
    }

    fun isTrustedWebUrl(scheme: String?, host: String?): Boolean {
        if (!scheme.equals(HTTPS, ignoreCase = true)) {
            return false
        }
        val normalizedHost = host?.lowercase(Locale.ROOT) ?: return false
        return normalizedHost in trustedHosts
    }

    companion object {
        const val HOME_URL = "https://school.goharshadedu.ir/"

        private const val HTTP = "http"
        private const val HTTPS = "https"

        private val DEFAULT_TRUSTED_HOSTS = setOf("school.goharshadedu.ir")
        private val DEFAULT_EXTERNAL_SCHEMES = setOf("mailto", "tel", "sms")
    }
}
