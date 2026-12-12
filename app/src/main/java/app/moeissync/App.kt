package app.moeissync

import android.app.Application
import app.moeissync.data.Creds
import app.moeissync.data.Prefs

class App : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var creds: Creds
        private set

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        instance = this
        prefs = Prefs(this)
        creds = Creds(this)
        Notifier.createChannel(this)
    }

    companion object {
        lateinit var instance: App
            private set
    }
}
