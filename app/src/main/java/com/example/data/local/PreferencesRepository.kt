package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BroadcastTone
import com.example.data.model.CalendarSourceMode
import com.example.data.model.CityPreset
import com.example.data.model.CurveDifficulty
import com.example.data.model.UserSettings
import com.example.data.model.WakeMode
import com.example.data.model.WeekLayoutMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "morning_curve_settings",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val CITY_NAME = stringPreferencesKey("city_name")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val USE_GPS = booleanPreferencesKey("use_gps")
        val OUTLOOK_ICS_URL = stringPreferencesKey("outlook_ics_url")
        val CALENDAR_SOURCE_MODE = stringPreferencesKey("calendar_source_mode")
        val SELECTED_DEVICE_CALENDAR_ID = longPreferencesKey("selected_device_calendar_id")
        val SELECTED_DEVICE_CALENDAR_NAME = stringPreferencesKey("selected_device_calendar_name")
        val BROADCAST_TONE = stringPreferencesKey("broadcast_tone")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val AUTO_PLAY_BRIEFING = booleanPreferencesKey("auto_play_briefing")
        val DEFAULT_DIFFICULTY = stringPreferencesKey("default_difficulty")
        val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val WAKE_MODE = stringPreferencesKey("wake_mode")
        val WEEK_LAYOUT_MODE = stringPreferencesKey("week_layout_mode")
    }

    val settingsFlow: Flow<UserSettings> = context.userSettingsDataStore.data.map { prefs ->
        UserSettings(
            cityName = prefs[Keys.CITY_NAME] ?: "台北",
            latitude = prefs[Keys.LATITUDE] ?: 25.0330,
            longitude = prefs[Keys.LONGITUDE] ?: 121.5654,
            useGpsLocation = prefs[Keys.USE_GPS] ?: false,
            outlookIcsUrl = prefs[Keys.OUTLOOK_ICS_URL] ?: "",
            calendarSourceMode = CalendarSourceMode.fromName(
                prefs[Keys.CALENDAR_SOURCE_MODE] ?: CalendarSourceMode.NONE.name,
            ),
            selectedDeviceCalendarId = prefs[Keys.SELECTED_DEVICE_CALENDAR_ID] ?: -1L,
            selectedDeviceCalendarName = prefs[Keys.SELECTED_DEVICE_CALENDAR_NAME] ?: "",
            broadcastTone = BroadcastTone.fromName(
                prefs[Keys.BROADCAST_TONE] ?: BroadcastTone.GENTLE.name,
            ),
            speechRate = prefs[Keys.SPEECH_RATE] ?: 0.95f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.05f,
            autoPlayBriefingAfterDismiss = prefs[Keys.AUTO_PLAY_BRIEFING] ?: true,
            defaultDifficulty = CurveDifficulty.fromName(
                prefs[Keys.DEFAULT_DIFFICULTY] ?: CurveDifficulty.STANDARD.name,
            ),
            defaultSnoozeMinutes = prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 5,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
            wakeMode = WakeMode.fromName(prefs[Keys.WAKE_MODE] ?: WakeMode.STUDENT.name),
            weekLayoutMode = WeekLayoutMode.fromName(
                prefs[Keys.WEEK_LAYOUT_MODE] ?: WeekLayoutMode.AUTO_ALTERNATE.name,
            ),
        )
    }

    suspend fun getSettings(): UserSettings = settingsFlow.first()

    suspend fun selectCity(city: CityPreset) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.CITY_NAME] = city.name
            prefs[Keys.LATITUDE] = city.latitude
            prefs[Keys.LONGITUDE] = city.longitude
            prefs[Keys.USE_GPS] = false
        }
    }

    suspend fun setGpsCoordinates(lat: Double, lon: Double, label: String = "目前位置") {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.CITY_NAME] = label
            prefs[Keys.LATITUDE] = lat
            prefs[Keys.LONGITUDE] = lon
            prefs[Keys.USE_GPS] = true
        }
    }

    suspend fun saveOutlookIcsUrl(url: String) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.OUTLOOK_ICS_URL] = url.trim()
            prefs[Keys.CALENDAR_SOURCE_MODE] = if (url.isNotBlank()) {
                CalendarSourceMode.ICS_URL.name
            } else {
                CalendarSourceMode.NONE.name
            }
        }
    }

    suspend fun selectDeviceCalendar(calendarId: Long, calendarName: String) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.SELECTED_DEVICE_CALENDAR_ID] = calendarId
            prefs[Keys.SELECTED_DEVICE_CALENDAR_NAME] = calendarName
            prefs[Keys.CALENDAR_SOURCE_MODE] = CalendarSourceMode.DEVICE_CALENDAR.name
        }
    }

    suspend fun disconnectCalendar() {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.CALENDAR_SOURCE_MODE] = CalendarSourceMode.NONE.name
            prefs[Keys.SELECTED_DEVICE_CALENDAR_ID] = -1L
            prefs[Keys.SELECTED_DEVICE_CALENDAR_NAME] = ""
        }
    }

    suspend fun setBroadcastTone(tone: BroadcastTone) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.BROADCAST_TONE] = tone.name
        }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.4f)
        }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.SPEECH_PITCH] = pitch.coerceIn(0.75f, 1.35f)
        }
    }

    suspend fun setAutoPlayBriefing(enabled: Boolean) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_PLAY_BRIEFING] = enabled
        }
    }

    suspend fun setDefaultDifficulty(difficulty: CurveDifficulty) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DIFFICULTY] = difficulty.name
        }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SNOOZE_MINUTES] = minutes.coerceIn(1, 30)
        }
    }

    suspend fun setHapticEnabled(enabled: Boolean) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.HAPTIC_ENABLED] = enabled
        }
    }

    suspend fun setWakeMode(mode: WakeMode) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.WAKE_MODE] = mode.name
        }
    }

    suspend fun setWeekLayoutMode(mode: WeekLayoutMode) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[Keys.WEEK_LAYOUT_MODE] = mode.name
        }
    }
}
