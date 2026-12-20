package com.example.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MorningCurveApp
import com.example.R

class AlarmRingingService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        val alarmId = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1) ?: -1
        val label = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "早安鬧鐘"
        val difficulty = intent?.getStringExtra(AlarmScheduler.EXTRA_DIFFICULTY) ?: "STANDARD"
        val snoozeMinutes = intent?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 5) ?: 5
        val vibrate = intent?.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true) ?: true
        val playBriefing = intent?.getBooleanExtra(AlarmScheduler.EXTRA_PLAY_BRIEFING, true) ?: true
        val snoozeCount = intent?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0) ?: 0

        val notification = buildRingingNotification(
            alarmId = alarmId,
            label = label,
            difficulty = difficulty,
            snoozeMinutes = snoozeMinutes,
            vibrate = vibrate,
            playBriefing = playBriefing,
            snoozeCount = snoozeCount,
        )
        startForeground(NOTIFICATION_ID, notification)

        startAlarmSound()
        if (vibrate) {
            startVibration()
        }

        // Attempt to open full-screen ringing UI immediately
        val ringingIntent = buildRingingActivityIntent(
            alarmId, label, difficulty, snoozeMinutes, vibrate, playBriefing, snoozeCount,
        )
        runCatching { startActivity(ringingIntent) }

        return START_STICKY
    }

    override fun onDestroy() {
        stopPlaybackAndVibration()
        super.onDestroy()
    }

    private fun startAlarmSound() {
        stopPlaybackOnly()
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return

        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(applicationContext, alarmUri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                isLooping = true
                prepare()
                start()
            }
        }
    }

    private fun startVibration() {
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
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        }
    }

    private fun stopPlaybackOnly() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun stopPlaybackAndVibration() {
        stopPlaybackOnly()
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopAlarmAndSelf() {
        stopPlaybackAndVibration()
        stopForeground(STOP_FOREGROUND_REMOVE)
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
            .setContentText("順著 S 形滑動即可關閉鬧鐘，或點擊延後 $snoozeMinutes 分鐘")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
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
