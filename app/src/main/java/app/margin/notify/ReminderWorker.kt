package app.margin.notify

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.margin.data.Repository

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        Repository.init(applicationContext)
        val data = Repository.current
        if (data.settings.remindersOn) {
            Notifications.showRevisitReminder(applicationContext, data.dueThoughts().size)
        }
        return Result.success()
    }
}
