package app.margin.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.margin.data.Repository

class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STOP) {
            Repository.init(context)
            Repository.stopTimer()
        }
    }

    companion object {
        const val ACTION_STOP = "app.margin.STOP_TIMER"
    }
}
