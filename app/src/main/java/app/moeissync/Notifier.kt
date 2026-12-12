package app.moeissync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Shows a notification when a step fails (and when an upload succeeds). */
object Notifier {
    private const val CH_ERR = "errors"
    private const val CH_OK = "results"
    private var nextId = 100

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CH_ERR, "Failed steps", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Tells you when login, import or upload fails" }
            )
            nm.createNotificationChannel(
                NotificationChannel(CH_OK, "Upload results", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    private fun canPost(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun post(ctx: Context, channel: String, title: String, text: String, icon: Int) {
        if (!canPost(ctx)) return
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(nextId++, n) }
    }

    fun failed(ctx: Context, step: String, message: String) =
        post(ctx, CH_ERR, "MOEIS Sync: $step failed", message, android.R.drawable.stat_notify_error)

    fun warn(ctx: Context, title: String, message: String) =
        post(ctx, CH_ERR, title, message, android.R.drawable.stat_notify_error)

    fun done(ctx: Context, title: String, message: String) =
        post(ctx, CH_OK, title, message, android.R.drawable.stat_sys_upload_done)
}
