package com.example.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MorningCurveApp
import com.example.R
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class AlarmRingingService : Service() {

    private val audioExecutor = Executors.newSingleThreadExecutor()
    private val isStopping = AtomicBoolean(false)

    @Volatile
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        isStopping.set(false)

        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "早安鬧鐘"
        val difficulty = intent.getStringExtra(AlarmScheduler.EXTRA_DIFFICULTY) ?: "STANDARD"
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 5)
        val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
        val playBriefing = intent.getBooleanExtra(AlarmScheduler.EXTRA_PLAY_BRIEFING, true)
        val snoozeCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)

        acquireBriefWakeLock()

        val notification = buildRingingNotification(
            alarmId = alarmId,
            label = label,
            difficulty = difficulty,
            snoozeMinutes = snoozeMinutes,
            vibrate = vibrate,
            playBriefing = playBriefing,
            snoozeCount = snoozeCount,
        )

        // Android 14+ requires explicit foregroundServiceType matching Manifest
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.onFailure {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        startAlarmSoundAsync()
        if (vibrate) {
            startVibration()
        }

        // Only attempt direct activity start as a best-effort supplement to fullScreenIntent
        val ringingIntent = buildRingingActivityIntent(
            alarmId, label, difficulty, snoozeMinutes, vibrate, playBriefing, snoozeCount,
        )
        runCatching { startActivity(ringingIntent) }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isStopping.set(true)
        stopVibration()
        releaseMediaPlayerAsync()
        releaseWakeLock()
        audioExecutor.shutdown()
        super.onDestroy()
    }

    private fun acquireBriefWakeLock() {
        releaseWakeLock()
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "MorningCurve::AlarmWakeLock",
            ).apply {
                setReferenceCounted(false)
                // Cap wake lock lifetime so battery and responsiveness are always protected
                acquire(60_000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun startAlarmSoundAsync() {
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return

        audioExecutor.execute {
            if (isStopping.get()) return@execute
            releaseMediaPlayerSync()
            runCatching {
                val player = MediaPlayer()
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                player.setDataSource(applicationContext, alarmUri)
                player.isLooping = true
                player.setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (mediaPlayer === mp) mediaPlayer = null
                    true
                }
                player.setOnPreparedListener { mp ->
                    if (isStopping.get()) {
                        runCatching { mp.release() }
                        if (mediaPlayer === mp) mediaPlayer = null
                    } else {
                        runCatching { mp.start() }
                    }
                }
                mediaPlayer = player
                player.prepareAsync()
            }.onFailure {
                releaseMediaPlayerSync()
            }
        }
    }

    private fun releaseMediaPlayerAsync() {
        val playerToRelease = mediaPlayer
        mediaPlayer = null
        if (playerToRelease == null) return
        // Avoid blocking main thread when stopping or releasing binder-backed MediaPlayer
        Thread {
            runCatching {
                if (playerToRelease.isPlaying) {
                    playerToRelease.stop()
                }
            }
            runCatching {
                playerToRelease.reset()
                playerToRelease.release()
            }
        }.start()
    }

    private fun releaseMediaPlayerSync() {
        val player = mediaPlayer
        mediaPlayer = null
        player ?: return
        runCatching {
            if (player.isPlaying) player.stop()
        }
        runCatching {
            player.reset()
            player.release()
        }
    }

    private fun startVibration() {
        stopVibration()
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 450, 250, 450, 650)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(pattern, 0),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .build(),
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        }
    }

    private fun stopVibration() {
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopAlarmAndSelf() {
        isStopping.set(true)
        stopVibration()
        releaseMediaPlayerAsync()
        releaseWakeLock()
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun buildRingingActivityIntent(
        alarmId: Int,
        label: String,
        difficulty: String,
        snoozeMinutes: Int,
        vibrate: Boolean,
        playBriefing: Boolean,
        snoozeCount: Int,
    ): Intent = Intent(this, AlarmRingingActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
        putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
        putExtra(AlarmScheduler.EXTRA_DIFFICULTY, difficulty)
        putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
        putExtra(AlarmScheduler.EXTRA_PLAY_BRIEFING, playBriefing)
        putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, snoozeCount)
    }

    private fun buildRingingNotification(
        alarmId: Int,
        label: String,
        difficulty: String,
        snoozeMinutes: Int,
        vibrate: Boolean,
        playBriefing: Boolean,
        snoozeCount: Int,
    ): Notification {
        val fullScreenIntent = buildRingingActivityIntent(
            alarmId, label, difficulty, snoozeMinutes, vibrate, playBriefing, snoozeCount,
        )
        val fullScreenPending = PendingIntent.getActivity(
            this,
            alarmId.coerceAtLeast(1),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(this, AlarmReceiver::class.java).apply {
            action = AlarmScheduler.ACTION_ALARM_SNOOZE
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmScheduler.EXTRA_DIFFICULTY, difficulty)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
            putExtra(AlarmScheduler.EXTRA_PLAY_BRIEFING, playBriefing)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, snoozeCount)
        }
        val snoozePending = PendingIntent.getBroadcast(
            this,
            alarmId.coerceAtLeast(1) + 10_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, MorningCurveApp.ALARM_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(label.ifBlank { "早安鬧鐘" })
            .setContentText("點擊開啟全螢幕鬧鐘，或延後 $snoozeMinutes 分鐘")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPending, true)
            .setContentIntent(fullScreenPending)
            .addAction(0, "延後 $snoozeMinutes 分鐘", snoozePending)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.example.action.STOP_ALARM_SERVICE"
        private const val NOTIFICATION_ID = 7001

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, AlarmRingingService::class.java))
            }
        }
    }
}
