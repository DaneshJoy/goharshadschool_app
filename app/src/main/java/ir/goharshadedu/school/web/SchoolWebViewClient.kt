package ir.goharshadedu.school.web

import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

class SchoolWebViewClient(
    private val urlPolicy: TrustedUrlPolicy,
    private val listener: Listener,
) : WebViewClient() {

    interface Listener {
        fun onTrustedNavigationRequested(url: String): Boolean
        fun onExternalUrlRequested(uri: Uri)
        fun onUntrustedPageBlocked(uri: Uri?)
        fun onPageStartedLoading(url: String)
        fun onPageFinishedLoading(url: String)
        fun onMainFrameNetworkError(failedUrl: String?)
        fun onSslError(failedUrl: String?)
    }

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?,
    ): Boolean {
        val uri = request?.url ?: return true

        return when (urlPolicy.decide(uri.scheme, uri.host, request.isForMainFrame)) {
            NavigationDecision.ALLOW_IN_WEBVIEW -> {
                if (request.isForMainFrame) {
                    if (listener.onTrustedNavigationRequested(uri.toString())) {
                        return true
                    }
                }
                false
            }

            NavigationDecision.OPEN_EXTERNALLY -> {
                listener.onExternalUrlRequested(uri)
                true
            }

            NavigationDecision.BLOCK -> true
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)

        val uri = url?.let(Uri::parse)
        if (uri == null || !urlPolicy.isTrustedWebUrl(uri.scheme, uri.host)) {
            view?.stopLoading()
            listener.onUntrustedPageBlocked(uri)
            return
        }

        listener.onPageStartedLoading(uri.toString())
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)

        val uri = url?.let(Uri::parse) ?: return
        if (urlPolicy.isTrustedWebUrl(uri.scheme, uri.host)) {
            listener.onPageFinishedLoading(uri.toString())
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
    ) {
        super.onReceivedError(view, request, error)

        val requestUri = request?.url
        if (
            request?.isForMainFrame == true &&
            requestUri != null &&
            urlPolicy.isTrustedWebUrl(requestUri.scheme, requestUri.host)
        ) {
            listener.onMainFrameNetworkError(requestUri.toString())
        }
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?,
    ) {
        handler?.cancel()

        val failedUri = error?.url?.let(Uri::parse)
        if (
            failedUri == null ||
            urlPolicy.isTrustedWebUrl(failedUri.scheme, failedUri.host)
        ) {
            listener.onSslError(failedUri?.toString() ?: view?.url)
        }
    }
}
