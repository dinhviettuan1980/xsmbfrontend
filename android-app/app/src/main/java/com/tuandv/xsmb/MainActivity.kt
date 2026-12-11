package com.tuandv.xsmb

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar

/**
 * XSMB: mở trang web https://tuandv.id.vn/xsmb/ trong WebView.
 * App luôn chạy bản web mới nhất (không cần cập nhật APK khi web đổi); đăng nhập SSO
 * (cổng nginx + Keycloak tại tuandv.id.vn) chạy ngay trong WebView, cookie được giữ lại.
 */
class MainActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var progress: ProgressBar
    private var failedUrl: String? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        web = WebView(this)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        val root = FrameLayout(this)
        root.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(progress, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4), Gravity.TOP))
        setContentView(root)

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            // Google chặn đăng nhập trong WebView nhận ra qua "; wv" trong User-Agent.
            userAgentString = userAgentString.replace("; wv)", ")") + " XSMBApp/" + BuildConfigLite.VERSION
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                !stayInApp(request.url)

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                progress.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView, url: String) {
                progress.visibility = View.GONE
                CookieManager.getInstance().flush()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame) return
                failedUrl = request.url.toString()
                view.loadDataWithBaseURL(null, offlinePage(error.description?.toString() ?: ""), "text/html", "utf-8", null)
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress.progress = newProgress
            }
        }
        web.addJavascriptInterface(Retry(), "XSMBApp")
        web.setDownloadListener { url, _, _, _, _ -> openOutside(Uri.parse(url)) }

        if (savedInstanceState != null) web.restoreState(savedInstanceState)
        else web.loadUrl(startUrl(intent))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { web.loadUrl(startUrl(intent)) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    @Deprecated("Activity.onBackPressed vẫn là cách đơn giản nhất khi không dùng AndroidX")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    private fun startUrl(intent: Intent?): String {
        val data = intent?.data
        return if (data != null && isOurHost(data.host)) data.toString() else START
    }

    /** Trang của hệ thống (và các bước đăng nhập) mở trong app; link ngoài mở bằng trình duyệt/app khác. */
    private fun stayInApp(uri: Uri): Boolean {
        val scheme = uri.scheme ?: return false
        if (scheme != "https" && scheme != "http") {
            openOutside(uri)
            return false
        }
        val host = uri.host ?: return false
        if (isOurHost(host) || AUTH_HOSTS.any { host == it || host.endsWith(".$it") }) return true
        openOutside(uri)
        return false
    }

    private fun isOurHost(host: String?) = host != null && (host == "tuandv.id.vn" || host.endsWith(".tuandv.id.vn"))

    private fun openOutside(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun offlinePage(reason: String) = """
        <!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <style>body{margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;
        font-family:sans-serif;background:#FAF7F2;color:#1A0A00;text-align:center;padding:24px;box-sizing:border-box}
        .i{font-size:56px}p{color:#7a6e62;margin:8px 0 24px}
        button{border:0;border-radius:999px;background:#B91C1C;color:#fff;font-size:16px;padding:12px 28px}</style></head>
        <body><div class="i">🎲</div><h2>Không kết nối được</h2>
        <p>Kiểm tra mạng rồi thử lại.<br><small>${reason.replace("<", "")}</small></p>
        <button onclick="XSMBApp.retry()">Thử lại</button></body></html>
    """.trimIndent()

    inner class Retry {
        @android.webkit.JavascriptInterface
        fun retry() {
            runOnUiThread { web.loadUrl(failedUrl ?: START) }
        }
    }

    companion object {
        const val START = "https://tuandv.id.vn/xsmb/"

        /** Nhà cung cấp đăng nhập mà Keycloak có thể chuyển sang (phải ở lại trong app để quay về). */
        val AUTH_HOSTS = listOf("accounts.google.com", "google.com", "gstatic.com", "facebook.com", "appleid.apple.com")
    }
}

private object BuildConfigLite {
    const val VERSION = "1.0.0"
}
