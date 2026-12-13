package app.margin

import android.app.Application
import app.margin.data.Repository
import app.margin.notify.Notifications

class MarginApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repository.init(this)
        Notifications.createChannels(this)
        Notifications.scheduleDailyReminder(this)
        // Bring back the lock-screen timer if the app was killed while it was running.
        Repository.current.activeTimer?.let { t ->
            Repository.current.book(t.bookId)?.let { Notifications.showTimer(this, it, t.startedAt) }
        }
    }
}
