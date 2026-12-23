package ir.goharshadedu.school.web

import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView

class SchoolWebChromeClient(private val listener: Listener) : WebChromeClient() {

    interface Listener {
        fun onProgressChanged(progress: Int)
        fun onShowFileChooser(
            filePathCallback: ValueCallback<Array<Uri>>,
            params: FileChooserParams,
        ): Boolean
    }

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        listener.onProgressChanged(newProgress)
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?,
    ): Boolean {
        if (filePathCallback == null || fileChooserParams == null) return false
        return listener.onShowFileChooser(filePathCallback, fileChooserParams)
    }
}
