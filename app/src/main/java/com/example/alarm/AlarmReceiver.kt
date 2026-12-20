package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.MorningCurveApp
import com.example.data.model.WeeklyRuleUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        intent ?: return
        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "早安鬧鐘"
        val difficulty = intent.getStringExtra(AlarmScheduler.EXTRA_DIFFICULTY) ?: "STANDARD"
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 5)
        val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
        val playBriefing = intent.getBooleanExtra(AlarmScheduler.EXTRA_PLAY_BRIEFING, true)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)
        val snoozeCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)

        when (intent.action) {
            AlarmScheduler.ACTION_ALARM_SNOOZE -> {
                AlarmRingingService.stop(context)
                val newCount = snoozeCount + 1
                val app = context.applicationContext as? MorningCurveApp
                app?.alarmScheduler?.scheduleSnooze(
                    alarmId = alarmId,
                    label = label,
                    difficultyName = difficulty,
                    snoozeMinutes = snoozeMinutes,
                    vibrate = vibrate,
                    playBriefing = playBriefing,
                    snoozeCount = newCount,
                )
                if (newCount > WeeklyRuleUtils.SNOOZE_WARNING_THRESHOLD) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val mode = app?.preferencesRepository?.getSettings()?.wakeMode
                            val warning = mode?.overSnoozeWarning
                            if (!warning.isNullOrBlank()) {
                                app.voiceManager.speakLoudWarning(warning)
                            }
                        } catch (_: Throwable) {
                            // Never let broadcast cleanup hang
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
            AlarmScheduler.ACTION_ALARM_TRIGGER -> {
                if (!isSnooze && alarmId > 0) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val app = context.applicationContext as? MorningCurveApp
                            app?.alarmRepository?.handleAlarmFired(alarmId)
                        } catch (_: Throwable) {
                            // Protect goAsync() from ever leaking
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
                val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
                    putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                    putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
                    putExtra(AlarmScheduler.EXTRA_DIFFICULTY, difficulty)
                    putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                    putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
                    putExtra(AlarmScheduler.EXTRA_PLAY_BRIEFING, playBriefing)
                    putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, snoozeCount)
                }
                runCatching {
                    ContextCompat.startForegroundService(context, serviceIntent)
                }
            }
        }
    }
}
