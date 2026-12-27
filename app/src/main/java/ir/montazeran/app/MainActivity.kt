package ir.montazeran.app

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : AppCompatActivity() {

    companion object {
        // نشانی برنامهٔ منتشرشده در Google Apps Script
        const val APP_URL = "https://script.google.com/macros/s/AKfycbwFrqH4ndM92NiB6Vk96quCNmyyGDpdvNDkAU-fPLBEZy8diksYwgN3V-Tlwz9qTLEx/exec"

        // فقط این میزبان‌ها اجازهٔ بارگذاری داخل WebView را دارند
        private val ALLOWED_HOSTS = listOf(
            "script.google.com",
            "script.googleusercontent.com",
            "googleusercontent.com",
            "mmontazeran.ir",
            "www.mmontazeran.ir"
        )

        // میزبان‌هایی که باید در مرورگر بیرونی (Chrome/Custom Tab) باز شوند
        private val EXTERNAL_HOSTS = listOf(
            "accounts.google.com",
            "google.com",
            "whatsapp.com",
            "wa.me",
            "t.me",
            "telegram.me"
        )
    }

    private lateinit var web: WebView
    private lateinit var bar: ProgressBar
    private var started = false
    private var lastBackAt = 0L
    private var backBusy = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val ctrl = WindowInsetsControllerCompat(window, window.decorView)
        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        // غیرفعال کردن اشکال‌زدایی WebView (در نسخهٔ نهایی حتی اگر برنامهٔ دیباگ ساخته شود)
        WebView.setWebContentsDebuggingEnabled(false)

        val root = android.widget.FrameLayout(this)
        web = WebView(this)
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        root.addView(web, android.widget.FrameLayout.LayoutParams(-1, -1))
        root.addView(bar, android.widget.FrameLayout.LayoutParams(-1, dp(3)))
        setContentView(root)

        web.setBackgroundColor(0xFF0B665A.toInt())
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            useWideViewPort = true
            loadWithOverviewMode = true
            // بستن همهٔ دسترسی‌های فایل/محتوا برای جلوگیری از خواندن داده‌های دستگاه
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            // اجازهٔ بارگذاری محتوای ناامن در صفحهٔ امن داده نمی‌شود
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportZoom(false)
            // غیرفعال کردن ذخیرهٔ اعتبارنامه‌ها / پر کردن خودکار
            saveFormData = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
            userAgentString = userAgentString + " MontazeranApp/1.0"
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase() ?: return true
                // تنها https مجاز است (http، javascript، file، intent و ... مسدود)
                if (scheme != "https") return true
                val host = uri.host?.lowercase() ?: return true

                if (EXTERNAL_HOSTS.any { host == it || host.endsWith(".$it") }) {
                    openExternal(uri); return true
                }
                if (ALLOWED_HOSTS.any { host == it || host.endsWith(".$it") }) {
                    return false
                }
                // هر میزبان ناشناس دیگری در مرورگر بیرونی باز می‌شود
                openExternal(uri); return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                bar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                bar.visibility = View.GONE
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                bar.progress = newProgress
                bar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }

        if (savedInstanceState == null) web.loadUrl(APP_URL) else web.restoreState(savedInstanceState)
    }

    private fun openExternal(uri: Uri) {
        try {
            // ترجیحاً Custom Tab (کوکی مشترک با Chrome → ورود گوگل کار می‌کند)
            val intent = CustomTabsIntent.Builder().build()
            intent.launchUrl(this, uri)
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: ActivityNotFoundException) { /* هیچ مرورگری نصب نیست */ }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // ابتدا از صفحه بپرس لایه‌ای باز است یا نه؛ اگر باز بود همان بسته می‌شود
        if (backBusy) return
        backBusy = true
        web.evaluateJavascript(
            "(function(){try{return !!(window.homeBack&&window.homeBack());}catch(e){return false;}})()"
        ) { result ->
            backBusy = false
            if (result == "true") return@evaluateJavascript
            if (web.canGoBack()) { web.goBack(); return@evaluateJavascript }
            // در صفحهٔ اصلی: خروج فقط با دو بار فشار پشت‌سرهم
            val now = System.currentTimeMillis()
            if (now - lastBackAt < 2000L) {
                lastBackAt = 0L
                finish()
            } else {
                lastBackAt = now
                Toast.makeText(this, "برای خروج دوباره دکمهٔ بازگشت را بزنید", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
