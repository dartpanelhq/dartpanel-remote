package com.dartpanel.remote

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.Executors

/** One screen: the page in assets/web, shown without any network of its own, and the bridge to the phone's side. */
class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var remote: Remote
    private val work = Executors.newCachedThreadPool()
    private var page: JavaScriptReplyProxy? = null
    @Volatile private var unlocked = false
    @Volatile private var confirmed = 0L      // when the owner last proved to be there, for opening access
    private var left = 0L                     // when the app went to the background
    private var outside = false               // a file chooser or the phone's own lock screen that this app opened
    private var asking = false
    private var front = false                 // the user is looking at the app
    private var again = false                 // locked while away: ask as soon as the user is back
    private var toPage: ValueCallback<Array<Uri>>? = null
    private var saving: Pair<String, (JSONObject) -> Unit>? = null
    private var reading: ((JSONObject) -> Unit)? = null
    private var restoring: String? = null

    private lateinit var chooser: ActivityResultLauncher<Intent>
    private lateinit var creator: ActivityResultLauncher<String>
    private lateinit var opener: ActivityResultLauncher<Array<String>>

    private val beat = object : Runnable { override fun run() { if (unlocked) work.execute { remote.refresh(null) }; web.postDelayed(this, 60_000) } }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(state: Bundle?) {
        super.onCreate(null); bars() // nothing of an earlier screen is taken back: the app always starts locked
        if (!BuildConfig.SHOTS) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val old = runCatching { WebViewCompat.getCurrentWebViewPackage(this)?.versionName?.substringBefore('.')?.toInt() ?: 0 }.getOrDefault(0)
        if (old < 90 || !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            setContentView(TextView(this).apply { setText(R.string.old_webview); textSize = 18f; setPadding(64, 200, 64, 64) }); return
        }
        val tell: (JSONObject) -> Unit = { s -> runOnUiThread { if (unlocked) page?.postMessage(JSONObject().put("ev", "state").put("s", s).toString()) } }
        remote = (lastCustomNonConfigurationInstance as? Remote)?.also { it.tell = tell } ?: Remote(Vault(filesDir), tell)
        chooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> outside = false; toPage?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data)); toPage = null }
        creator = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> outside = false; saved(u) }
        opener = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> outside = false; picked(u) }

        WebView.setWebContentsDebuggingEnabled(applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 || BuildConfig.SHOTS)
        web = WebView(this).apply { setBackgroundColor(ContextCompat.getColor(context, R.color.page)); isVerticalScrollBarEnabled = false; overScrollMode = WebView.OVER_SCROLL_NEVER }
        web.settings.apply { javaScriptEnabled = true; allowFileAccess = false; allowContentAccess = false; setGeolocationEnabled(false); saveFormData = false; textZoom = (resources.configuration.fontScale * 100).toInt() }
        if (android.os.Build.VERSION.SDK_INT >= 26) web.importantForAutofill = WebView.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        val files = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web.webViewClient = object : WebViewClient() {
            // The page can load the app's own files and nothing else, whatever address it names.
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse =
                files.shouldInterceptRequest(r.url) ?: WebResourceResponse("text/plain", "utf-8", 404, "Not here", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.toString() == PAGE) return false
                if (r.url.scheme == "https" && (r.url.host == "dartpanel.com" || r.url.toString() == SOURCE) && r.hasGesture()) try { startActivity(Intent(Intent.ACTION_VIEW, r.url).addCategory(Intent.CATEGORY_BROWSABLE)) } catch (_: ActivityNotFoundException) {}
                return true
            }
            override fun onRenderProcessGone(v: WebView, d: android.webkit.RenderProcessGoneDetail): Boolean { unlocked = false; recreate(); return true }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                toPage?.onReceiveValue(null); toPage = cb; outside = true
                try { chooser.launch(Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")) } catch (e: ActivityNotFoundException) { outside = false; toPage = null; return false }
                return true
            }
        }
        WebViewCompat.addWebMessageListener(web, "dpNative", setOf(ORIGIN)) { _, m, from, main, reply -> if (main && from.toString() == ORIGIN) { page = reply; m.data?.let { call(it, reply) } } }
        setContentView(web)
        ViewCompat.setOnApplyWindowInsetsListener(web) { v, i ->
            val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            (v.layoutParams as android.view.ViewGroup.MarginLayoutParams).apply { setMargins(b.left, b.top, b.right, b.bottom) }; v.requestLayout(); WindowInsetsCompat.CONSUMED
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { web.evaluateJavascript("window.dpBack ? dpBack() : false") { if (it != "true") moveTaskToBack(true) } }
        })
        web.loadUrl(PAGE)
        web.postDelayed(beat, 60_000)
    }

    @Deprecated("Deprecated in Java") override fun onRetainCustomNonConfigurationInstance(): Any? = if (::remote.isInitialized) remote else null

    /** Leaving with Home or Recents: Android may report the stop a second later, and not at all when the user comes right back. */
    override fun onUserLeaveHint() { super.onUserLeaveHint(); front = false; if (::remote.isInitialized && remote.lockAfter == 0 && !outside && !asking) lock() }
    override fun onStop() { super.onStop(); left = SystemClock.elapsedRealtime(); if (::web.isInitialized) web.removeCallbacks(beat); if (::remote.isInitialized && remote.lockAfter == 0 && !outside && !asking) lock() }
    override fun onStart() {
        super.onStart(); if (!::web.isInitialized) return
        if (unlocked && !outside && !asking && left > 0 && SystemClock.elapsedRealtime() - left >= remote.lockAfter * 60_000L) lock()
        web.removeCallbacks(beat); if (unlocked) web.post(beat) else web.postDelayed(beat, 60_000)
    }
    override fun onDestroy() { if (::web.isInitialized) { web.removeCallbacks(beat); page = null; web.destroy() }; super.onDestroy() }

    override fun onPause() { super.onPause(); front = false }
    override fun onResume() { super.onResume(); front = true; if (again && !unlocked) { again = false; page?.postMessage(JSONObject().put("ev", "ask").toString()) } }
    private fun lock() { if (!unlocked) return; again = !front; unlocked = false; confirmed = 0; page?.postMessage(JSONObject().put("ev", "lock").toString()); remote.close() }

    /** The phone's own lock: fingerprint, face, or its PIN, pattern or password. */
    private fun prove(title: String, done: (String?) -> Unit) {
        if (asking) return done("Still asking.")
        val kinds = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(kinds) != BiometricManager.BIOMETRIC_SUCCESS) return done("nolock")
        asking = true
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { asking = false; confirmed = SystemClock.elapsedRealtime(); done(null) }
            override fun onAuthenticationError(code: Int, text: CharSequence) { asking = false; done(if (code == BiometricPrompt.ERROR_USER_CANCELED || code == BiometricPrompt.ERROR_NEGATIVE_BUTTON || code == BiometricPrompt.ERROR_CANCELED) "Not confirmed. Nothing was changed." else text.toString()) }
        }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(kinds).setConfirmationRequired(false).build())
    }

    private fun call(text: String, to: JavaScriptReplyProxy) {
        val o = JSONObject(text); val id = o.getInt("id"); val m = o.getString("m"); val a = o.optJSONArray("a") ?: JSONArray()
        fun answer(r: Any?) = runOnUiThread { to.postMessage(JSONObject().put("id", id).put("r", r ?: JSONObject.NULL).toString()) }
        fun refuse(t: String) = runOnUiThread { to.postMessage(JSONObject().put("id", id).put("e", t).toString()) }
        fun later(f: () -> Any?) = work.execute { try { answer(f()) } catch (e: Told) { refuse(e.message!!) } catch (e: Exception) { refuse("Something went wrong. Try again.") } }
        when (m) {
            "unlock" -> return if (!front) { again = true; refuse("away") } else prove("Unlock DartPanel Remote") { bad -> if (bad != null) refuse(bad) else later { val said = remote.open(); runOnUiThread { unlocked = true; web.removeCallbacks(beat); web.post(beat) }; JSONObject().put("s", remote.view()).put("said", said ?: "") } }
            "setlock" -> { runCatching { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }; return answer(null) }
        }
        if (!unlocked) return refuse("The app is locked.")
        when (m) {
            "verify" -> prove("Allow full access") { bad -> if (bad != null) refuse(bad) else answer(null) }
            "act" -> {
                val what = a.getJSONObject(1); val ids = a.getJSONArray(0).let { l -> (0 until l.length()).map { l.getInt(it) } }
                // Opening needs a fresh proof on this side too, not only in the page.
                if ((what.optString("mode") == "full" || what.has("ms")) && (confirmed == 0L || SystemClock.elapsedRealtime() - confirmed > 60_000)) return refuse("Confirm it is you first.")
                if (what.optString("mode") == "full" || what.has("ms")) confirmed = 0
                later { remote.act(ids, what) }
            }
            "refresh" -> later { remote.refresh(listOf(a.getInt(0))); null }
            "probe" -> later { Ssh.probe(a.getJSONObject(0).getString("ip"), a.getJSONObject(0).getInt("port")).let { JSONObject().put("print", it.print).put("type", it.type) } }
            "add" -> later { remote.add(a.getJSONArray(0)) }
            "label" -> later { remote.label(a.getInt(0), a.getString(1)); null }
            "remove" -> later { remote.remove(a.getInt(0)) }
            "lockAfter" -> later { remote.setLock(a.getInt(0)); null }
            "lock" -> { lock(); answer(null) }
            "backup" -> prove("Save the backup") { bad -> if (bad != null) refuse(bad) else work.execute { val f = remote.backup(a.getString(0)); runOnUiThread { saving = f to { r -> to.postMessage(r.put("id", id).toString()) }; outside = true
                try { creator.launch("dartpanel-remote-backup.json") } catch (e: ActivityNotFoundException) { outside = false; refuse("This phone has no program for files.") } } } }
            "pickBackup" -> { reading = { r -> to.postMessage(r.put("id", id).toString()) }; outside = true; try { opener.launch(arrayOf("*/*")) } catch (e: ActivityNotFoundException) { outside = false; refuse("This phone has no program for files.") } }
            "restore" -> later { val f = restoring ?: throw Told("Choose the file first."); remote.restore(f, a.getString(0)).also { restoring = null; work.execute { remote.refresh(null) } } }
            else -> refuse("Not known.")
        }
    }

    private fun saved(u: Uri?) {
        val (text, tell) = saving ?: return; saving = null
        if (u == null) return tell(JSONObject().put("r", false))
        work.execute { val ok = runCatching { contentResolver.openOutputStream(u, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess; runOnUiThread { tell(if (ok) JSONObject().put("r", true) else JSONObject().put("e", "The file could not be saved.")) } }
    }

    private fun picked(u: Uri?) {
        val tell = reading ?: return; reading = null
        if (u == null) return tell(JSONObject().put("r", false))
        work.execute { val t = runCatching { contentResolver.openInputStream(u)!!.use { s -> val b = s.readNBytesCompat(32 * 1024 * 1024); String(b) } }.getOrNull(); restoring = t; runOnUiThread { tell(if (t != null) JSONObject().put("r", true) else JSONObject().put("e", "The file could not be read.")) } }
    }

    private fun java.io.InputStream.readNBytesCompat(most: Int): ByteArray { val o = java.io.ByteArrayOutputStream(); val b = ByteArray(65536); while (true) { val n = read(b); if (n < 0) break; o.write(b, 0, n); if (o.size() > most) throw Told("The file is too large.") }; return o.toByteArray() }

    /** Dark clock and battery on the light page, light ones on the dark page. */
    private fun bars() = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).run {
        val light = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK != android.content.res.Configuration.UI_MODE_NIGHT_YES
        isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
    }

    companion object { const val ORIGIN = "https://appassets.androidplatform.net"; const val PAGE = "$ORIGIN/assets/web/index.html"; const val SOURCE = "https://github.com/dartpanelhq/dartpanel-remote" }
}
