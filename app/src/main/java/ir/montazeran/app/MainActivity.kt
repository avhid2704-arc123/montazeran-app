package ir.montazeran.app

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : AppCompatActivity() {

    companion object {
        const val APP_URL = "https://script.google.com/macros/s/AKfycbwFrqH4ndM92NiB6Vk96quCNmyyGDpdvNDkAU-fPLBEZy8diksYwgN3V-Tlwz9qTLEx/exec"
    }

    private lateinit var web: WebView
    private lateinit var bar: ProgressBar

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val ctrl = WindowInsetsControllerCompat(window, window.decorView)
        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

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
            allowFileAccess = false
            userAgentString = userAgentString + " MontazeranApp/1.0"
            setSupportZoom(false)
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                val uri = request.url
                val host = uri.host ?: return false
                return if (host.endsWith("accounts.google.com") || host.endsWith("google.com") && !host.endsWith("script.google.com")) {
                    openExternal(uri); true
                } else false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                bar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                bar.visibility = View.GONE
                hideGoogleBar()
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                bar.progress = newProgress
                bar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                if (newProgress >= 80) hideGoogleBar()
            }
        }

        if (savedInstanceState == null) web.loadUrl(APP_URL) else web.restoreState(savedInstanceState)
    }

    // نوار هشدار «Google Apps Script ... ساخته شده» را پنهان میکند
    private fun hideGoogleBar() {
        val js = "(function(){" +
            "function hide(){" +
            "var t=document.getElementById('warning-bar-table');" +
            "if(t&&t.rows&&t.rows.length){for(var i=0;i<t.rows.length;i++){if(t.rows[i].querySelector('iframe'))continue;t.rows[i].style.display='none';}}" +
            "var w=document.getElementById('warning');if(w){w.style.display='none';var td=w.parentElement;if(td&&td.tagName==='TD')td.style.display='none';}" +
            "}" +
            "if(!document.getElementById('mtz-hide-style')){var st=document.createElement('style');st.id='mtz-hide-style';" +
            "st.textContent='#warning-bar-table tr:first-child{display:none!important}#warning-bar-table td{padding:0!important;vertical-align:top!important}#warning{display:none!important}';" +
            "(document.head||document.documentElement).appendChild(st);}" +
            "hide();new MutationObserver(hide).observe(document.documentElement,{childList:true,subtree:true});setInterval(hide,800);" +
            "})();"
        web.evaluateJavascript(js, null)
    }

    private fun openExternal(uri: Uri) {
        try {
            val intent = CustomTabsIntent.Builder().build()
            intent.launchUrl(this, uri)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
