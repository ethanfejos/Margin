package app.margin.notify

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as AndroidSettings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import app.margin.MainActivity
import app.margin.data.Repository

/** Focus mode: Do Not Disturb during a session, and keeping other apps closed unless they're allowed. */
object Focus {
    private const val PREFS = "focus"
    private const val KEY_PREV = "prevFilter"
    private const val KEY_OURS = "dndIsOurs"

    /** Apps Margin suggests allowing the first time Focus is set up, if they're installed. */
    val suggested = listOf(
        "com.google.android.apps.youtube.music",
        "com.perlego.app",
        "com.perlego.android",
        "com.amazon.kindle",
        "com.spotify.music",
    )

    fun isActive(): Boolean {
        val d = Repository.current
        return d.activeTimer != null && d.settings.focusOn
    }

    // ---------- Do Not Disturb ----------

    fun hasDndAccess(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true

    fun dndSettingsIntent(): Intent = Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    fun startDnd(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_OURS, false)) return
        val current = nm.currentInterruptionFilter
        if (current != NotificationManager.INTERRUPTION_FILTER_ALL) return // already quiet; leave it
        prefs.edit().putInt(KEY_PREV, current).putBoolean(KEY_OURS, true).apply()
        runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
    }

    fun endDnd(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_OURS, false)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm != null && nm.isNotificationPolicyAccessGranted &&
            nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
        ) {
            runCatching { nm.setInterruptionFilter(prefs.getInt(KEY_PREV, NotificationManager.INTERRUPTION_FILTER_ALL)) }
        }
        prefs.edit().putBoolean(KEY_OURS, false).apply()
    }

    // ---------- Keeping other apps closed ----------

    fun blockerEnabled(context: Context): Boolean {
        val want = ComponentName(context, FocusAccessibilityService::class.java).flattenToString()
        val enabled = AndroidSettings.Secure.getString(context.contentResolver, AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        return enabled.split(':').any { it.equals(want, ignoreCase = true) }
    }

    fun accessibilitySettingsIntent(): Intent = Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)

    /** Packages that always stay usable: Margin, the home screen, the keyboard, calls and Settings. */
    fun alwaysAllowed(context: Context): Set<String> {
        val out = HashSet<String>()
        out += context.packageName
        out += listOf(
            "android", "com.android.systemui", "com.android.settings",
            "com.google.android.permissioncontroller", "com.android.permissioncontroller",
            "com.android.server.telecom", "com.google.android.dialer", "com.android.dialer",
            "com.samsung.android.incallui", "com.android.incallui", "com.samsung.android.dialer",
        )
        val pm = context.packageManager
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        pm.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY).forEach { out += it.activityInfo.packageName }
        context.getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.forEach { out += it.packageName }
        return out
    }
}

/**
 * Watches which app comes to the front. During Focus mode, an app that isn't allowed is
 * closed by bringing the reading session back. It reads nothing on screen except the app's name.
 */
class FocusAccessibilityService : AccessibilityService() {
    private var always: Set<String> = emptySet()
    private var lastBounce = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        Repository.init(this)
        always = Focus.alwaysAllowed(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (!Focus.isActive()) return
        if (pkg in always) return
        val allowed = Repository.current.settings.allowedApps ?: emptyList()
        if (pkg in allowed) return
        val now = System.currentTimeMillis()
        if (now - lastBounce < 1500) return
        lastBounce = now
        val bookId = Repository.current.activeTimer?.bookId ?: return
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .putExtra(MainActivity.EXTRA_ROUTE, "session/$bookId")
        )
        Toast.makeText(this, "That app is paused while you read", Toast.LENGTH_SHORT).show()
    }

    override fun onInterrupt() {}
}
