package ir.goharshadedu.school

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ir.goharshadedu.school.auth.AuthEntryUrl
import ir.goharshadedu.school.auth.SchoolAuthClient
import ir.goharshadedu.school.file.FileChooserMimeTypes
import ir.goharshadedu.school.file.SchoolDownloadHandler
import ir.goharshadedu.school.ui.AuthScreenController
import ir.goharshadedu.school.ui.SplashScreenController
import ir.goharshadedu.school.web.NavigationDecision
import ir.goharshadedu.school.web.SchoolWebChromeClient
import ir.goharshadedu.school.web.SchoolWebViewClient
import ir.goharshadedu.school.web.TrustedUrlPolicy
import ir.goharshadedu.school.web.WebViewConfigurator

class MainActivity : ComponentActivity() {

    private val urlPolicy = TrustedUrlPolicy()

    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: LinearLayout
    private lateinit var errorTitle: TextView
    private lateinit var errorMessage: TextView
    private lateinit var retryButton: Button
    private lateinit var downloadHandler: SchoolDownloadHandler
    private lateinit var splashScreen: SplashScreenController
    private lateinit var authClient: SchoolAuthClient
    private lateinit var authScreen: AuthScreenController

    private var pendingUrl: String? = null
    private var failedUrl: String? = null
    private var authVisible = false
    private var pendingAuthTargetUrl: String? = null
    private var authBypassNextAccountLoad = false
    private var pendingFileChooserCallback: ValueCallback<Array<Uri>>? = null

