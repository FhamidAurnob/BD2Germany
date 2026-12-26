package com.bd2germany.app.data.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.MainActivity
import com.bd2germany.app.R
import com.bd2germany.app.domain.Deadlines
import com.bd2germany.app.domain.ReminderPlan
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Wakes up for the next deadline alert, also after a restart or an app update.
 * Android may deliver the alarm somewhat after 9:00 to save battery, which is fine for a date.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = (context.applicationContext as BD2GermanyApplication).reminderRepository
        ReminderAlarm.showDue(context, repo)
        ReminderAlarm.schedule(context, repo)
    }
}

object ReminderAlarm {
    private const val CHANNEL = "deadlines"

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Sets one alarm for the earliest coming alert; the receiver then sets the following one. */
    fun schedule(context: Context, repo: ReminderRepository) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val next = ReminderPlan.next(repo.reminders.value.map { it.date }, LocalDateTime.now())
        if (next == null) {
            alarms.cancel(intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent)
        }
    }

    fun showDue(context: Context, repo: ReminderRepository) {
        // Without permission nothing is marked as announced, so it can still be shown once it is allowed.
        if (!canNotify(context)) return
        val due = repo.takeDue()
        if (due.isEmpty()) return
        context.getSystemService(NotificationManager::class.java)
            ?.createNotificationChannel(NotificationChannel(CHANNEL, "Application deadlines", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val today = LocalDate.now()
        due.forEach { r ->
            val text = "Closes ${Deadlines.daysText(Deadlines.daysBetween(today, r.date))}, on ${Deadlines.format(r.date)}. Confirm the date on the official page."
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(r.title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(r.key.hashCode(), notification)
            } catch (_: SecurityException) {
                // The student turned notifications off between the check and now.
            }
        }
    }
}
