package com.ssnetwork.ssbrowser

import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

class Tab(val web: WebView, val incognito: Boolean) {
    var title: String = "New Tab"
}

class MainActivity : AppCompatActivity() {

    companion object {
        const val INCOGNITO_PROFILE = "ss_incognito"
        const val YT = "https://www.youtube.com/results?search_query="
        const val GOOGLE = "https://www.google.com/search?q="
        const val DDG = "https://duckduckgo.com/?q="
        const val BRAVE = "https://search.brave.com/search?q="
        const val SS_SEARCH_HOST = "ss-search.invalid"
        const val SS_SEARCH_URL = "https://ss-search.invalid/search?q="

        val BOOKMARKS = listOf(
            "SS Hub" to "https://ss-network.pages.dev",
            "SSgames" to "https://ssgames.pages.dev",
            "SServices" to "https://sservices-70r.pages.dev",
            "SSoriginals" to "https://ssgames.pages.dev/videos.html",
            "SSN Card" to "https://ss-network.pages.dev/profile.html",
            "YouTube" to "https://www.youtube.com/@SSgaming-00087"
        )

        val SEARCH_KEYS = mapOf(
            "yt" to YT, "youtube" to YT,
            "g" to GOOGLE, "google" to GOOGLE,
            "ddg" to DDG, "brave" to BRAVE,
            "bing" to "https://www.bing.com/search?q=",
            "wiki" to "https://en.wikipedia.org/w/index.php?search=",
            "gh" to "https://github.com/search?q=",
            "maps" to "https://www.google.com/maps/search/",
            "ss" to SS_SEARCH_URL
        )

        val SITE_ALIASES = mapOf(
            "yt" to "https://www.youtube.com", "youtube" to "https://www.youtube.com",
            "whatsapp" to "https://web.whatsapp.com", "wa" to "https://web.whatsapp.com",
            "deepseek" to "https://chat.deepseek.com", "google" to "https://www.google.com",
            "gmail" to "https://mail.google.com", "github" to "https://github.com",
            "chatgpt" to "https://chatgpt.com", "claude" to "https://claude.ai",
            "facebook" to "https://www.facebook.com", "instagram" to "https://www.instagram.com",
            "twitter" to "https://x.com", "x" to "https://x.com",
            "sshub" to "https://ss-network.pages.dev", "hub" to "https://ss-network.pages.dev",
            "ssgames" to "https://ssgames.pages.dev", "games" to "https://ssgames.pages.dev",
            "sservices" to "https://sservices-70r.pages.dev",
            "ssoriginals" to "https://ssgames.pages.dev/videos.html",
            "ssn" to "https://ss-network.pages.dev/profile.html"
        )

        val ENGINES = linkedMapOf(
            "ss" to Pair("SS Search", SS_SEARCH_URL),
            "ddg" to Pair("DuckDuckGo", DDG),
            "brave" to Pair("Brave Search", BRAVE),
            "google" to Pair("Google", GOOGLE)
        )

        val BLOCKED_DOMAINS = listOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "google-analytics.com", "adservice.google.com", "taboola.com",
            "outbrain.com", "scorecardresearch.com", "adnxs.com", "criteo.com",
            "criteo.net", "pubmatic.com", "rubiconproject.com", "moatads.com",
            "amazon-adsystem.com", "hotjar.com", "quantserve.com", "zedo.com",
            "advertising.com", "adsrvr.org", "openx.net", "mgid.com",
            "popads.net", "propellerads.com"
        )

