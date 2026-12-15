package app.expenseaudit.work

import android.Manifest
import android.annotation.SuppressLint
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
import app.expenseaudit.R
import app.expenseaudit.core.Finding
import app.expenseaudit.core.Severity
import app.expenseaudit.ui.MainActivity

object Notifier {
    private const val ALERTS = "alerts"
    private const val REMINDERS = "reminders"
    private const val GROUP = "audit"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(ALERTS, "Spending alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Budgets, large spends, double entries and charges"
        })
        nm.createNotificationChannel(NotificationChannel(REMINDERS, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Statement imports and daily logging"
        })
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Shows each finding; returns the ones actually shown. Permission is checked by [canNotify]. */
    @SuppressLint("MissingPermission")
    fun show(context: Context, findings: List<Finding>): List<Finding> {
        if (findings.isEmpty() || !canNotify(context)) return emptyList()
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_AUDIT, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val nm = NotificationManagerCompat.from(context)
        try {
            findings.take(6).forEach { f ->
                val channel = if (f.severity == Severity.INFO) REMINDERS else ALERTS
                val n = NotificationCompat.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_launcher)
                    .setContentTitle(f.title)
                    .setContentText(f.detail)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(f.detail))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setGroup(GROUP)
                    .build()
                nm.notify(f.key.hashCode(), n)
            }
            if (findings.size > 1) {
                nm.notify(GROUP.hashCode(), NotificationCompat.Builder(context, ALERTS)
                    .setSmallIcon(R.drawable.ic_launcher)
                    .setContentTitle("${findings.size} things to check")
                    .setContentIntent(open)
                    .setGroup(GROUP).setGroupSummary(true).setAutoCancel(true)
                    .build())
            }
        } catch (e: SecurityException) {
            return emptyList()
        }
        return findings
    }
}
