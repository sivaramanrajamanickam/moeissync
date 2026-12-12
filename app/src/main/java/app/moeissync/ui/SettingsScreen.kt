package app.moeissync.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moeissync.App
import app.moeissync.BuildConfig
import app.moeissync.CrashReporter
import app.moeissync.MainVm
import app.moeissync.Screen
import app.moeissync.data.Prefs
import android.webkit.CookieManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun copyText(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

fun shareText(ctx: Context, subject: String, text: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(i, subject))
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(sub, fontSize = 12.sp, color = Color.Gray)
        }
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainVm) {
    val app = App.instance
    val ctx = LocalContext.current
    var login by remember { mutableStateOf(app.creds.load()) }
    var autoLogin by remember { mutableStateOf(app.prefs.autoLogin) }
    var proof by remember { mutableStateOf(app.prefs.showProof) }
    var base by remember { mutableStateOf(app.prefs.edatangBase) }
    var forget by remember { mutableStateOf(false) }
    var testCrash by remember { mutableStateOf(false) }
    val crashCount = remember { CrashReporter.list(ctx).size }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { vm.screen = Screen.Home }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Section("idMe login") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, null, tint = Indigo)
                        Text(
                            login?.let { "  Saved: " + maskIc(it.ic) } ?: "  No login saved",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text("Stored encrypted on this phone only.", fontSize = 12.sp, color = Color.Gray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.askCreds = true }) { Text(if (login == null) "Add login" else "Change login") }
                        if (login != null) OutlinedButton(onClick = { forget = true }) { Text("Forget") }
                    }
                    SwitchRow("Log in automatically", "Fill in and submit idMe for you when MOEIS asks", autoLogin) {
                        autoLogin = it; app.prefs.autoLogin = it
                    }
                    TextButton(onClick = { vm.startLogin() }) { Text("Open idMe login now") }
                }
            }
            item { PathwaySection() }
            item {
                Section("After Simpan & Sahkan") {
                    SwitchRow("Show MOEIS page and screenshot", "Opens the real MOEIS page so you can see and save proof", proof) {
                        proof = it; app.prefs.showProof = it
                    }
                }
            }
            item {
                Section("eDatang") {
                    OutlinedTextField(
                        value = base, onValueChange = { base = it },
                        label = { Text("eDatang website") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { app.prefs.edatangBase = base; Toast.makeText(ctx, "Saved", Toast.LENGTH_SHORT).show() }) { Text("Save") }
                        TextButton(onClick = { base = Prefs.DEFAULT_EDATANG; app.prefs.edatangBase = base }) { Text("Reset") }
                    }
                    TextButton(onClick = {
                        app.prefs.clearNameLinks()
                        Toast.makeText(ctx, "Name links cleared", Toast.LENGTH_SHORT).show()
                    }) { Text("Clear saved name links") }
                }
            }
            item {
                Section("Crash reports") {
                    Text(if (crashCount == 0) "No reports yet. 🎉" else "$crashCount report(s) saved on this phone.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.screen = Screen.Crashes }) { Text("View reports") }
                        TextButton(onClick = { testCrash = true }) { Text("Test crash") }
                    }
                }
            }
            item {
                Text(
                    "MOEIS Sync ${BuildConfig.VERSION_NAME}",
                    fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(4.dp),
                )
            }
        }
    }

    if (forget) AlertDialog(
        onDismissRequest = { forget = false },
        title = { Text("Forget idMe login?") },
        text = { Text("Your saved IC number and password are deleted from this phone, and the MOEIS session is signed out.") },
        confirmButton = {
            TextButton(onClick = {
                app.creds.clear(); login = null; forget = false
                CookieManager.getInstance().removeAllCookies(null)
                vm.loggedIn = false
            }) { Text("Forget") }
        },
        dismissButton = { TextButton(onClick = { forget = false }) { Text("Cancel") } },
    )
    if (testCrash) AlertDialog(
        onDismissRequest = { testCrash = false },
        title = { Text("Test the crash reporter?") },
        text = { Text("The app will close on purpose. Open it again to see the report.") },
        confirmButton = { TextButton(onClick = { throw RuntimeException("Test crash from Settings (on purpose)") }) { Text("Crash now") } },
        dismissButton = { TextButton(onClick = { testCrash = false }) { Text("Cancel") } },
    )
}

