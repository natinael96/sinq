package com.sinq.app.ui.devotion

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.sinq.app.MainActivity
import com.sinq.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val KNOTS = 41

/** The next count: a finished rope begins again at its first knot. */
internal fun nextKnot(at: Int): Int = if (at >= KNOTS) 1 else at + 1

/**
 * The knot in the hand, held outside the page so that the volume buttons can move
 * it while the screen is off. In memory only: what was counted is written nowhere.
 */
internal object RopeCount {
    private val knot = MutableStateFlow(0)
    val at: StateFlow<Int> = knot.asStateFlow()

    /** Whether a knot is felt as it passes. */
    @Volatile var vibrates = true

    /** The page is in front and the volume buttons are its own. */
    @Volatile var takesKeys = false

    private var lastPress = 0L
    private var held = false
    private var hearsRelease = false

    fun put(at: Int) {
        knot.value = at
    }

    fun next(context: Context) {
        knot.value = nextKnot(knot.value)
        if (vibrates) buzz(context, last = knot.value == KNOTS)
    }

    /** True when the press was the rope's. One press is one knot, however long it is held. */
    fun onKey(context: Context, event: KeyEvent): Boolean {
        if (!takesKeys || event.keyCode !in VOLUME_KEYS) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) next(context)
        return true
    }

    /**
     * Whether a volume step heard with the screen off is a new press. A held button goes on
     * sending steps, and letting go is a step of 0. Where a phone never reports the letting go,
     * only the steps that follow each other quickly can be told apart.
     */
    fun isNewPress(direction: Int, now: Long): Boolean {
        if (direction == 0) {
            held = false
            hearsRelease = true
            return false
        }
        val quiet = now - lastPress
        val fresh = if (hearsRelease) !held || quiet > LOST_MS else quiet >= REPEAT_MS
        lastPress = now
        held = true
        return fresh
    }

    private val VOLUME_KEYS = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN)
    private const val REPEAT_MS = 150L
    private const val LOST_MS = 1_500L
}

/**
 * A short touch for a knot, a long one for the end of the rope. Sent as an alarm's:
 * the person asked for it by name, and any other kind is dropped once the screen is
 * off, in battery saver, or where touch feedback is turned off for the whole phone.
 */
@Suppress("DEPRECATION")
private fun buzz(context: Context, last: Boolean) {
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
    val length = if (last) 450L else 45L
    val kind = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(length, VibrationEffect.DEFAULT_AMPLITUDE), kind)
        } else vibrator.vibrate(length, kind)
    }
}

/**
 * Keeps the rope in the hand while the screen is off.
 *
 * With the screen off Android gives the volume buttons to whichever media session is
 * playing. This one plays nothing; it says its volume is its own, and takes each step
 * as a knot. It runs only from the rope's page, and ends with it: see [PrayerRopeScreen].
 */
class RopeService : Service() {

    private var session: MediaSession? = null
    private var awake: PowerManager.WakeLock? = null
    private val main = Handler(Looper.getMainLooper())
    private val forgotten = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val started = runCatching {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(intent),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
            )
        }.isSuccess
        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (session == null) listen()
        stayAwake()
        return START_NOT_STICKY
    }

    private fun listen() {
        session = MediaSession(this, "rope").apply {
            setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 0, 0f).build())
            // Without a callback, even an empty one, Android never passes the steps on.
            setCallback(object : MediaSession.Callback() {}, main)
            setPlaybackToRemote(object : VolumeProvider(VOLUME_CONTROL_RELATIVE, 2, 1) {
                override fun onAdjustVolume(direction: Int) {
                    if (!RopeCount.isNewPress(direction, SystemClock.uptimeMillis())) return
                    RopeCount.next(this@RopeService)
                    stayAwake()
                }
            })
            isActive = true
        }
    }

    /** Awake enough to answer the next press, and gone when a rope is put down and forgotten. */
    private fun stayAwake() {
        val lock = awake ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sinq:rope").apply { setReferenceCounted(false) }.also { awake = it }
        lock.acquire(FORGOTTEN_MS + 1_000)
        main.removeCallbacks(forgotten)
        main.postDelayed(forgotten, FORGOTTEN_MS)
    }

    private fun notification(intent: Intent): Notification {
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, title, NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, RopeService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(intent.getStringExtra(EXTRA_TEXT))
            .setContentIntent(open)
            .addAction(0, intent.getStringExtra(EXTRA_STOP), stop)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) = stopSelf()

    override fun onDestroy() {
        main.removeCallbacks(forgotten)
        session?.release()
        awake?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "prayer_rope"
        private const val NOTIFICATION_ID = 41_041
        private const val ACTION_STOP = "com.sinq.app.ROPE_STOP"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_STOP = "stop"
        private const val FORGOTTEN_MS = 15 * 60 * 1_000L

        /** From the page while it is in front, the only time Android lets such a service begin. */
        fun start(context: Context, title: String, text: String, stop: String) {
            runCatching {
                context.startService(
                    Intent(context, RopeService::class.java)
                        .putExtra(EXTRA_TITLE, title).putExtra(EXTRA_TEXT, text).putExtra(EXTRA_STOP, stop),
                )
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RopeService::class.java))
        }
    }
}
