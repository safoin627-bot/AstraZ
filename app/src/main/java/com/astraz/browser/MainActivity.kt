package com.astraz.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.*
import android.widget.*

class MainActivity : Activity() {

    private lateinit var webContainer: FrameLayout
    private lateinit var urlBar: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var tabCountBtn: Button
    private lateinit var desktopBtn: Button
    private lateinit var beastBtn: Button

    private val tabs = mutableListOf<WebView>()
    private var activeTabIndex = 0
    private var isDesktopMode = false
    private var isBeastMode = true

    private val blockedHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adnxs.com", "ads.yahoo.com", "taboola.com", "outbrain.com"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#090D16"))
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 14, 16, 14)
            setBackgroundColor(Color.parseColor("#111827"))
        }

        val logoText = TextView(this).apply {
            text = "⚡ AstraZ"
            setTextColor(Color.parseColor("#00F0FF"))
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 14, 0)
        }

        urlBar = EditText(this).apply {
            hint = "Search Google or type URL..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 14f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(24, 16, 24, 16)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_GO ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    loadInput(text.toString())
                    hideKeyboard()
                    true
                } else false
            }
        }

        beastBtn = createIconBtn("🚀", "#00F0FF") {
            isBeastMode = !isBeastMode
            beastBtn.setTextColor(if (isBeastMode) Color.parseColor("#00F0FF") else Color.GRAY)
            Toast.makeText(this, if (isBeastMode) "Beast Mode ON (AdBlock + Turbo)" else "Beast Mode OFF", Toast.LENGTH_SHORT).show()
        }

        topBar.addView(logoText)
        topBar.addView(urlBar)
        topBar.addView(beastBtn)

        // Progress Bar
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressDrawable.setColorFilter(Color.parseColor("#00F0FF"), android.graphics.PorterDuff.Mode.SRC_IN)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 6)
        }

        // WebView Container
        webContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // Bottom Navigation Bar
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(8, 10, 8, 10)
            setBackgroundColor(Color.parseColor("#111827"))
        }

        val backBtn = createNavBtn("◀") { currentWebView()?.takeIf { it.canGoBack() }?.goBack() }
        val fwdBtn = createNavBtn("▶") { currentWebView()?.takeIf { it.canGoForward() }?.goForward() }
        val homeBtn = createNavBtn("⌂") { loadInput("https://www.google.com") }
        val reloadBtn = createNavBtn("↻") { currentWebView()?.reload() }
        desktopBtn = createNavBtn("🖥") { toggleDesktopMode() }
        tabCountBtn = createNavBtn("[1]") { showTabSwitcher() }

        bottomBar.addView(backBtn)
        bottomBar.addView(fwdBtn)
        bottomBar.addView(homeBtn)
        bottomBar.addView(reloadBtn)
        bottomBar.addView(desktopBtn)
        bottomBar.addView(tabCountBtn)

        root.addView(topBar)
        root.addView(progressBar)
        root.addView(webContainer)
        root.addView(bottomBar)

        setContentView(root)
        createNewTab("https://www.google.com")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createNewTab(initialUrl: String) {
        val webView = WebView(this).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    if (isBeastMode) {
                        val host = request?.url?.host?.lowercase() ?: ""
                        if (blockedHosts.any { host.contains(it) }) {
                            return WebResourceResponse("text/plain", "UTF-8", null)
                        }
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (view == currentWebView()) {
                        urlBar.setText(url)
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (view == currentWebView()) {
                        progressBar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
                        progressBar.progress = newProgress
                    }
                }
            }

            // Native Android File Download Support
            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                try {
                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                        setMimeType(mimeType)
                        addRequestHeader("User-Agent", userAgent)
                        setDescription("Downloading via AstraZ Beast Browser...")
                        setTitle(fileName)
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    }
                    val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    dm.enqueue(request)
                    Toast.makeText(this@MainActivity, "⬇️ Downloading: $fileName", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Download error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

        tabs.add(webView)
        switchToTab(tabs.size - 1)
        webView.loadUrl(initialUrl)
    }

    private fun switchToTab(index: Int) {
        if (index !in tabs.indices) return
        activeTabIndex = index
        webContainer.removeAllViews()
        val wv = tabs[activeTabIndex]
        webContainer.addView(wv, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        urlBar.setText(wv.url ?: "")
        tabCountBtn.text = "[${tabs.size}]"
    }

    private fun showTabSwitcher() {
        val titles = tabs.mapIndexed { idx, wv ->
            val title = wv.title?.takeIf { it.isNotBlank() } ?: wv.url ?: "New Tab"
            "${if (idx == activeTabIndex) "● " else ""}${idx + 1}. $title"
        }.toTypedArray()

        android.app.AlertDialog.Builder(this)
            .setTitle("AstraZ Tabs (${tabs.size})")
            .setItems(titles) { _, which -> switchToTab(which) }
            .setPositiveButton("+ New Tab") { _, _ -> createNewTab("https://www.google.com") }
            .setNegativeButton("Close Current") { _, _ ->
                if (tabs.size > 1) {
                    tabs[activeTabIndex].destroy()
                    tabs.removeAt(activeTabIndex)
                    switchToTab((activeTabIndex - 1).coerceAtLeast(0))
                }
            }
            .show()
    }

    private fun toggleDesktopMode() {
        isDesktopMode = !isDesktopMode
        val ua = if (isDesktopMode) {
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
        } else null
        currentWebView()?.settings?.userAgentString = ua
        currentWebView()?.reload()
        desktopBtn.setTextColor(if (isDesktopMode) Color.parseColor("#00F0FF") else Color.WHITE)
        Toast.makeText(this, if (isDesktopMode) "Desktop Mode ON" else "Mobile Mode ON", Toast.LENGTH_SHORT).show()
    }

    private fun loadInput(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return
        val targetUrl = when {
            input.startsWith("http://") || input.startsWith("https://") -> input
            input.contains(".") && !input.contains(" ") -> "https://$input"
            else -> "https://www.google.com/search?q=${Uri.encode(input)}"
        }
        currentWebView()?.loadUrl(targetUrl)
    }

    private fun currentWebView(): WebView? = tabs.getOrNull(activeTabIndex)

    private fun createNavBtn(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 15f
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun createIconBtn(label: String, hexColor: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.parseColor(hexColor))
            textSize = 16f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(16, 0, 8, 0)
            setOnClickListener { onClick() }
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(urlBar.windowToken, 0)
    }

    override fun onBackPressed() {
        val wv = currentWebView()
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
