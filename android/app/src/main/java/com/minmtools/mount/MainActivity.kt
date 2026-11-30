package com.minmtools.mount

import android.app.UiModeManager
import android.os.Build
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.WindowManager
import android.webkit.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.time.ZonedDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private val export by lazy { androidx.lifecycle.ViewModelProvider(this)[BackupExport::class.java] }
    private val files get() = export.files
    private val years by lazy { getSharedPreferences("trusted-time", MODE_PRIVATE) }
    private var pendingImport: String? = null
    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        val action = selection
        selection = null
        if (result.resultCode == RESULT_OK && uri?.scheme == "content") io.execute {
            try {
                when (action) {
                    "import" -> {
                        val raw = files.readDocument(uri).toString(Charsets.UTF_8)
                        runOnUiThread { pendingImport = raw; deliverImport() }
                    }
                    "folder" -> {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                        mirrors.execute {
                            runCatching { files.choose(uri); files.mirror() }
                                .onFailure { script("mountNotice('Could not save on this device')") }
                            script("window.mountStatus?.()")
                        }
                    }
                }
            } catch (_: Exception) {
                script("mountNotice(" + JSONObject.quote(if(action=="import") "This file is not a valid Mount backup" else "Could not save on this device") + ")")
            }
        }
    }
    private val exportPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data?.data == null) export.failed()
        else export.destination(if (result.resultCode == RESULT_OK) result.data?.data else null)
    }

    private fun renderExport() {
        if (ready) {
            val phase = export.phase.value ?: "idle"
            val selected = if (phase == "location") JSONArray(export.sections).toString() else "null"
            script("window.mountExportStatus?.(" + JSONObject.quote(phase) + "," + selected + ")")
        }
    }

    private var selection: String? = null
    private var ready = false

    private fun deliverImport() {
        if (!ready) return
        pendingImport?.let { script("mountImport(" + JSONObject.quote(it) + ")"); pendingImport = null }
    }

    private fun script(code: String) = runOnUiThread {
        if (!isDestroyed && web.url == PAGE) web.evaluateJavascript(code, null)
    }

    private fun queueMirror() {
        if (!mirrorQueued.compareAndSet(false, true)) return
        mirrors.execute {
            mirrorQueued.set(false)
            runCatching { files.mirror() }
            script("window.mountStatus?.()")
        }
    }

    private val launchColors by lazy { getSharedPreferences("launch-colors", MODE_PRIVATE) }
    private var appliedDark: Boolean? = null

    private fun launchDark(): Boolean {
        val systemDark = getColor(R.color.mount_canvas) == Color.BLACK
        return launchColors.getBoolean("dark", systemDark)
    }

    private fun applyTheme(dark: Boolean) {
        val background = if (dark) Color.BLACK else Color.WHITE
        (web.parent as? android.view.View)?.setBackgroundColor(background)
        WindowCompat.getInsetsController(window, web).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        selection = saved?.getString("picker")
        web = WebView(this).apply {
            alpha = 0f
            defaultFocusHighlightEnabled = false
            setBackgroundColor(Color.TRANSPARENT)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        // Apply insets outside the document so fixed HTML controls stay above the IME.
        val frame = android.widget.FrameLayout(this)
        WebView.setWebContentsDebuggingEnabled((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0)
        ViewCompat.setOnApplyWindowInsetsListener(frame) { view, insets ->
            val area = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(area.left,area.top,area.right,area.bottom)
            insets
        }
        frame.setBackgroundColor(if (launchDark()) Color.BLACK else Color.WHITE)
        frame.addView(web)
        setContentView(frame)
        applyTheme(launchDark())
        val loader = WebViewAssetLoader.Builder().addPathHandler("/assets/",WebViewAssetLoader.AssetsPathHandler(this)).build()
        web.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            blockNetworkLoads = true
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, req: WebResourceRequest): WebResourceResponse =
                loader.shouldInterceptRequest(req.url) ?: WebResourceResponse("text/plain","utf-8",403,"Forbidden",emptyMap(),null)
            override fun shouldOverrideUrlLoading(v: WebView, req: WebResourceRequest): Boolean {
                if(req.isForMainFrame && req.hasGesture()) browse(req.url)
                return true
            }
            override fun onPageFinished(v: WebView, url: String) {
                ready = url == PAGE
                if (ready) web.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        if (isDestroyed) return
                        web.evaluateJavascript(
                            "document.documentElement.dataset.motion === 'off' || matchMedia('(prefers-reduced-motion: reduce)').matches"
                        ) { reduced ->
                            if (!isDestroyed) {
                                if (reduced == "true") web.alpha = 1f
                                else web.animate().alpha(1f).setDuration(160).start()
                            }
                        }
                    }
                })
                deliverImport()
                renderExport()
                script("window.mountSetTrustedYear?.(" + years.getInt("year",2026) + ")")
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onJsPrompt(v: WebView, url: String, message: String, value: String?, result: JsPromptResult): Boolean {
                if (url != PAGE || !message.startsWith("mount:")) { result.cancel(); return true }
                val op = message.removePrefix("mount:")
                when (op) {
                    "browse" -> { result.confirm(""); browse(Uri.parse(value.orEmpty())) }
                    "export" -> { result.confirm(""); export.start() }
                    "exportSections" -> {
                        result.confirm("")
                        val selected = value.orEmpty().split(',').filter(String::isNotEmpty).toSet()
                        export.updateSections(selected)
                    }
                    "chooseExportLocation" -> { result.confirm(""); export.chooseLocation() }
                    "dismissExport" -> { result.confirm(""); export.dismiss() }
                    "folder","import" -> { result.confirm(""); select(op) }
                    "launchTheme" -> result.confirm(if (launchDark()) "dark" else "light")
                    "locales" -> result.confirm(android.content.res.Resources.getSystem().configuration.locales.toLanguageTags())
                    "year" -> result.confirm(years.getInt("year",2026).toString())
                    else -> io.execute {
                        val reply = runCatching {
                            when(op) {
                                "load" -> files.read()
                                "save" -> { files.save(requireNotNull(value)); "ok" }
                                "status" -> files.status()
                                else -> error("Unknown command")
                            }
                        }
                        runOnUiThread { if (!isDestroyed) reply.fold({ result.confirm(it) }, { result.cancel() }) }
                        if (op == "save" && reply.isSuccess) {
                            val dark = JSONObject(value.orEmpty()).getJSONObject("preferences").getString("theme") == "dark"
                            runOnUiThread {
                                if (!isDestroyed && appliedDark != dark) {
                                    appliedDark = dark
                                    launchColors.edit().putBoolean("dark", dark).apply()
                                    if (Build.VERSION.SDK_INT >= 31) {
                                        val mode = if (dark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
                                        getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
                                    }
                                    applyTheme(dark)
                                }
                            }
                            queueMirror()
                        }
                    }
                }
                return true
            }
        }
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("!!window.mountBack?.()") { if(it!="true") finish() }
            }
        })
        export.phase.observe(this) { phase ->
            renderExport()
            if (phase == "choose") {
                export.choosing()
                try {
                    exportPicker.launch(Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .setType("application/json").addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_LOCAL_ONLY, true).putExtra(Intent.EXTRA_TITLE, "mount-backup.json"))
                } catch (_: android.content.ActivityNotFoundException) { export.failed() }
            }
        }
        web.loadUrl(PAGE)
        Thread {
            runCatching {
                val connection = URL("https://minm.tools/").openConnection() as HttpsURLConnection
                try {
                    connection.requestMethod="HEAD"
                    connection.instanceFollowRedirects=false
                    connection.useCaches=false
                    connection.connectTimeout=5000
                    connection.readTimeout=5000
                    if(connection.responseCode in 200..299) {
                        val date = ZonedDateTime.parse(connection.getHeaderField("Date"),DateTimeFormatter.RFC_1123_DATE_TIME)
                        val year = date.withZoneSameInstant(ZoneOffset.UTC).year
                        if(year in 2026..9999 && years.edit().putInt("year",year).commit()) script("window.mountSetTrustedYear?.($year)")
                    }
                } finally { connection.disconnect() }
            }
        }.start()
    }

    private fun select(action: String) {
        if(selection!=null)return
        val intent = when(action) {
            "folder" -> Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(
                DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")
            )
            else -> Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE)
        }.putExtra(Intent.EXTRA_LOCAL_ONLY,true)
        selection=action
        try { picker.launch(intent) } catch (_: android.content.ActivityNotFoundException) {
            selection=null
            script("mountNotice('Could not save on this device')")
        }
    }

    private fun browse(uri: Uri) {
        if(uri.scheme in listOf("https","http") && !uri.host.isNullOrBlank()) runCatching {
            startActivity(Intent(Intent.ACTION_VIEW,uri).addCategory(Intent.CATEGORY_BROWSABLE))
        }
    }
    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putString("picker",selection) }
    override fun onDestroy() { web.destroy(); super.onDestroy() }
    companion object {
        private const val PAGE = "https://appassets.androidplatform.net/assets/web/index.html"
        private val mirrorQueued = AtomicBoolean(false)
        private val mirrors = Executors.newSingleThreadExecutor()
        private val io = Executors.newSingleThreadExecutor()
    }
}