private fun maskIc(ic: String) = if (ic.length <= 4) ic else "•".repeat(ic.length - 4) + ic.takeLast(4)

@Composable
fun CredsDialog(first: Boolean, initialIc: String, onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
    var ic by remember { mutableStateOf(initialIc) }
    var pw by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (first) "Welcome! Set up idMe login" else "Change idMe login") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Saved encrypted on this phone, so the app can log in to MOEIS for you.", fontSize = 13.sp)
                OutlinedTextField(
                    value = ic, onValueChange = { ic = it.trim() },
                    label = { Text("No. Kad Pengenalan / Passport") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                OutlinedTextField(
                    value = pw, onValueChange = { pw = it },
                    label = { Text("Kata laluan idMe") }, singleLine = true,
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = show, onCheckedChange = { show = it })
                    Text("Show password")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(ic, pw) }, enabled = ic.isNotBlank() && pw.isNotEmpty()) { Text("Save & log in") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (first) "Later" else "Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrashScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var reports by remember { mutableStateOf(CrashReporter.list(ctx)) }
    var open by remember { mutableStateOf<String?>(null) }
    val fmt = remember { SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Crash reports", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (reports.isNotEmpty()) {
                        IconButton(onClick = {
                            shareText(ctx, "MOEIS Sync reports", reports.joinToString("\n\n==========\n\n") { it.text() })
                        }) { Icon(Icons.Default.Share, "Share all") }
                        IconButton(onClick = { CrashReporter.clear(ctx); reports = emptyList() }) { Icon(Icons.Default.Delete, "Delete all") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (reports.isEmpty()) item { Text("No reports. Crashes and failed steps are saved here so you can send them for fixing.") }
            items(reports, key = { it.file.name }) { r ->
                Card(
                    onClick = { open = if (open == r.file.name) null else r.file.name },
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (r.file.name.startsWith("crash")) "💥 Crash" else "⚠️ Failed step", fontWeight = FontWeight.Bold)
                        Text(fmt.format(Date(r.time)), fontSize = 12.sp, color = Color.Gray)
                        Text(r.title, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        if (open == r.file.name) Text(r.text(), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Row {
                            TextButton(onClick = { copyText(ctx, "Report", r.text()) }) { Text("Copy") }
                            TextButton(onClick = { shareText(ctx, "MOEIS Sync report", r.text()) }) { Text("Share") }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun PathwaySection() {
    val prefs = App.instance.prefs
    val ctx = LocalContext.current
    var login by remember { mutableStateOf(prefs.idmeLoginUrl) }
    var apps by remember { mutableStateOf(prefs.idmeAppsUrl) }
    var link by remember { mutableStateOf(prefs.appLinkText) }
    var keh by remember { mutableStateOf(prefs.kehadiranUrl) }
    Section("Login pathway") {
        Text(
            "The app follows these steps after idMe login. If a link changes, edit it here, or open the idMe page " +
                "during login and tap through yourself once: the app remembers the link you tapped and the Kehadiran page you reach.",
            fontSize = 12.sp, color = Color.Gray,
        )
        OutlinedTextField(login, { login = it }, label = { Text("1. idMe login page") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(apps, { apps = it }, label = { Text("2. idMe Aplikasi page") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(link, { link = it }, label = { Text("3. Link to tap on Aplikasi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(keh, { keh = it }, label = { Text("4. MOEIS Kehadiran page") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                prefs.idmeLoginUrl = login; prefs.idmeAppsUrl = apps; prefs.appLinkText = link; prefs.kehadiranUrl = keh
                Toast.makeText(ctx, "Pathway saved", Toast.LENGTH_SHORT).show()
            }) { Text("Save") }
            TextButton(onClick = {
                prefs.resetPathway()
                login = prefs.idmeLoginUrl; apps = prefs.idmeAppsUrl; link = prefs.appLinkText; keh = prefs.kehadiranUrl
            }) { Text("Reset to default") }
        }
    }
}
