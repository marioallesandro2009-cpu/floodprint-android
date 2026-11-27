package id.bulurebus.floodprint.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.bulurebus.floodprint.MainActivity
import id.bulurebus.floodprint.R

object Notify {
    private const val RED = "alert_red"
    private const val YELLOW = "alert_yellow"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val red = NotificationChannel(RED, "Bahaya (merah)", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 250, 600, 250, 900)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
        val yellow = NotificationChannel(YELLOW, "Waspada (kuning)", NotificationManager.IMPORTANCE_HIGH)
        manager.createNotificationChannels(listOf(red, yellow))
    }

    fun show(context: Context, alert: Alert) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val red = alert.level == Level.RED
        val notification = NotificationCompat.Builder(context, if (red) RED else YELLOW)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${alert.level.label}: ${alert.siteName}")
            .setContentText(alert.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .build()
        NotificationManagerCompat.from(context).notify(alert.siteId.hashCode(), notification)
    }
}
