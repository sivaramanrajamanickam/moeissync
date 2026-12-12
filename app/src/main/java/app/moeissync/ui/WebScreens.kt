package app.moeissync.ui

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.moeissync.App
import app.moeissync.CrashReporter
import app.moeissync.MainVm
import app.moeissync.Notifier
import app.moeissync.Screen
import app.moeissync.data.Logic
import app.moeissync.net.Moeis
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private class LoginState {
    var submits = 0; var hops = 0; var clicks = 0; var done = false; var web: WebView? = null
    var lastClickText: String? = null; var lastClickHref: String? = null
    val trace = mutableListOf<String>()
}

/** Lets the page tell the app which link the user tapped, so the path can be learned. */
private class Recorder(val state: LoginState) {
    @android.webkit.JavascriptInterface
    fun clicked(text: String?, href: String?) {
        state.lastClickText = text?.trim()?.take(80)
        state.lastClickHref = href
    }
}

private const val RECORD_JS = """
(function(){
  if (window.__moeisRec) return; window.__moeisRec = true;
  document.addEventListener('click', function(e){
    var a = e.target && e.target.closest ? e.target.closest('a') : null;
    if (a && window.MoeisSyncRec) MoeisSyncRec.clicked((a.innerText || '').trim(), a.href || '');
  }, true);
})()
"""

/** On idMe's Aplikasi page: tap the app link (e.g. Pengurusan Murid) in this same window. */
private fun clickAppJs(text: String) = """
(function(text){
  window.open = function(u){ if (u) location.href = u; return null; };
  var links = Array.prototype.slice.call(document.querySelectorAll('a'));
  var t = text.toLowerCase();
  function txt(x){ return (x.innerText || '').trim().toLowerCase(); }
  var a = links.filter(function(x){ return txt(x) === t; })[0]
       || links.filter(function(x){ return t && txt(x).indexOf(t) >= 0; })[0]
       || links.filter(function(x){ return /moeispel/.test(x.href) && txt(x); })[0];
  if (!a) return 'notfound';
  a.removeAttribute('target');
  a.click();
  return 'clicked:' + (a.innerText || '').trim();
})(${JSONObject.quote(text)})
"""
private class ProofState { var web: WebView? = null; var injected = false }

private const val IDME_LOGIN = "https://idme.moe.gov.my/login"

/**
 * idMe login has two pages (recorded 12 Dec 2026):
 *  1. /login: IC number box (#ic) + "Daftar Masuk".
 *  2. /loginverification/...: shows your security phrase; tick #check_log
 *     ("Ya, ini adalah Kata Kunci Keselamatan saya"), which reveals #password and
 *     the #log_open_form "Daftar Masuk" button.
 * Then idMe lands on /home.
 */
private fun autofillJs(ic: String, pw: String, submit: Boolean) = """
(function(ic, pw, submit){
  function vis(e){ return !!(e && (e.offsetWidth || e.offsetHeight || e.getClientRects().length)); }
  function setVal(el, v){
    var d = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value');
    d.set.call(el, v);
    el.dispatchEvent(new Event('input', {bubbles:true}));
    el.dispatchEvent(new Event('change', {bubbles:true}));
  }
  function visibleSubmit(scope){
    var list = (scope || document).querySelectorAll('button[type=submit],input[type=submit],button');
    for (var i = 0; i < list.length; i++) {
      var b = list[i];
      if (vis(b) && /daftar masuk|log ?masuk|login/i.test(b.innerText || b.value || '')) return b;
    }
    return null;
  }
  var icEl = document.getElementById('ic') || document.querySelector('input[name=ic]');
  var cb = document.getElementById('check_log') || document.querySelector('input[name=check]');
  var pwEl = document.getElementById('password') || document.querySelector('input[type=password]');
  if (cb && !vis(icEl)) {
    if (!cb.checked) cb.click();
    setTimeout(function(){
      if (pwEl) setVal(pwEl, pw);
      if (submit) setTimeout(function(){
        var b = document.getElementById('log_open_form');
        if (!vis(b)) b = visibleSubmit(pwEl && pwEl.form);
        if (b) b.click();
      }, 400);
    }, 600);
    return 'pw';
  }
  if (vis(icEl)) {
    setVal(icEl, ic);
    if (submit) setTimeout(function(){
      var b = visibleSubmit(icEl.form);
      if (b) b.click(); else if (icEl.form) icEl.form.submit();
    }, 400);
    return 'ic';
  }
  return '';
})(${JSONObject.quote(ic)}, ${JSONObject.quote(pw)}, $submit)
"""

