package ir.goharshadedu.school.file

import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.webkit.WebView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import ir.goharshadedu.school.R
import ir.goharshadedu.school.web.NavigationDecision
import ir.goharshadedu.school.web.TrustedUrlPolicy

class SchoolDownloadHandler(
    private val activity: Activity,
    private val lifecycle: Lifecycle,
    private val webView: WebView,
    private val urlPolicy: TrustedUrlPolicy,
    private val listener: Listener,
) : DownloadListener {

    interface Listener {
        fun openExternalUrl(uri: Uri)
        fun showMessage(message: CharSequence)
    }

    private data class PendingDownload(
        val fileName: String,
        val mimeType: String?,
        val openWhenComplete: Boolean,
    )

    private data class DownloadResult(
        val status: Int,
        val mimeType: String?,
    )

    private val downloadManager =
        activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val pendingDownloads = mutableMapOf<Long, PendingDownload>()
    private var receiverRegistered = false

    private val completionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            val pending = pendingDownloads.remove(downloadId) ?: return
            onDownloadComplete(downloadId, pending)
        }
    }

    fun start() {
        if (receiverRegistered) return
        ContextCompat.registerReceiver(
            activity,
            completionReceiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED,
        )
        receiverRegistered = true
    }

    fun stop() {
        if (!receiverRegistered) return
        activity.unregisterReceiver(completionReceiver)
        receiverRegistered = false
    }

    override fun onDownloadStart(
        url: String?,
        userAgent: String?,
        contentDisposition: String?,
        mimetype: String?,
        contentLength: Long,
    ) {
        val downloadUri = url?.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: run {
            listener.showMessage(activity.getString(R.string.download_unsupported))
            return
        }

        when (urlPolicy.decide(downloadUri.scheme, downloadUri.host, isForMainFrame = true)) {
            NavigationDecision.ALLOW_IN_WEBVIEW -> enqueueTrustedDownload(
                downloadUri = downloadUri,
                userAgent = userAgent,
                contentDisposition = contentDisposition,
                mimeType = mimetype,
            )

            NavigationDecision.OPEN_EXTERNALLY -> listener.openExternalUrl(downloadUri)

            NavigationDecision.BLOCK -> listener.showMessage(
                activity.getString(R.string.download_unsupported),
            )
        }
    }

    private fun enqueueTrustedDownload(
        downloadUri: Uri,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        val guessedName = URLUtil.guessFileName(downloadUri.toString(), contentDisposition, mimeType)
        val fileName = DownloadFileNameResolver.sanitize(guessedName)
        val normalizedMime = DownloadFileTypes.normalizeMimeType(mimeType)

        val request = DownloadManager.Request(downloadUri).apply {
            setTitle(fileName)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            } else {
                setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, fileName)
            }

            CookieManager.getInstance().getCookie(downloadUri.toString())
                ?.takeIf { it.isNotBlank() }
                ?.let { addRequestHeader("Cookie", it) }

            val effectiveUserAgent = userAgent?.takeIf { it.isNotBlank() }
                ?: webView.settings.userAgentString
            if (!effectiveUserAgent.isNullOrBlank()) {
                addRequestHeader("User-Agent", effectiveUserAgent)
            }

            val referer = webView.url
            if (referer != null) {
                val refererUri = referer.toUri()
                if (urlPolicy.isTrustedWebUrl(refererUri.scheme, refererUri.host)) {
                    addRequestHeader("Referer", referer)
                }
            }

            if (normalizedMime != null) {
                setMimeType(normalizedMime)
            }
        }

        val downloadId = try {
            downloadManager.enqueue(request)
        } catch (e: IllegalArgumentException) {
            -1L
        } catch (e: IllegalStateException) {
            -1L
        }

        if (downloadId == -1L) {
            listener.showMessage(activity.getString(R.string.download_failed))
            return
        }

        pendingDownloads[downloadId] = PendingDownload(
            fileName = fileName,
            mimeType = normalizedMime,
            openWhenComplete = DownloadFileTypes.isDocument(normalizedMime, fileName),
        )
        listener.showMessage(activity.getString(R.string.download_started, fileName))
    }

    private fun onDownloadComplete(downloadId: Long, pending: PendingDownload) {
        val result = queryDownload(downloadId)
        if (result == null || result.status != DownloadManager.STATUS_SUCCESSFUL) {
            listener.showMessage(activity.getString(R.string.download_failed))
            return
        }

        listener.showMessage(activity.getString(R.string.download_completed, pending.fileName))

        if (
            pending.openWhenComplete &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            openDownloadedFile(downloadId, pending, result.mimeType)
        }
    }

    private fun queryDownload(downloadId: Long): DownloadResult? {
        val query = DownloadManager.Query().setFilterById(downloadId)
        downloadManager.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            if (statusColumn < 0) return null
            val mimeColumn = cursor.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
            val mimeType = if (mimeColumn >= 0 && !cursor.isNull(mimeColumn)) {
                cursor.getString(mimeColumn)
            } else {
                null
            }
            return DownloadResult(
                status = cursor.getInt(statusColumn),
                mimeType = mimeType,
            )
        }
        return null
    }

    private fun openDownloadedFile(
        downloadId: Long,
        pending: PendingDownload,
        reportedMimeType: String?,
    ) {
        val contentUri = downloadManager.getUriForDownloadedFile(downloadId) ?: run {
            listener.showMessage(activity.getString(R.string.no_app_for_file))
            return
        }
        val mimeType = DownloadFileTypes.resolveMimeType(
            reportedMimeType = reportedMimeType ?: pending.mimeType,
            fileName = pending.fileName,
            extensionToMimeType = { extension ->
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            },
        ) ?: "*/*"

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            activity.startActivity(viewIntent)
        } catch (e: ActivityNotFoundException) {
            listener.showMessage(activity.getString(R.string.no_app_for_file))
        }
    }
}
