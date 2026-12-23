package ir.goharshadedu.school.auth

import java.util.Locale

object AuthEntryUrl {
    private const val ACCOUNT_PATH = "/my-account"

    fun isAccountPath(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val normalized = path.trimEnd('/').lowercase(Locale.ROOT)
        return normalized == ACCOUNT_PATH || normalized.startsWith("$ACCOUNT_PATH/")
    }
}