@SuppressLint("SetJavaScriptEnabled")
private fun newWebView(ctx: Context): WebView = WebView(ctx).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.loadWithOverviewMode = true
    settings.useWideViewPort = true
    settings.builtInZoomControls = true
    settings.displayZoomControls = false
    settings.javaScriptCanOpenWindowsAutomatically = true
    settings.setSupportMultipleWindows(false)
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(vm: MainVm) {
    val app = App.instance
    val ctx = LocalContext.current
    var status by remember { mutableStateOf("Opening idMe…") }
    var loading by remember { mutableStateOf(true) }
    val state = remember { LoginState() }
    // The idMe pages stay hidden behind a progress card unless the user wants to see them
    // or the app needs their help.
    var showPage by remember { mutableStateOf(app.creds.load() == null || !app.prefs.autoLogin) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Log in to idMe", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { vm.screen = Screen.Home }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { state.submits = 0; state.hops = 0; state.clicks = 0; state.web?.loadUrl(app.prefs.idmeLoginUrl) }) {
                        Icon(Icons.Default.Refresh, "Start again")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (showPage) Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(status, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { state.web?.loadUrl(Moeis.TABGURU) }) { Text("I'm logged in, open MOEIS") }
                        if (app.creds.load() != null) TextButton(onClick = { showPage = false }) { Text("Hide page") }
                    }
                }
            }
            if (loading && showPage) LinearProgressIndicator(Modifier.fillMaxWidth())
          Box(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    newWebView(c).also { wv ->
                        state.web = wv
                        wv.webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) { loading = true }

                            override fun onPageFinished(view: WebView, url: String) {
                                loading = false
                                if (state.done) return
                                val u = Uri.parse(url)
                                val host = u.host ?: ""
                                val path = (u.path ?: "").lowercase()
                                state.trace += host + (u.path ?: "")
                                val prefs = app.prefs
                                val appsPath = Uri.parse(prefs.idmeAppsUrl).path?.lowercase() ?: "/list_aplikasi"
                                if (host.contains("idme")) view.evaluateJavascript(RECORD_JS, null)
                                fun stuck(msg: String) {
                                    status = msg
                                    showPage = true
                                    CrashReporter.write(ctx, null, Exception("Login path stuck: $msg\nPages: " + state.trace.joinToString(" > ")), fatal = false)
                                    Notifier.failed(ctx, "Opening MOEIS", msg)
                                }
                                when {
                                    host.startsWith("moeispel") && (url.startsWith(Moeis.TABGURU) ||
                                        (showPage && path.contains("kehadiran"))) -> {
                                        state.done = true
                                        status = "Logged in ✓"
                                        // Learn the path if the user tapped through it themselves.
                                        if (!url.startsWith(Moeis.TABGURU)) prefs.kehadiranUrl = url.substringBefore("?")
                                        val clicked = state.lastClickText
                                        if (showPage && !clicked.isNullOrBlank() && state.lastClickHref?.contains("moeispel") == true) {
                                            prefs.appLinkText = clicked
                                        }
                                        CookieManager.getInstance().flush()
                                        vm.onLoginSuccess()
                                    }
                                    host.startsWith("moeispel") -> {
                                        if (state.hops++ < 4) { status = "Opening Pengurusan Sahsiah → Kehadiran…"; view.loadUrl(Moeis.TABGURU) }
                                        else stuck("Couldn't reach Kehadiran. Open it from the MOEIS menu; the app will remember it.")
                                    }
                                    host.contains("idme") && path.startsWith(appsPath) -> {
                                        if (state.clicks++ < 3) {
                                            status = "Opening ${prefs.appLinkText}…"
                                            view.evaluateJavascript(clickAppJs(prefs.appLinkText)) { r ->
                                                if (r?.contains("notfound") == true) stuck("Couldn't find \"${prefs.appLinkText}\" on the Aplikasi page. Tap it yourself; the app will remember it.")
                                            }
                                        } else stuck("Pengurusan Murid didn't open. Tap it yourself; the app will remember it.")
                                    }
                                    // Any other idMe page after login (usually /home): go to Aplikasi.
                                    host.contains("idme") && !path.contains("login") && !path.contains("lupa") &&
                                        !path.contains("daftar") && !path.contains("register") && !path.contains("reset") -> {
                                        if (state.hops++ < 4) { status = "Logged in to idMe. Opening Aplikasi…"; view.loadUrl(prefs.idmeAppsUrl) }
                                        else stuck("Stuck on idMe. Tap Aplikasi → Pengurusan Murid yourself.")
                                    }
                                    host.contains("idme") -> {
                                        val creds = app.creds.load()
                                        if (creds == null) {
                                            status = "Type your IC number and password to log in."
                                            showPage = true
                                        } else {
                                            val auto = app.prefs.autoLogin && state.submits < 4
                                            view.evaluateJavascript(autofillJs(creds.ic, creds.password, auto)) { r ->
                                                val did = r?.trim('"') ?: ""
                                                if (did.isNotEmpty()) {
                                                    if (auto) {
                                                        state.submits++
                                                        status = if (did == "ic") "Step 1 of 2: IC number…" else "Step 2 of 2: ticking your security phrase and entering password…"
                                                    } else status = "Filled in. Tap Daftar Masuk."
                                                }
                                                if (app.prefs.autoLogin && state.submits >= 4 && did.isNotEmpty()) {
                                                    status = "Auto login stopped after 4 tries. Check your password in Settings, or log in by hand."
                                                    showPage = true
                                                    Notifier.failed(ctx, "idMe login", "Auto login didn't get through. Check your saved password.")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        wv.addJavascriptInterface(Recorder(state), "MoeisSyncRec")
                        wv.loadUrl(app.prefs.idmeLoginUrl)
                    }
                },
                onRelease = { it.stopLoading(); it.destroy(); state.web = null },
            )
            if (!showPage) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(20.dp))
                        Text("Logging in to idMe", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(status, fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(24.dp))
                        OutlinedButton(onClick = { showPage = true }) { Text("Show idMe page") }
                        TextButton(onClick = { vm.screen = Screen.Home }) { Text("Cancel") }
                    }
                }
            }
          }
        }
    }
}

