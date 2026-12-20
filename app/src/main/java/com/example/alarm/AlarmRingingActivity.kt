package com.example.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.MorningCurveApp
import com.example.data.model.CurveDifficulty
import com.example.data.model.UserSettings
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeeklyRuleUtils
import com.example.ui.screens.RingingAlarmScreen
import com.example.ui.theme.MorningCurveTheme
import java.util.concurrent.atomic.AtomicBoolean

class AlarmRingingActivity : ComponentActivity() {

    private val actionHandled = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenBehavior()

        val app = application as MorningCurveApp
        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "早安鬧鐘"
        val difficultyName = intent.getStringExtra(AlarmScheduler.EXTRA_DIFFICULTY) ?: CurveDifficulty.STANDARD.name
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 5)
        val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
        val playBriefing = intent.getBooleanExtra(AlarmScheduler.EXTRA_PLAY_BRIEFING, true)
        val initialSnoozeCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)

        setContent {
            val settings by app.preferencesRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = UserSettings(),
            )
            var weatherPreview by remember { mutableStateOf<WeatherSnapshot?>(null) }

            LaunchedEffect(settings.latitude, settings.longitude) {
                app.weatherRepository.fetchWeather(
                    cityName = settings.cityName,
                    latitude = settings.latitude,
                    longitude = settings.longitude,
                ).onSuccess { weatherPreview = it }
            }

            val isDismissSCurve = WeeklyRuleUtils.isDismissSCurve(settings.weekLayoutMode)
            val weekBadge = WeeklyRuleUtils.weekBadgeLabel(settings.weekLayoutMode)

            MorningCurveTheme(darkTheme = true) {
                RingingAlarmScreen(
                    alarmLabel = label,
                    difficulty = CurveDifficulty.fromName(difficultyName),
                    snoozeMinutes = snoozeMinutes,
                    hapticEnabled = settings.hapticFeedbackEnabled,
                    isPreviewMode = false,
                    isDismissSCurve = isDismissSCurve,
                    weekBadgeLabel = weekBadge,
                    wakeMode = settings.wakeMode,
                    snoozeCount = initialSnoozeCount,
                    weatherPreview = weatherPreview,
                    onSnooze = {
                        if (!actionHandled.compareAndSet(false, true)) return@RingingAlarmScreen
                        AlarmRingingService.stop(applicationContext)
                        val newCount = initialSnoozeCount + 1
                        app.alarmScheduler.scheduleSnooze(
                            alarmId = alarmId,
                            label = label,
                            difficultyName = difficultyName,
                            snoozeMinutes = snoozeMinutes,
                            vibrate = vibrate,
                            playBriefing = playBriefing,
                            snoozeCount = newCount,
                        )
                        val warning = if (newCount > WeeklyRuleUtils.SNOOZE_WARNING_THRESHOLD) {
                            settings.wakeMode.overSnoozeWarning
                        } else {
                            null
                        }
                        if (!warning.isNullOrBlank()) {
                            app.voiceManager.speakLoudWarning(warning)
                        }
                        finishAndRemoveTaskSafely()
                    },
                    onDismissCompleted = {
                        if (!actionHandled.compareAndSet(false, true)) return@RingingAlarmScreen
                        AlarmRingingService.stop(applicationContext)
                        if (playBriefing) {
                            val briefingIntent = Intent(applicationContext, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                                putExtra(AlarmScheduler.EXTRA_OPEN_BRIEFING, true)
                            }
                            runCatching { startActivity(briefingIntent) }
                        }
                        finishAndRemoveTaskSafely()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        actionHandled.set(false)
    }

    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations) {
            AlarmRingingService.stop(applicationContext)
        }
        super.onDestroy()
    }

    private fun finishAndRemoveTaskSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            runCatching { finishAndRemoveTask() }.onFailure { finish() }
        } else {
            finish()
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