    private val singleFilePicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            deliverFileChooserResult(uri?.let(::listOf))
        }

    private val multipleFilePicker =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            deliverFileChooserResult(uris)
        }

    private val webChromeClientListener = object : SchoolWebChromeClient.Listener {
        override fun onProgressChanged(progress: Int) {
            progressBar.progress = progress
            progressBar.visibility = if (
                progress < 100 && errorContainer.visibility != View.VISIBLE
            ) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }

        override fun onShowFileChooser(
            filePathCallback: ValueCallback<Array<Uri>>,
            params: WebChromeClient.FileChooserParams,
        ): Boolean = handleShowFileChooser(filePathCallback, params)
    }

    private val webViewClientListener = object : SchoolWebViewClient.Listener {
        override fun onTrustedNavigationRequested(url: String): Boolean {
            if (shouldInterceptAccountNavigation(url)) {
                showAuthForTarget(url)
                return true
            }
            pendingUrl = url
            return false
        }

        override fun onExternalUrlRequested(uri: Uri) {
            openExternalUrl(uri)
        }

        override fun onUntrustedPageBlocked(uri: Uri?) {
            handleUntrustedPageBlocked(uri)
        }

        override fun onPageStartedLoading(url: String) {
            pendingUrl = url
            errorContainer.visibility = View.GONE
            progressBar.progress = 0
            progressBar.visibility = View.VISIBLE
        }

        override fun onPageFinishedLoading(url: String) {
            pendingUrl = url
            progressBar.visibility = View.GONE
            CookieManager.getInstance().flush()
            splashScreen.hide()

            if (authBypassNextAccountLoad) {
                authBypassNextAccountLoad = false
            } else if (
                !authVisible &&
                errorContainer.visibility != View.VISIBLE &&
                isAccountEntry(url) &&
                !authClient.isLoggedIn()
            ) {
                showAuthForTarget(url)
            }
        }

        override fun onMainFrameNetworkError(failedUrl: String?) {
            this@MainActivity.failedUrl = failedUrl?.takeIf { isTrustedUrl(it) }
                ?: pendingUrl?.takeIf { isTrustedUrl(it) }
                ?: TrustedUrlPolicy.HOME_URL
            showError(R.string.error_network_title, R.string.error_network_message)
        }

        override fun onSslError(failedUrl: String?) {
            this@MainActivity.failedUrl = failedUrl?.takeIf { isTrustedUrl(it) }
                ?: pendingUrl?.takeIf { isTrustedUrl(it) }
                ?: TrustedUrlPolicy.HOME_URL
            showError(R.string.error_ssl_title, R.string.error_ssl_message)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        bindViews()
        configureSystemBars()
        configureWebView()
        configureAuth()
        configureListeners()
        configureBackNavigation()
        prepareSplash(savedInstanceState)
        prepareAuth(savedInstanceState)
        restoreOrLoadHome(savedInstanceState)
    }

    private fun bindViews() {
        webView = findViewById(R.id.webView)
        progressBar = findViewById(R.id.progressBar)
        errorContainer = findViewById(R.id.errorContainer)
        errorTitle = findViewById(R.id.errorTitle)
        errorMessage = findViewById(R.id.errorMessage)
        retryButton = findViewById(R.id.retryButton)
        splashScreen = SplashScreenController(findViewById(R.id.rootContainer))
    }

    private fun prepareSplash(savedInstanceState: Bundle?) {
        val splashWasDismissed =
            savedInstanceState?.getBoolean(KEY_SPLASH_DISMISSED, false) ?: false
        if (splashWasDismissed) {
            splashScreen.hide(immediate = true)
        } else {
            splashScreen.show()
        }
    }

    private fun configureSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        val rootView = findViewById<View>(R.id.rootContainer)
        val initialLeft = rootView.paddingLeft
        val initialTop = rootView.paddingTop
        val initialRight = rootView.paddingRight
        val initialBottom = rootView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout(),
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(
                initialLeft + systemBars.left,
                initialTop + systemBars.top,
                initialRight + systemBars.right,
                initialBottom + maxOf(systemBars.bottom, ime.bottom),
            )
            insets
        }
        ViewCompat.requestApplyInsets(rootView)
    }

    private fun configureAuth() {
        authClient = SchoolAuthClient(webView.settings.userAgentString)
        authScreen = AuthScreenController(
            findViewById(R.id.rootContainer),
            authClient,
            object : AuthScreenController.Listener {
                override fun onAuthSucceeded() {
                    val targetUrl = pendingAuthTargetUrl
                        ?.takeIf { isAccountEntry(it) }
                        ?: ACCOUNT_URL
                    pendingAuthTargetUrl = null
                    authVisible = false
                    authScreen.hide()
                    loadPage(targetUrl, bypassAuth = true)
                }

                override fun onOpenExternalUrl(uri: Uri) {
                    openExternalUrl(uri)
                }
            },
        )
    }

    private fun prepareAuth(savedInstanceState: Bundle?) {
        val shouldShowAuth =
            savedInstanceState?.getBoolean(KEY_AUTH_VISIBLE, false) ?: false
        if (!shouldShowAuth) {
            authVisible = false
            pendingAuthTargetUrl = null
            return
        }
        val mode = when (savedInstanceState?.getString(KEY_AUTH_MODE)) {
            AuthScreenController.Mode.REGISTER.name -> AuthScreenController.Mode.REGISTER
            else -> AuthScreenController.Mode.LOGIN
        }
        pendingAuthTargetUrl = savedInstanceState
            ?.getString(KEY_AUTH_TARGET_URL)
            ?.takeIf { isAccountEntry(it) }
        authVisible = true
        authScreen.show(mode)
    }

    private fun isAccountEntry(url: String): Boolean {
        val uri = url.toUri()
        return urlPolicy.isTrustedWebUrl(uri.scheme, uri.host) &&
            AuthEntryUrl.isAccountPath(uri.path)
    }

    private fun shouldInterceptAccountNavigation(url: String): Boolean {
        if (!isAccountEntry(url)) return false
        if (authBypassNextAccountLoad) {
            authBypassNextAccountLoad = false
            return false
        }
        return !authClient.isLoggedIn()
    }

    private fun showAuthForTarget(url: String) {
        pendingAuthTargetUrl = url
        authVisible = true
        authScreen.show(AuthScreenController.Mode.LOGIN)
    }

    private fun configureWebView() {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, false)
        }

        WebViewConfigurator.configure(webView)

        webView.webViewClient = SchoolWebViewClient(urlPolicy, webViewClientListener)
        webView.webChromeClient = SchoolWebChromeClient(webChromeClientListener)

        downloadHandler = SchoolDownloadHandler(
            activity = this,
            lifecycle = lifecycle,
            webView = webView,
            urlPolicy = urlPolicy,
            listener = object : SchoolDownloadHandler.Listener {
                override fun openExternalUrl(uri: Uri) {
                    this@MainActivity.openExternalUrl(uri)
                }

                override fun showMessage(message: CharSequence) {
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                }
            },
        )
        webView.setDownloadListener(downloadHandler)
    }

    private fun handleShowFileChooser(
        callback: ValueCallback<Array<Uri>>,
        params: WebChromeClient.FileChooserParams,
    ): Boolean {
        val multiple = when (params.mode) {
            WebChromeClient.FileChooserParams.MODE_OPEN -> false
            WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE -> true
            else -> {
                Toast.makeText(this, R.string.file_picker_unsupported, Toast.LENGTH_SHORT).show()
                return false
            }
        }

        pendingFileChooserCallback?.onReceiveValue(null)
        pendingFileChooserCallback = callback

        val mimeTypes = FileChooserMimeTypes.normalize(params.acceptTypes) { extension ->
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        }

        return try {
            if (multiple) {
                multipleFilePicker.launch(mimeTypes)
            } else {
                singleFilePicker.launch(mimeTypes)
            }
            true
        } catch (e: ActivityNotFoundException) {
            pendingFileChooserCallback = null
            callback.onReceiveValue(null)
            Toast.makeText(this, R.string.file_picker_unavailable, Toast.LENGTH_SHORT).show()
            true
        }
    }

    private fun deliverFileChooserResult(uris: List<Uri>?) {
        val callback = pendingFileChooserCallback ?: return
        pendingFileChooserCallback = null

        val acceptedUris = uris.orEmpty()
            .filter { it.scheme.equals(ContentResolver.SCHEME_CONTENT, ignoreCase = true) }
            .distinct()
            .toTypedArray()

        callback.onReceiveValue(acceptedUris.takeIf { it.isNotEmpty() })
    }

    private fun configureListeners() {
        retryButton.setOnClickListener {
            val targetUrl = failedUrl?.takeIf { isTrustedUrl(it) }
                ?: TrustedUrlPolicy.HOME_URL
            loadPage(targetUrl)
        }
    }

    private fun configureBackNavigation() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (authVisible && authScreen.isVisible()) {
                        authVisible = false
                        pendingAuthTargetUrl = null
                        authScreen.hide()
                        return
                    }
                    if (webView.canGoBack()) {
                        errorContainer.visibility = View.GONE
                        webView.goBack()
                    } else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            },
        )
    }

    private fun restoreOrLoadHome(savedInstanceState: Bundle?) {
        val restored = savedInstanceState != null &&
            webView.restoreState(savedInstanceState) != null
        val restoredUrl = webView.copyBackForwardList().currentItem?.url

        if (restored && isTrustedUrl(restoredUrl)) {
            pendingUrl = restoredUrl
            splashScreen.hide()
        } else {
            webView.clearHistory()
            loadHomePage()
        }
    }

    private fun loadHomePage() {
        loadPage(TrustedUrlPolicy.HOME_URL)
    }

    private fun loadPage(url: String, bypassAuth: Boolean = false) {
        authBypassNextAccountLoad = bypassAuth
        failedUrl = null
        pendingUrl = url
        errorContainer.visibility = View.GONE
        progressBar.progress = 0
        progressBar.visibility = View.VISIBLE
        webView.loadUrl(url)
    }

    private fun handleUntrustedPageBlocked(uri: Uri?) {
        webView.stopLoading()
        if (uri != null) {
            when (urlPolicy.decide(uri.scheme, uri.host, isForMainFrame = true)) {
                NavigationDecision.OPEN_EXTERNALLY -> openExternalUrl(uri)
                NavigationDecision.ALLOW_IN_WEBVIEW,
                NavigationDecision.BLOCK -> Unit
            }
        }
        webView.clearHistory()
        loadHomePage()
    }

    private fun showError(@StringRes titleRes: Int, @StringRes messageRes: Int) {
        splashScreen.hide(immediate = true)
        progressBar.visibility = View.GONE
        errorTitle.setText(titleRes)
        errorMessage.setText(messageRes)
        errorContainer.visibility = View.VISIBLE
    }

    private fun isTrustedUrl(url: String?): Boolean {
        val uri = url?.let(Uri::parse) ?: return false
        return urlPolicy.isTrustedWebUrl(uri.scheme, uri.host)
    }

    private fun openExternalUrl(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_handler_for_link, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized) {
            webView.saveState(outState)
        }
        if (::splashScreen.isInitialized) {
            outState.putBoolean(KEY_SPLASH_DISMISSED, splashScreen.isDismissed)
        }
        if (::authScreen.isInitialized) {
            outState.putBoolean(KEY_AUTH_VISIBLE, authVisible)
            outState.putString(KEY_AUTH_MODE, authScreen.mode.name)
            outState.putString(KEY_AUTH_TARGET_URL, pendingAuthTargetUrl)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        if (::downloadHandler.isInitialized) {
            downloadHandler.start()
        }
    }

    override fun onStop() {
        if (::downloadHandler.isInitialized) {
            downloadHandler.stop()
        }
        super.onStop()
    }

    override fun onPause() {
        if (::webView.isInitialized) {
            webView.onPause()
            webView.pauseTimers()
            CookieManager.getInstance().flush()
        }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) {
            webView.resumeTimers()
            webView.onResume()
        }
    }

    override fun onDestroy() {
        if (::splashScreen.isInitialized) {
            splashScreen.release()
        }
        if (::authScreen.isInitialized) {
            authScreen.release()
        }
        if (::authClient.isInitialized) {
            authClient.shutdown()
        }
        pendingFileChooserCallback?.let {
            pendingFileChooserCallback = null
            it.onReceiveValue(null)
        }
        if (::downloadHandler.isInitialized) {
            downloadHandler.stop()
        }
        if (::webView.isInitialized) {
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }

    private companion object {
        const val KEY_SPLASH_DISMISSED = "splash_dismissed"
        const val KEY_AUTH_VISIBLE = "auth_visible"
        const val KEY_AUTH_MODE = "auth_mode"
        const val KEY_AUTH_TARGET_URL = "auth_target_url"
        const val ACCOUNT_URL = "https://school.goharshadedu.ir/my-account/"
    }
}
