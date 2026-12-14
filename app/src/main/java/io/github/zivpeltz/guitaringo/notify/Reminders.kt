package io.github.zivpeltz.guitaringo.notify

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
import io.github.zivpeltz.guitaringo.GuitaringoApp
import io.github.zivpeltz.guitaringo.MainActivity
import io.github.zivpeltz.guitaringo.R
import io.github.zivpeltz.guitaringo.data.streakFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object Reminders {
    const val ACTION_REMIND = "io.github.zivpeltz.guitaringo.REMIND"
    private const val CHANNEL_ID = "daily_reminder"
    private const val NOTIFICATION_ID = 1
    /** The alarm may fire up to this long after the chosen time; inexact alarms need no special permission. */
    private const val WINDOW_MS = 10 * 60 * 1000L

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Schedules the next reminder, or cancels it when [enabled] is false. Safe to call repeatedly. */
    fun schedule(context: Context, enabled: Boolean, hour: Int, minute: Int, now: LocalDateTime = LocalDateTime.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context)
        alarms.cancel(pi)
        if (!enabled) return
        var next = now.toLocalDate().atTime(hour, minute)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pi)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Daily practice reminder", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "One reminder a day if you haven't practised yet"
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Text for the reminder, depending on the streak at stake. */
    fun message(streak: Int, minutesLeft: Int): Pair<String, String> = when {
        streak > 0 -> "Keep your $streak-day streak 🔥" to "$minutesLeft minutes of practice keeps it alive."
        else -> "Time to pick up the guitar 🎸" to "A $minutesLeft-minute session starts a new streak."
    }

    fun show(context: Context, title: String, text: String) {
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission") // checked in canNotify
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
    }
}

/** Fires the daily reminder, and re-schedules it after a reboot or app update. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as GuitaringoApp).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val settings = container.settings.current()
                if (intent.action == Reminders.ACTION_REMIND && settings.reminderEnabled) {
                    val days = container.progress.days.first()
                    val today = days.find { it.date == LocalDate.now().toString() }
                    val seconds = today?.practiceSeconds ?: 0
                    if (today?.goalMet != true && seconds < settings.goalSeconds) {
                        val streak = streakFor(days, settings.goalSeconds).current
                        val minutesLeft = ((settings.goalSeconds - seconds + 59) / 60).coerceAtLeast(1)
                        val (title, text) = Reminders.message(streak, minutesLeft)
                        Reminders.show(context, title, text)
                    }
                }
                Reminders.schedule(context, settings.reminderEnabled, settings.reminderHour, settings.reminderMinute)
            } finally {
                pending.finish()
            }
        }
    }
}
