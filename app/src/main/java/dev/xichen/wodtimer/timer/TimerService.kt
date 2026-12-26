package dev.xichen.wodtimer.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import dev.xichen.wodtimer.MainActivity
import dev.xichen.wodtimer.R
import dev.xichen.wodtimer.WodTimerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class TimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observation: Job? = null

    /** Keeps the CPU running so cues stay on time while the screen is off. */
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WodTimer:activeTimer")
            .apply { setReferenceCounted(false) }
    }
    private val openApp by lazy {
        // Bring the existing task forward instead of stacking a second MainActivity on top of it.
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = (application as WodTimerApplication).timerController
        val initial = controller.state.value
        startForeground(NOTIFICATION_ID, notification(initial))
        observation?.cancel()
        observation = scope.launch {
            var lastKey: String? = null
            controller.state.filterNotNull().collect { state ->
                val key = notificationText(state)
                if (key != lastKey) {
                    lastKey = key
                    updateWakeLock(state.status)
                    getSystemService(NotificationManager::class.java)
                        .notify(NOTIFICATION_ID, notification(state))
                }
                if (state.status == TimerStatus.IDLE || state.status == TimerStatus.FINISHED) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    // The visible time changes every second, so each update renews the short timeout while time is running.
    private fun updateWakeLock(status: TimerStatus) {
        if (status == TimerStatus.PREPARING || status == TimerStatus.RUNNING) wakeLock.acquire(WAKE_LOCK_TIMEOUT_MILLIS)
        else releaseWakeLock()
    }

    private fun releaseWakeLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun createChannel() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Active timer", NotificationManager.IMPORTANCE_LOW),
        )
    }

    private fun notification(state: TimerSnapshot?): Notification {
        val text = state?.let(::notificationText) ?: "Timer active"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(state?.config?.workoutName ?: state?.config?.mode?.title() ?: "WOD Timer")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "active_timer"
        private const val NOTIFICATION_ID = 42
        private const val WAKE_LOCK_TIMEOUT_MILLIS = 60_000L
    }
}

internal fun notificationText(state: TimerSnapshot): String {
    val label = if (state.status == TimerStatus.PAUSED) "PAUSED" else state.phase.name
    val clock = when {
        state.phase == TimerPhase.PREPARING -> formatClock((state.preStartRemainingSeconds ?: 0) * 1_000L)
        // Must change every second during a set as well, because that is what keeps the wake lock alive.
        state.setElapsedMillis != null -> formatElapsed(state.setElapsedMillis)
        state.activeMode is TimerMode.ForTime -> formatElapsed(state.activeElapsedMillis)
        else -> formatClock(state.intervalRemainingMillis ?: state.remainingMillis ?: state.elapsedMillis)
    }
    return "$label · $clock"
}
