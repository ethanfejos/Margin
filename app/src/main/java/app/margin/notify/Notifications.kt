package app.margin.notify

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
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.margin.MainActivity
import app.margin.R
import app.margin.data.Book
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object Notifications {
    private const val CHANNEL_TIMER = "timer"
    private const val CHANNEL_REVISIT = "revisit"
    const val ID_TIMER = 1
    private const val ID_REVISIT = 2
    private const val WORK_REMINDER = "daily-revisit-reminder"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TIMER, "Reading timer", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows the running reading timer, including on the lock screen"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REVISIT, "Revisits", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "At most one reminder a day when thoughts are coming back"
            }
        )
    }

    private fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun openApp(context: Context, route: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (route != null) putExtra(MainActivity.EXTRA_ROUTE, route)
        }
        return PendingIntent.getActivity(
            context, route.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun showTimer(context: Context, book: Book, startedAt: Long) {
        if (!canPost(context)) return
        try {
            NotificationManagerCompat.from(context).notify(ID_TIMER, buildTimer(context, book, startedAt))
        } catch (_: SecurityException) {
        }
    }

    fun buildTimer(context: Context, book: Book, startedAt: Long, sound: String? = null): android.app.Notification {
        val stop = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, TimerActionReceiver::class.java).setAction(TimerActionReceiver.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF3B7A55.toInt())
            .setContentTitle("Reading ${book.title}")
            .setContentText(listOfNotNull(book.author.ifBlank { null }, sound).joinToString(" · ").ifBlank { "Reading timer running" })
            .setWhen(startedAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp(context, "session/${book.id}"))
            .addAction(0, "Keep a thought", PendingIntent.getActivity(
                context, 7,
                Intent(context, app.margin.QuickKeepActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ))
            .addAction(0, "Stop", stop)
            .build()
    }

    fun cancelTimer(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_TIMER)
    }

    fun showRevisitReminder(context: Context, count: Int) {
        if (!canPost(context) || count <= 0) return
        val text = if (count == 1) "1 thought is coming back today" else "$count thoughts are coming back today"
        val n = NotificationCompat.Builder(context, CHANNEL_REVISIT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Time to revisit")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, "revisit"))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_REVISIT, n)
        } catch (_: SecurityException) {
        }
    }

    /** One check a day, around 9am, posting only if something is due. */
    fun scheduleDailyReminder(context: Context) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(LocalTime.of(9, 0))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMinutes()

        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_REMINDER, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
