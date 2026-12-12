package app.moeissync

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import app.moeissync.ui.AppTheme
import app.moeissync.ui.CrashScreen
import app.moeissync.ui.CredsDialog
import app.moeissync.ui.HomeScreen
import app.moeissync.ui.LoginScreen
import app.moeissync.ui.ProofScreen
import app.moeissync.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        val pendingCrash = CrashReporter.takePending(this)
        setContent {
            AppTheme {
                val vm: MainVm = viewModel()
                var crash by remember { mutableStateOf(pendingCrash) }
                BackHandler(enabled = vm.screen != Screen.Home) {
                    vm.screen = if (vm.screen == Screen.Crashes) Screen.Settings else Screen.Home
                }
                when (vm.screen) {
                    Screen.Home -> HomeScreen(vm)
                    Screen.Login -> LoginScreen(vm)
                    Screen.Proof -> ProofScreen(vm)
                    Screen.Settings -> SettingsScreen(vm)
                    Screen.Crashes -> CrashScreen(onBack = { vm.screen = Screen.Settings })
                    Screen.OtherClass -> app.moeissync.ui.OtherClassScreen(vm)
                }
                if (vm.askCreds) {
                    CredsDialog(
                        first = App.instance.creds.load() == null,
                        initialIc = App.instance.creds.load()?.ic ?: "",
                        onSave = { ic, pw -> vm.saveCreds(ic, pw) },
                        onDismiss = { vm.askCreds = false },
                    )
                }
                crash?.let { c ->
                    AlertDialog(
                        onDismissRequest = { crash = null },
                        title = { Text("The app closed unexpectedly last time") },
                        text = { Text("A crash report was saved: ${c.title}\n\nYou can view and copy it in Settings → Crash reports.") },
                        confirmButton = {
                            TextButton(onClick = { crash = null; vm.screen = Screen.Crashes }) { Text("View report") }
                        },
                        dismissButton = { TextButton(onClick = { crash = null }) { Text("Close") } },
                    )
                }
            }
        }
    }
}
