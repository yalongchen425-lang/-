package com.example.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.MainActivity
import com.example.data.local.AlarmEntity
import com.example.data.model.RepeatDayUtils
import java.util.Calendar

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun canUseFullScreenIntent(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificationManager.canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun createFullScreenIntentSettingsIntent(): Intent {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = pkgUri
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        return if (primary.resolveActivity(context.packageManager) != null) {
            primary
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
    }

    fun createExactAlarmSettingsIntent(): Intent {
        val pkgUri = Uri.parse("package:${context.packageName}")
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = pkgUri
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = pkgUri
            }
        }
    }

    fun scheduleAlarm(alarm: AlarmEntity): Long? {
        if (!alarm.enabled || alarm.id <= 0) return null
        val triggerMillis = calculateNextTriggerMillis(alarm.hour, alarm.minute, alarm.repeatDaysMask)
        val pendingIntent = buildTriggerPendingIntent(alarm)

        if (canScheduleExactAlarms()) {
            val showIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val showPending = PendingIntent.getActivity(
                context,
                alarm.id,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val info = AlarmManager.AlarmClockInfo(triggerMillis, showPending)
            runCatching {
                alarmManager.setAlarmClock(info, pendingIntent)
            }.onFailure {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent,
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent,
            )
        }
        return triggerMillis
    }

    fun scheduleSnooze(
        alarmId: Int,
        label: String,
        difficultyName: String,
        snoozeMinutes: Int,
        vibrate: Boolean,
        playBriefing: Boolean,
        snoozeCount: Int,
    ): Long {
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_ALARM_LABEL, "$label（延後提醒）")
            putExtra(EXTRA_DIFFICULTY, difficultyName)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_PLAY_BRIEFING, playBriefing)
            putExtra(EXTRA_IS_SNOOZE, true)
            putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
        }
        val requestCode = SNOOZE_REQUEST_OFFSET + alarmId.coerceAtLeast(1)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent,
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent,
            )
        }
        return triggerMillis
    }

    fun cancelAlarm(alarmId: Int) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarmId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildTriggerPendingIntent(alarm: AlarmEntity): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_ALARM_LABEL, alarm.label)
            putExtra(EXTRA_DIFFICULTY, alarm.difficultyName)
            putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
            putExtra(EXTRA_VIBRATE, alarm.vibrate)
            putExtra(EXTRA_PLAY_BRIEFING, alarm.playBriefingAfterDismiss)
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_SNOOZE_COUNT, 0)
        }
        return PendingIntent.getBroadcast(
            context,
            alarm.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_ALARM_TRIGGER = "com.example.action.ALARM_TRIGGER"
        const val ACTION_ALARM_SNOOZE = "com.example.action.ALARM_SNOOZE"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_LABEL = "extra_alarm_label"
        const val EXTRA_DIFFICULTY = "extra_difficulty"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_PLAY_BRIEFING = "extra_play_briefing"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
        const val EXTRA_OPEN_BRIEFING = "extra_open_briefing"
        private const val SNOOZE_REQUEST_OFFSET = 50_000

        fun calculateNextTriggerMillis(hour: Int, minute: Int, repeatDaysMask: Int): Long {
            val now = Calendar.getInstance()
            val candidate = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (repeatDaysMask == 0) {
                if (candidate.timeInMillis <= now.timeInMillis + 1_000L) {
                    candidate.add(Calendar.DAY_OF_YEAR, 1)
                }
                return candidate.timeInMillis
            }

            for (dayOffset in 0..7) {
                val probe = (candidate.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                }
                if (probe.timeInMillis <= now.timeInMillis + 1_000L) continue
                val calDay = probe.get(Calendar.DAY_OF_WEEK)
                val dayIndex = RepeatDayUtils.CALENDAR_DAYS.indexOf(calDay)
                if (dayIndex >= 0 && RepeatDayUtils.isDaySelected(repeatDaysMask, dayIndex)) {
                    return probe.timeInMillis
                }
            }
            if (candidate.timeInMillis <= now.timeInMillis) {
                candidate.add(Calendar.DAY_OF_YEAR, 1)
            }
            return candidate.timeInMillis
        }

        fun formatCountdown(triggerMillis: Long): String {
            val diffMinutes = ((triggerMillis - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
            val days = diffMinutes / (60 * 24)
            val hours = (diffMinutes % (60 * 24)) / 60
            val minutes = diffMinutes % 60
            return when {
                days > 0 -> "${days} 天 ${hours} 小時後響鈴"
                hours > 0 && minutes > 0 -> "${hours} 小時 ${minutes} 分鐘後響鈴"
                hours > 0 -> "${hours} 小時後響鈴"
                minutes > 0 -> "${minutes} 分鐘後響鈴"
                else -> "不到 1 分鐘後響鈴"
            }
        }
    }
}