        const val COSMETIC_JS =
            "(function(){try{var s=document.createElement('style');" +
            "s.textContent='ins.adsbygoogle,.adsbygoogle,[id^=\"google_ads\"],[id^=\"div-gpt-ad\"]," +
            ".ad-container,.ad-banner,.ad-slot,.ad-wrapper,.advert,.ads-banner," +
            "iframe[src*=\"doubleclick.net\"],iframe[src*=\"googlesyndication\"]," +
            "[class*=\"taboola\"],[id*=\"taboola\"],[class*=\"outbrain\"],[id*=\"outbrain\"]" +
            "{display:none !important;}';" +
            "(document.head||document.documentElement).appendChild(s);}catch(e){}})();"
    }

    private val bg = Color.parseColor("#0B0F1A")
    private val bar = Color.parseColor("#0F1424")
    private val accent = Color.parseColor("#22D3EE")
    private val violet = Color.parseColor("#A78BFA")

    private val tabs = mutableListOf<Tab>()
    private var current: Tab? = null
    private val blocked = AtomicInteger(0)
    private var shieldsOn = true

    private lateinit var prefs: SharedPreferences
    private lateinit var root: FrameLayout
    private lateinit var content: FrameLayout
    private lateinit var omni: EditText
    private lateinit var progress: ProgressBar
    private lateinit var shieldBtn: TextView
    private lateinit var tabsBtn: TextView

    private var customView: View? = null
    private var customCb: WebChromeClient.CustomViewCallback? = null
    private var fileCb: ValueCallback<Array<Uri>>? = null

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        fileCb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
        fileCb = null
    }

    // ------------------------------------------------------------------ setup
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("ss_browser", MODE_PRIVATE)
        window.statusBarColor = bar
        window.navigationBarColor = bar
        buildUi()
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customView != null) { hideCustom(); return }
                val t = current
                if (t != null && t.web.canGoBack()) t.web.goBack()
                else if (t != null && tabs.size > 1) closeTab(t)
                else finish()
            }
        })

        val startUrl = intent?.data?.toString()
        createTab(false, startUrl, false)
        tick()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        val u = intent?.data?.toString()
        if (u != null) createTab(false, u, false)
    }

    override fun onDestroy() {
        tabs.forEach { try { it.web.destroy() } catch (_: Exception) {} }
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun pill(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(22).toFloat()
        setColor(color)
    }

    private fun btn(label: String, size: Float = 20f, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = size
            setTextColor(Color.parseColor("#E8ECF8"))
            gravity = Gravity.CENTER
            minWidth = dp(44)
            minHeight = dp(44)
            setOnClickListener { onClick() }
        }

    private fun buildUi() {
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setBackgroundColor(bar)
        }
        omni = EditText(this).apply {
            hint = "Search or enter address"
            setHintTextColor(Color.parseColor("#99E8ECF8"))
            setTextColor(Color.WHITE)
            textSize = 15f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            background = pill(Color.parseColor("#1AFFFFFF"))
            setPadding(dp(18), 0, dp(18), 0)
            setSelectAllOnFocus(true)
            setOnEditorActionListener { v, actionId, event ->
                val enter = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER &&
                    event.action == KeyEvent.ACTION_DOWN
                if (actionId == EditorInfo.IME_ACTION_GO || enter) {
                    go(v.text.toString())
                    hideKeyboard()
                    true
                } else false
            }
        }
        top.addView(omni, LinearLayout.LayoutParams(0, dp(44), 1f))

        shieldBtn = btn("Shields", 12f) { toggleShields() }
        tabsBtn = btn("1", 14f) { showTabs() }
        tabsBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setStroke(dp(2), Color.parseColor("#E8ECF8"))
        }
        val menuBtn = btn("\u22ee", 22f) { showMenu() }
        top.addView(shieldBtn)
        top.addView(tabsBtn, LinearLayout.LayoutParams(dp(34), dp(34)).apply {
            marginStart = dp(6); marginEnd = dp(2)
        })
        top.addView(menuBtn)
        main.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        main.addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))

        content = FrameLayout(this)
        main.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(bar)
        }
        val items = listOf(
            btn("\u2190") { current?.web?.let { if (it.canGoBack()) it.goBack() } },
            btn("\u2192") { current?.web?.let { if (it.canGoForward()) it.goForward() } },
            btn("\u2302") { current?.let { showNewTab(it) } },
            btn("\u21bb") { current?.web?.reload() },
            btn("+") { createTab(false, null, false) }
        )
        items.forEach { bottom.addView(it, LinearLayout.LayoutParams(0, dp(52), 1f)) }
        main.addView(bottom, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root = FrameLayout(this)
        root.addView(main, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun tick() {
        shieldBtn.text = if (shieldsOn) "Shields ${blocked.get()}" else "Shields off"
        shieldBtn.setTextColor(if (shieldsOn) accent else Color.parseColor("#9CA3AF"))
        root.postDelayed({ tick() }, 800)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(omni.windowToken, 0)
        omni.clearFocus()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // ------------------------------------------------------------------- tabs
    private fun createTab(incognito: Boolean, url: String?, blank: Boolean): Tab? {
        if (incognito && !WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            toast("Incognito needs a newer Android System WebView. Update it in the Play Store.")
            return null
        }
        val web = WebView(this)
        if (incognito) WebViewCompat.setProfile(web, INCOGNITO_PROFILE)
        val tab = Tab(web, incognito)
        configure(tab)
        tabs.add(tab)
        selectTab(tab)
        if (!blank) {
            if (url == null) showNewTab(tab) else web.loadUrl(url)
        }
        return tab
    }

    private fun selectTab(tab: Tab) {
        current = tab
        content.removeAllViews()
        content.addView(tab.web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        omni.background = pill(if (tab.incognito) Color.parseColor("#33A78BFA") else Color.parseColor("#1AFFFFFF"))
        progress.visibility = View.GONE
        updateOmni()
        updateTabCount()
    }

    private fun closeTab(tab: Tab) {
        val idx = tabs.indexOf(tab)
        tabs.remove(tab)
        content.removeView(tab.web)
        try { tab.web.stopLoading(); tab.web.destroy() } catch (_: Exception) {}
        if (tabs.isEmpty()) {
            createTab(false, null, false)
        } else if (current === tab) {
            selectTab(tabs[minOf(idx, tabs.size - 1)])
        }
        if (tab.incognito && tabs.none { it.incognito }) {
            try {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                    ProfileStore.getInstance().deleteProfile(INCOGNITO_PROFILE)
                }
            } catch (_: Exception) {}
        }
        updateTabCount()
    }

    private fun updateTabCount() { tabsBtn.text = tabs.size.toString() }

    private fun updateOmni() {
        val u = current?.web?.url ?: ""
        if (u.contains(SS_SEARCH_HOST)) {
            omni.setText(Uri.parse(u).getQueryParameter("q") ?: "")
            return
        }
        omni.setText(if (u.startsWith("file:///android_asset") || u == "about:blank") "" else u)
    }

    private fun showTabs() {
        val names = tabs.map { (if (it.incognito) "[Incognito] " else "") + it.title }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tabs (${tabs.size})")
            .setItems(names) { _, i -> selectTab(tabs[i]) }
            .setPositiveButton("New tab") { _, _ -> createTab(false, null, false) }
            .setNegativeButton("Close current") { _, _ -> current?.let { closeTab(it) } }
            .setNeutralButton("Cancel", null)
            .show()
    }

    // ------------------------------------------------------------ navigation
    private fun engineUrl(): String {
        val key = prefs.getString("engine", "ss") ?: "ss"
        return (ENGINES[key] ?: ENGINES["ss"]!!).second
    }

    private fun normalize(text: String): String? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val low = t.lowercase()
        val schemes = listOf("http://", "https://", "file://", "about:", "data:")
        if (schemes.any { low.startsWith(it) }) return t
        SITE_ALIASES[low]?.let { return it }
        val sp = t.indexOf(' ')
        if (sp > 0) {
            val key = low.substring(0, sp)
            val rest = t.substring(sp + 1).trim()
            val base = SEARCH_KEYS[key]
            if (base != null && rest.isNotEmpty()) return base + URLEncoder.encode(rest, "UTF-8")
        }
        if (sp < 0 && (t.contains('.') || low.startsWith("localhost"))) return "https://$t"
        return engineUrl() + URLEncoder.encode(t, "UTF-8")
    }

    private fun go(text: String) {
        val tab = current ?: return
        val url = normalize(text)
        if (url == null) showNewTab(tab) else tab.web.loadUrl(url)
        tab.web.requestFocus()
    }

    private fun fmtBytes(n: Long): String {
        val kb = n / 1024.0
        return if (kb < 1024) "%.0f KB".format(kb) else "%.1f MB".format(kb / 1024.0)
    }

    private fun fmtTime(sec: Double): String =
        if (sec < 60) "%.0f s".format(sec) else if (sec < 3600) "%.0f min".format(sec / 60) else "%.1f h".format(sec / 3600)

    private fun showNewTab(tab: Tab) {
        val raw = assets.open("newtab.html").bufferedReader().use { it.readText() }
        val b = blocked.get()
        val incog = if (tab.incognito)
            "<div class=\"incog glass\"><b>You are browsing in Incognito.</b><br>Cookies and site data are kept separate and erased when you close all Incognito tabs.</div>"
        else ""
        val page = raw
            .replace("@@INCOG@@", incog)
            .replace("@@SHIELD@@", if (shieldsOn) "(on)" else "(off)")
            .replace("@@BLOCKED@@", b.toString())
            .replace("@@BW@@", fmtBytes(b * 25L * 1024L))
            .replace("@@TIME@@", fmtTime(b * 0.08))
            .replace("@@KEYS@@", JSONObject(SEARCH_KEYS as Map<*, *>).toString())
            .replace("@@SITES@@", JSONObject(SITE_ALIASES as Map<*, *>).toString())
            .replace("@@ENGINE@@", JSONObject.quote(engineUrl()))
        tab.web.loadDataWithBaseURL("file:///android_asset/", page, "text/html", "utf-8", null)
    }

    // ------------------------------------------------------------- SS Search
    private fun htmlEsc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

    private fun safeHref(u: String): String =
        if (u.startsWith("http://") || u.startsWith("https://")) htmlEsc(u) else "#"

    private fun fetchInstant(q: String): JSONObject? {
        return try {
            val url = java.net.URL(
                "https://api.duckduckgo.com/?q=" + URLEncoder.encode(q, "UTF-8") +
                    "&format=json&no_html=1&skip_disambig=1")
            val c = url.openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "SSBrowser/1.0 (SS Network)")
            val text = c.inputStream.bufferedReader().use { it.readText() }
            c.disconnect()
            JSONObject(text)
        } catch (e: Exception) {
            null
        }
    }

    private fun collectTopics(arr: org.json.JSONArray?, out: MutableList<Pair<String, String>>) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.has("Topics")) {
                collectTopics(o.optJSONArray("Topics"), out)
            } else {
                val t = o.optString("Text")
                val u = o.optString("FirstURL")
                if (t.isNotEmpty() && u.isNotEmpty()) out.add(Pair(t, u))
            }
        }
    }

    private fun ssSearchResponse(uri: Uri): WebResourceResponse {
        val q = (uri.getQueryParameter("q") ?: "").trim()
        val data = if (q.isEmpty()) null else fetchInstant(q)
        val html = buildSearchPage(q, data)
        return WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(html.toByteArray(Charsets.UTF_8)))
    }

    private fun buildSearchPage(q: String, data: JSONObject?): String {
        val raw = assets.open("search.html").bufferedReader().use { it.readText() }
        val qenc = URLEncoder.encode(q, "UTF-8").replace("+", "%20")
        fun pillLink(name: String, url: String) =
            "<a class=\"pill\" href=\"" + htmlEsc(url) + "\">" + htmlEsc(name) + "</a>"
        val pills = StringBuilder()
        pills.append(pillLink("YouTube", YT + qenc))
        pills.append(pillLink("Images", "https://duckduckgo.com/?iax=images&ia=images&q=" + qenc))
        pills.append(pillLink("News", "https://duckduckgo.com/?iar=news&ia=news&q=" + qenc))
        pills.append(pillLink("Maps", "https://www.google.com/maps/search/" + qenc))
        BOOKMARKS.take(4).forEach { pills.append(pillLink(it.first, it.second)) }

        val body = StringBuilder()
        if (q.isNotEmpty()) {
            var got = false
            if (data != null) {
                val heading = data.optString("Heading")
                val abstract = data.optString("AbstractText")
                val answer = data.optString("Answer")
                val definition = data.optString("Definition")
                if (heading.isNotEmpty() || abstract.isNotEmpty() || answer.isNotEmpty() || definition.isNotEmpty()) {
                    got = true
                    body.append("<div class=\"card glass\"><h4>Instant answer</h4>")
                    if (heading.isNotEmpty()) body.append("<h2>").append(htmlEsc(heading)).append("</h2>")
                    if (answer.isNotEmpty()) body.append("<p>").append(htmlEsc(answer)).append("</p>")
                    if (abstract.isNotEmpty()) {
                        body.append("<p>").append(htmlEsc(abstract)).append("</p>")
                        val au = data.optString("AbstractURL")
                        if (au.isNotEmpty()) {
                            val label = data.optString("AbstractSource").ifEmpty { "Source" }
                            body.append("<a class=\"src\" href=\"").append(safeHref(au)).append("\">")
                                .append(htmlEsc(label)).append(" &rarr;</a>")
                        }
                    }
                    if (definition.isNotEmpty()) body.append("<p>").append(htmlEsc(definition)).append("</p>")
                    body.append("</div>")
                }
                val topics = mutableListOf<Pair<String, String>>()
                collectTopics(data.optJSONArray("RelatedTopics"), topics)
                if (topics.isNotEmpty()) {
                    got = true
                    body.append("<div class=\"card glass\"><h4>Related topics</h4>")
                    topics.take(12).forEach {
                        body.append("<a class=\"topic\" href=\"").append(safeHref(it.second)).append("\">")
                            .append(htmlEsc(it.first)).append("</a>")
                    }
                    body.append("</div>")
                }
            }
            if (data == null) {
                body.append("<div class=\"card glass\"><h4>Instant answers unavailable</h4><p class=\"muted\">Could not load instant answers right now. Use the web search links below.</p></div>")
            } else if (!got) {
                body.append("<div class=\"card glass\"><h4>No instant answer</h4><p class=\"muted\">No instant answer for this search. Try the web search links below.</p></div>")
            }
        }

        val links = StringBuilder()
        listOf(
            "DuckDuckGo" to DDG, "Brave Search" to BRAVE, "Google" to GOOGLE,
            "Bing" to "https://www.bing.com/search?q=", "YouTube" to YT
        ).forEach { links.append(pillLink(it.first, it.second + qenc)).append(" ") }

        return raw
            .replace("@@TITLE@@", htmlEsc(q) + " - SS Search")
            .replace("@@QUERY@@", htmlEsc(q))
            .replace("@@QENC@@", qenc)
            .replace("@@PILLS@@", pills.toString())
            .replace("@@BODY@@", body.toString())
            .replace("@@WEBLINKS@@", links.toString())
            .replace("@@KEYS@@", JSONObject(SEARCH_KEYS as Map<*, *>).toString())
            .replace("@@SITES@@", JSONObject(SITE_ALIASES as Map<*, *>).toString())
    }

    // --------------------------------------------------------------- shields
    private fun hostBlocked(host: String?): Boolean {
        val h = (host ?: return false).lowercase()
        return BLOCKED_DOMAINS.any { h == it || h.endsWith(".$it") }
    }

    private fun toggleShields() {
        shieldsOn = !shieldsOn
        toast(if (shieldsOn) "SS Shields on" else "SS Shields off")
        current?.web?.reload()
    }

    // ---------------------------------------------------------------- webview
    private fun tabOf(view: WebView?): Tab? = tabs.firstOrNull { it.web === view }

    private fun configure(tab: Tab) {
        val web = tab.web
        val s = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.setSupportMultipleWindows(true)
        s.javaScriptCanOpenWindowsAutomatically = true
        s.mediaPlaybackRequiresUserGesture = false
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.userAgentString = s.userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        web.setDownloadListener { url, userAgent, contentDisposition, mime, _ ->
            try {
                val req = DownloadManager.Request(Uri.parse(url))
                req.setMimeType(mime)
                req.addRequestHeader("User-Agent", userAgent)
                CookieManager.getInstance().getCookie(url)?.let { req.addRequestHeader("Cookie", it) }
                val name = URLUtil.guessFileName(url, contentDisposition, mime)
                req.setTitle(name)
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                toast("Downloading $name")
            } catch (e: Exception) {
                toast("Download failed")
            }
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme ?: return false
                if (scheme in listOf("http", "https", "about", "data", "blob", "javascript", "file")) return false
                try { startActivity(Intent(Intent.ACTION_VIEW, request.url)) } catch (_: Exception) {}
                return true
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (request.url.host == SS_SEARCH_HOST) return ssSearchResponse(request.url)
                if (shieldsOn && !request.isForMainFrame && hostBlocked(request.url.host)) {
                    blocked.incrementAndGet()
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                return null
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (tab === current) updateOmni()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (shieldsOn) view.evaluateJavascript(COSMETIC_JS, null)
                if (tab === current) updateOmni()
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (tab !== current) return
                progress.progress = newProgress
                progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                tab.title = if (title.isNullOrBlank()) "New Tab" else title
            }

            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message): Boolean {
                val t = createTab(tab.incognito, null, true) ?: return false
                val transport = resultMsg.obj as WebView.WebViewTransport
                transport.webView = t.web
                resultMsg.sendToTarget()
                return true
            }

            override fun onShowFileChooser(webView: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                fileCb?.onReceiveValue(null)
                fileCb = callback
                return try {
                    picker.launch(params.createIntent())
                    true
                } catch (e: Exception) {
                    fileCb = null
                    false
                }
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) { callback.onCustomViewHidden(); return }
                customView = view
                customCb = callback
                root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
            }

            override fun onHideCustomView() { hideCustom() }
        }
    }

    private fun hideCustom() {
        customView?.let { root.removeView(it) }
        customView = null
        customCb?.onCustomViewHidden()
        customCb = null
        WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
    }

    // ------------------------------------------------------------------- menu
    private fun showMenu() {
        val engineKey = prefs.getString("engine", "ss") ?: "ss"
        val labels = mutableListOf("New tab", "New Incognito tab")
        BOOKMARKS.forEach { labels.add(it.first) }
        labels.add(if (shieldsOn) "Turn SS Shields off" else "Turn SS Shields on")
        labels.add("Search engine: " + (ENGINES[engineKey]?.first ?: "SS Search") + " (change)")
        labels.add("Share page")
        labels.add("Quit")
        AlertDialog.Builder(this)
            .setItems(labels.toTypedArray()) { _, i ->
                val b = BOOKMARKS.size
                when {
                    i == 0 -> createTab(false, null, false)
                    i == 1 -> createTab(true, null, false)
                    i < 2 + b -> createTab(current?.incognito == true, BOOKMARKS[i - 2].second, false)
                    i == 2 + b -> toggleShields()
                    i == 3 + b -> cycleEngine()
                    i == 4 + b -> sharePage()
                    else -> finishAndRemoveTask()
                }
            }
            .show()
    }

    private fun cycleEngine() {
        val keys = ENGINES.keys.toList()
        val cur = prefs.getString("engine", "ss") ?: "ss"
        val next = keys[(keys.indexOf(cur) + 1) % keys.size]
        prefs.edit().putString("engine", next).apply()
        toast("Search engine: " + ENGINES[next]!!.first)
    }

    private fun sharePage() {
        val u = current?.web?.url ?: return
        if (u.startsWith("file:///android_asset")) return
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, u)
        }
        startActivity(Intent.createChooser(i, "Share link"))
    }
}