private fun capture(v: WebView, caption: String): Bitmap? = runCatching {
    if (v.width == 0 || v.height == 0) return null
    val band = 64
    val bmp = Bitmap.createBitmap(v.width, v.height + band, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(android.graphics.Color.WHITE)
    v.draw(c)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0xFF3949AB.toInt()
    c.drawRect(0f, v.height.toFloat(), v.width.toFloat(), (v.height + band).toFloat(), p)
    p.color = android.graphics.Color.WHITE
    p.textSize = 30f
    c.drawText(caption, 20f, v.height + band * 0.65f, p)
    bmp
}.getOrNull()

private fun saveToGallery(ctx: Context, bmp: Bitmap, name: String): Boolean = runCatching {
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MOEIS Sync")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    } else {
        val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return false
        java.io.File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    true
}.getOrDefault(false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProofScreen(vm: MainVm) {
    val ctx = LocalContext.current
    val target = vm.proofTarget
    var loading by remember { mutableStateOf(true) }
    var shot by remember { mutableStateOf<Bitmap?>(null) }
    var showShot by remember { mutableStateOf(false) }
    val state = remember { ProofState() }
    val caption = target?.let { "MOEIS · ${it.className} · ${Logic.moeisDate(it.date)} · " +
        SimpleDateFormat("d MMM yyyy h:mm a", Locale.getDefault()).format(Date()) } ?: "MOEIS"

    fun takeShot() {
        state.web?.let { w -> capture(w, caption)?.let { shot = it; showShot = true } }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("MOEIS page", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { vm.screen = Screen.Home }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = { takeShot() }) { Text("Screenshot") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (target != null) {
                Text(
                    "${target.className} · ${Logic.moeisDate(target.date)}. If the page shows another class or date, pick it on the page.",
                    fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    newWebView(c).also { wv ->
                        state.web = wv
                        wv.webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String) {
                                loading = false
                                if (state.injected || target == null || !url.startsWith(Moeis.TABGURU)) return
                                state.injected = true
                                val js = """
                                    (function(k, d){ try {
                                      var jq = window.jQuery; if (!jq) return 'nojq';
                                      jq('select[name=txtNamakelas]').val(k);
                                      jq('input[name=tkh_HH]').val(d);
                                      if (jq.fn.dataTable) jq.fn.dataTable.tables({api:true}).ajax.reload();
                                      var t = document.querySelector('table'); if (t) t.scrollIntoView();
                                      return 'ok';
                                    } catch(e) { return 'err ' + e.message; } })(${JSONObject.quote(target.classId)}, ${JSONObject.quote(Logic.moeisDate(target.date))})
                                """.trimIndent()
                                view.evaluateJavascript(js, null)
                                if (App.instance.prefs.showProof) {
                                    Handler(Looper.getMainLooper()).postDelayed({ if (state.web != null) takeShot() }, 4000)
                                }
                            }
                        }
                        wv.loadUrl(Moeis.TABGURU)
                    }
                },
                onRelease = { it.stopLoading(); it.destroy(); state.web = null },
            )
        }
    }

    val bmp = shot
    if (showShot && bmp != null) {
        AlertDialog(
            onDismissRequest = { showShot = false },
            title = { Text("Screenshot") },
            text = {
                Image(
                    bmp.asImageBitmap(), contentDescription = "MOEIS screenshot",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                )
            },
            confirmButton = {
                Button(onClick = {
                    val name = "MOEIS_${target?.className?.replace(" ", "_") ?: "kelas"}_${System.currentTimeMillis()}.png"
                    val ok = saveToGallery(ctx, bmp, name)
                    Toast.makeText(ctx, if (ok) "Saved to Pictures/MOEIS Sync" else "Couldn't save the image", Toast.LENGTH_SHORT).show()
                    showShot = false
                }) { Text("Save to gallery") }
            },
            dismissButton = { TextButton(onClick = { showShot = false }) { Text("Close") } },
        )
    }
}
