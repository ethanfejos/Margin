package app.margin.notify

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.margin.R
import app.margin.data.Repository
import app.margin.data.Sound
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Plays the chosen background sound while the reading timer runs.
 * It holds the timer's own notification, so there is still just one notification.
 */
class SoundService : Service() {
    private val engine = SoundEngine()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Repository.init(this)
        val d = Repository.current
        val timer = d.activeTimer
        val book = timer?.let { d.book(it.bookId) }
        val sound = d.settings.sound
        val notification = if (timer != null && book != null) {
            Notifications.buildTimer(this, book, timer.startedAt, label(sound))
        } else {
            NotificationCompat.Builder(this, "timer")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Margin")
                .build()
        }
        try {
            ServiceCompat.startForeground(
                this, Notifications.ID_TIMER, notification,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
            )
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (timer == null || book == null || sound == Sound.NONE) {
            stopSelf()
            return START_NOT_STICKY
        }
        engine.start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        engine.stop()
        val d = Repository.current
        val timer = d.activeTimer
        if (timer != null) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            d.book(timer.bookId)?.let { Notifications.showTimer(this, it, timer.startedAt) }
        } else {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            Notifications.cancelTimer(this)
        }
        super.onDestroy()
    }

    companion object {
        /** Starts or stops playback to match the timer and the chosen sound. */
        fun sync(context: Context) {
            val d = Repository.current
            val intent = Intent(context, SoundService::class.java)
            val want = d.activeTimer != null && d.settings.sound != Sound.NONE
            try {
                if (want) ContextCompat.startForegroundService(context, intent) else context.stopService(intent)
            } catch (_: Exception) {
                // Android refuses to start it from the background; it starts next time the app is opened.
            }
        }

        fun label(s: Sound): String? = when (s) {
            Sound.RAIN -> "Rain"
            Sound.FIRE -> "Fireplace"
            Sound.LIBRARY -> "Quiet library"
            Sound.NONE -> null
        }
    }
}

/** Streams synthesised ambience to an AudioTrack on its own thread, with gentle fades. */
class SoundEngine {
    @Volatile private var stopping = false
    @Volatile private var thread: Thread? = null

    @Synchronized
    fun start() {
        stopping = false
        if (thread?.isAlive == true) return
        thread = Thread({ loop() }, "margin-sound").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        stopping = true
    }

    private fun loop() {
        val rate = 44100
        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(rate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, 8192) * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            return
        }
        val synth = Synth(rate)
        val buf = ShortArray(2048)
        var gain = 0f
        track.play()
        try {
            while (true) {
                val settings = Repository.current.settings
                val target = if (stopping || settings.sound == Sound.NONE) 0f else settings.soundVolume
                for (i in buf.indices) {
                    gain += (target - gain) * 0.00008f
                    val v = synth.next(settings.sound) * gain
                    buf[i] = (v.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
                }
                track.write(buf, 0, buf.size)
                if (stopping && gain < 0.002f) break
            }
        } finally {
            runCatching { track.stop() }
            track.release()
            synchronized(this) { if (thread === Thread.currentThread()) thread = null }
        }
    }
}

/** Small noise-based synthesiser for rain, a fire and a quiet room. */
private class Synth(private val rate: Int) {
    private val rnd = Random(42)
    private fun white() = rnd.nextFloat() * 2f - 1f

    // shared filter state
    private var lp1 = 0f
    private var lp2 = 0f
    private var lp3 = 0f
    private var brown = 0f
    private var t = 0L

    // rain
    private var dropEnv = 0f
    private var dropDecay = 0.99f
    private var dropLp = 0f

    // fire
    private var crackEnv = 0f
    private var crackDecay = 0.99f
    private var popEnv = 0f
    private var roar = 0f

    // library
    private var pageLeft = 0
    private var pageLen = 1
    private var pageLp = 0f

    fun next(sound: Sound): Float {
        t++
        val w = white()
        brown = (brown + 0.02f * w) / 1.02f
        return when (sound) {
            Sound.RAIN -> rain(w)
            Sound.FIRE -> fire(w)
            Sound.LIBRARY -> library(w)
            Sound.NONE -> 0f
        }
    }

    private fun rain(w: Float): Float {
        lp1 += 0.10f * (w - lp1)
        lp2 += 0.55f * (w - lp2)
        val hiss = w - lp2
        val swell = 0.85f + 0.15f * sin(2.0 * PI * 0.07 * t / rate).toFloat()
        if (rnd.nextFloat() < 55f / rate) {
            dropEnv = 0.15f + rnd.nextFloat() * 0.45f
            dropDecay = 0.985f + rnd.nextFloat() * 0.01f
        }
        dropEnv *= dropDecay
        dropLp += 0.35f * (w - dropLp)
        val drop = (w - dropLp) * dropEnv
        return (lp1 * 0.9f + hiss * 0.18f) * swell * 1.2f + drop * 0.6f
    }

    private fun fire(w: Float): Float {
        lp1 += 0.0004f * (w - lp1)
        roar = 0.7f + lp1 * 12f
        val rumble = brown * 3.2f * roar.coerceIn(0.4f, 1.3f)
        if (rnd.nextFloat() < 7f / rate) {
            crackEnv = 0.4f + rnd.nextFloat() * 0.6f
            crackDecay = 0.975f + rnd.nextFloat() * 0.02f
        }
        if (rnd.nextFloat() < 35f / rate) popEnv = 0.05f + rnd.nextFloat() * 0.15f
        crackEnv *= crackDecay
        popEnv *= 0.9f
        lp2 += 0.5f * (w - lp2)
        val crack = (w - lp2) * (crackEnv + popEnv)
        return rumble * 1.1f + crack * 0.7f
    }

    private fun library(w: Float): Float {
        lp1 += 0.05f * (brown - lp1)
        val room = lp1 * 2.4f
        if (pageLeft <= 0 && rnd.nextFloat() < 1f / (rate * 22f)) {
            pageLen = (rate * (0.45f + rnd.nextFloat() * 0.35f)).toInt()
            pageLeft = pageLen
        }
        var page = 0f
        if (pageLeft > 0) {
            val p = 1f - pageLeft.toFloat() / pageLen
            val env = sin(PI * p).toFloat()
            pageLp += 0.25f * (w - pageLp)
            lp3 += 0.02f * (pageLp - lp3)
            page = (pageLp - lp3) * env * env * 0.35f
            pageLeft--
        }
        return room * 1.5f + page * 1.4f
    }
}
