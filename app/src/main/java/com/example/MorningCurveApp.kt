package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.os.Build
import com.example.alarm.AlarmScheduler
import com.example.briefing.MorningVoiceManager
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.OutlookCalendarRepository
import com.example.data.remote.WeatherRepository
import com.example.data.repository.AlarmRepository

class MorningCurveApp : Application() {

    lateinit var database: AppDatabase
        private set
    lateinit var alarmScheduler: AlarmScheduler
        private set
    lateinit var alarmRepository: AlarmRepository
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var weatherRepository: WeatherRepository
        private set
    lateinit var outlookCalendarRepository: OutlookCalendarRepository
        private set
    lateinit var voiceManager: MorningVoiceManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        alarmScheduler = AlarmScheduler(this)
        alarmRepository = AlarmRepository(database.alarmDao(), alarmScheduler)
        preferencesRepository = PreferencesRepository(this)
        weatherRepository = WeatherRepository()
        outlookCalendarRepository = OutlookCalendarRepository(this)
        voiceManager = MorningVoiceManager(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val alarmChannel = NotificationChannel(
                ALARM_CHANNEL_ID,
                getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.alarm_channel_desc)
                setBypassDnd(true)
                enableVibration(true)
                setSound(
                    null,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .build(),
                )
            }
            manager.createNotificationChannel(alarmChannel)
        }
    }

    companion object {
        const val ALARM_CHANNEL_ID = "morning_curve_alarm_channel"
    }
}
