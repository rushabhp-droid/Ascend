package com.ascend.workout.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ascend.workout.AscendApplication
import com.ascend.workout.MainActivity
import com.ascend.workout.R
import com.ascend.workout.domain.model.TimerMode
import com.ascend.workout.domain.util.WorkoutMath

class RestTimerService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = (application as AscendApplication).container.timerManager
        when (intent?.action) {
            ACTION_ADJUST_MINUS_15 -> manager.adjustSeconds(-15)
            ACTION_ADJUST_PLUS_15 -> manager.adjustSeconds(15)
            ACTION_SKIP -> manager.skip()
            ACTION_STOP -> {
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC_NOTIFICATION -> Unit
        }

        val state = manager.state.value
        if (!state.isActive) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        ensureOngoingChannel()
        val notification = buildOngoingNotification(state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                ONGOING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(ONGOING_NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun ensureOngoingChannel() {
        val channel = NotificationChannel(
            ONGOING_CHANNEL_ID,
            "Active Rest Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Displays live rest countdown controls on the notification shade and lock screen"
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.createNotificationChannel(channel)
    }

    private fun buildOngoingNotification(state: RestTimerState): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                setPackage(packageName)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val minus15Intent = actionPendingIntent(ACTION_ADJUST_MINUS_15, 11)
        val plus15Intent = actionPendingIntent(ACTION_ADJUST_PLUS_15, 12)
        val skipIntent = actionPendingIntent(ACTION_SKIP, 13)

        val title = when (state.mode) {
            TimerMode.REST -> "Rest Timer"
            TimerMode.EMOM -> "EMOM · Round ${state.currentRound}/${state.totalRounds}"
            TimerMode.CIRCUIT -> "Circuit · R${state.currentRound}/${state.totalRounds} (${state.phase.label})"
        }
        val contentText = buildString {
            if (state.exerciseName.isNotBlank()) {
                append(state.exerciseName)
                append(" · ")
            }
            if (state.isPaused) {
                append("Paused at ")
                append(WorkoutMath.formatDurationSeconds(state.remainingSeconds.toLong()))
            } else {
                append(WorkoutMath.formatDurationSeconds(state.remainingSeconds.toLong()))
                append(" remaining")
            }
        }

        val endWallTimeMs = System.currentTimeMillis() + state.remainingSeconds * 1000L

        return NotificationCompat.Builder(this, ONGOING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)
            .setUsesChronometer(state.isRunning)
            .setChronometerCountDown(state.isRunning)
            .setWhen(if (state.isRunning) endWallTimeMs else System.currentTimeMillis())
            .addAction(0, "-15s", minus15Intent)
            .addAction(0, "+15s", plus15Intent)
            .addAction(0, "Skip", skipIntent)
            .build()
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, RestTimerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_SYNC_NOTIFICATION = "com.ascend.workout.timer.ACTION_SYNC"
        const val ACTION_STOP = "com.ascend.workout.timer.ACTION_STOP"
        const val ACTION_ADJUST_MINUS_15 = "com.ascend.workout.timer.ACTION_MINUS_15"
        const val ACTION_ADJUST_PLUS_15 = "com.ascend.workout.timer.ACTION_PLUS_15"
        const val ACTION_SKIP = "com.ascend.workout.timer.ACTION_SKIP"

        private const val ONGOING_CHANNEL_ID = "ascend_rest_timer_live"
        private const val ONGOING_NOTIFICATION_ID = 1002

        fun sync(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            val intent = Intent(context, RestTimerService::class.java).apply {
                action = ACTION_SYNC_NOTIFICATION
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, RestTimerService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.applicationContext.stopService(intent)
            }
        }
    }
}
