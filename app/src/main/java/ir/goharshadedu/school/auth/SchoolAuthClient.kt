package ir.goharshadedu.school.auth

import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import androidx.core.text.HtmlCompat
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

sealed interface AuthOutcome {
    data class Success(val redirectUrl: String?) : AuthOutcome
    data class Failure(val message: String?) : AuthOutcome
}

class SchoolAuthClient(
    private val userAgent: String,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    fun isLoggedIn(): Boolean =
        AuthCookies.isLoggedIn(CookieManager.getInstance().getCookie(HOME_URL))

    fun login(
        username: String,
        password: String,
        rememberMe: Boolean,
        callback: (AuthOutcome) -> Unit,
    ) {
        val fields = linkedMapOf(
            "username" to username,
            "password" to password,
            "redirect_to" to ACCOUNT_URL,
            "_wp_http_referer" to "/my-account/",
        )
        if (rememberMe) {
            fields["rememberme"] = "1"
        }
        submit("login", fields, callback)
    }

    fun register(
        email: String,
        password: String,
        callback: (AuthOutcome) -> Unit,
    ) {
        val fields = linkedMapOf(
            "reg_email" to email,
            "reg_password" to password,
            "redirect_to" to ACCOUNT_URL,
            "_wp_http_referer" to "/my-account/",
        )
        submit("register", fields, callback)
    }

    fun shutdown() {
        executor.shutdownNow()
    }

    private fun submit(
        formType: String,
        fields: Map<String, String>,
        callback: (AuthOutcome) -> Unit,
    ) {
        val initialCookieHeader = CookieManager.getInstance().getCookie(HOME_URL)
        executor.execute {
            val execution = runAuth(formType, fields, initialCookieHeader)
            mainHandler.post {
                storeCookies(execution.cookies)
                callback(execution.outcome)
            }
        }
    }

    private fun storeCookies(cookies: List<StoredCookie>) {
        if (cookies.isEmpty()) return
        val manager = CookieManager.getInstance()
        cookies.forEach { manager.setCookie(it.url, it.header) }
        manager.flush()
    }

    private fun runAuth(
        formType: String,
        fields: Map<String, String>,
        initialCookieHeader: String?,
    ): AuthExecution {
        val cookiesToStore = mutableListOf<StoredCookie>()
        var cookieHeader = initialCookieHeader
        try {
            val accountPage = get(ACCOUNT_URL, cookieHeader)
            accountPage.setCookies.forEach { cookiesToStore += StoredCookie(ACCOUNT_URL, it) }
            cookieHeader = AuthCookies.merge(cookieHeader, accountPage.setCookies)
                .ifBlank { null }

            if (accountPage.statusCode !in 200..299) {
                return AuthExecution(AuthOutcome.Failure(null), cookiesToStore)
            }

            val nonce = AuthNonceParser.parse(accountPage.body)
                ?: return AuthExecution(AuthOutcome.Failure(null), cookiesToStore)

            val postFields = linkedMapOf(
                "action" to "custom_login_register_action",
                "nonce" to nonce,
                "form_type" to formType,
            ).apply { putAll(fields) }

            val response = post(AJAX_URL, postFields, cookieHeader)
            response.setCookies.forEach { cookiesToStore += StoredCookie(AJAX_URL, it) }

            val outcome = if (response.statusCode in 200..299) {
                parseResponse(response.body)
            } else {
                AuthOutcome.Failure(null)
            }
            return AuthExecution(outcome, cookiesToStore)
        } catch (e: IOException) {
            return AuthExecution(AuthOutcome.Failure(null), cookiesToStore)
        } catch (e: RuntimeException) {
            return AuthExecution(AuthOutcome.Failure(null), cookiesToStore)
        }
    }

    private fun get(url: String, cookieHeader: String?): HttpResponse {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            setRequestProperty("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
            setRequestProperty("User-Agent", userAgent)
            if (!cookieHeader.isNullOrBlank()) {
                setRequestProperty("Cookie", cookieHeader)
            }
        }
        return try {
            val status = connection.responseCode
            val body = connection.readBody(status)
            HttpResponse(status, body, connection.collectSetCookies())
        } finally {
            connection.disconnect()
        }
    }

    private fun post(
        url: String,
        fields: Map<String, String>,
        cookieHeader: String?,
    ): HttpResponse {
        val payload = encodeForm(fields).toByteArray(Charsets.UTF_8)
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = false
            setFixedLengthStreamingMode(payload.size)
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("Accept", "application/json, text/javascript, */*; q=0.01")
            setRequestProperty("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
            setRequestProperty("X-Requested-With", "XMLHttpRequest")
            setRequestProperty("Origin", ORIGIN)
            setRequestProperty("Referer", ACCOUNT_URL)
            setRequestProperty("User-Agent", userAgent)
            if (!cookieHeader.isNullOrBlank()) {
                setRequestProperty("Cookie", cookieHeader)
            }
        }
        return try {
            connection.outputStream.use { it.write(payload) }
            val status = connection.responseCode
            val body = connection.readBody(status)
            HttpResponse(status, body, connection.collectSetCookies())
        } finally {
            connection.disconnect()
        }
    }

    private fun HttpURLConnection.readBody(status: Int): String {
        val stream = if (status in 200..299) inputStream else errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    private fun HttpURLConnection.collectSetCookies(): List<String> =
        headerFields.orEmpty()
            .filterKeys { it?.equals("Set-Cookie", ignoreCase = true) == true }
            .values
            .flatten()
            .filter { it.isNotBlank() }

    private fun parseResponse(body: String): AuthOutcome {
        val json = try {
            JSONObject(body)
        } catch (e: Exception) {
            return AuthOutcome.Failure(null)
        }
        val success = json.optBoolean("success", false)
        val redirectUrl = json.optString("redirect_url").takeIf { it.isNotBlank() }
        if (success) return AuthOutcome.Success(redirectUrl)

        val message = json.optString("notices").takeIf { it.isNotBlank() }
            ?: json.optString("message").takeIf { it.isNotBlank() }
        return AuthOutcome.Failure(message?.let(::plainText))
    }

    private fun plainText(html: String): String =
        HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
            .trim()
            .ifBlank { html }

    private fun encodeForm(fields: Map<String, String>): String =
        fields.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }

    private data class StoredCookie(val url: String, val header: String)

    private data class AuthExecution(
        val outcome: AuthOutcome,
        val cookies: List<StoredCookie>,
    )

    private data class HttpResponse(
        val statusCode: Int,
        val body: String,
        val setCookies: List<String>,
    )

    private companion object {
        const val HOME_URL = "https://school.goharshadedu.ir/"
        const val ACCOUNT_URL = "https://school.goharshadedu.ir/my-account/"
        const val AJAX_URL = "https://school.goharshadedu.ir/wp-admin/admin-ajax.php"
        const val ORIGIN = "https://school.goharshadedu.ir"
        const val CONNECT_TIMEOUT_MS = 20_000
        const val READ_TIMEOUT_MS = 35_000
    }
}
