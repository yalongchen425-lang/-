package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.MorningCurveApp
import com.example.briefing.MorningScriptBuilder
import com.example.briefing.VoiceEngineStatus
import com.example.data.local.AlarmEntity
import com.example.data.model.AsyncState
import com.example.data.model.BroadcastTone
import com.example.data.model.CalendarEvent
import com.example.data.model.CalendarSourceMode
import com.example.data.model.CityPreset
import com.example.data.model.CurveDifficulty
import com.example.data.model.DeviceCalendarInfo
import com.example.data.model.UserSettings
import com.example.data.model.WakeMode
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeekLayoutMode
import com.example.data.model.WeeklyRuleUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    ALARMS("鬧鐘"),
    BRIEFING("早安播報"),
    SETTINGS("設定"),
}

data class PreviewRingingState(
    val label: String,
    val difficulty: CurveDifficulty,
    val snoozeMinutes: Int,
)

class MainViewModel(private val app: MorningCurveApp) : ViewModel() {

    val alarms: StateFlow<List<AlarmEntity>> = app.alarmRepository.alarmsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val settings: StateFlow<UserSettings> = app.preferencesRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserSettings(),
    )

    val voiceStatus: StateFlow<VoiceEngineStatus> = app.voiceManager.status
    val isSpeaking: StateFlow<Boolean> = app.voiceManager.isSpeaking

    private val _selectedTab = MutableStateFlow(AppTab.ALARMS)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _weatherState = MutableStateFlow<AsyncState<WeatherSnapshot>>(AsyncState.Idle)
    val weatherState: StateFlow<AsyncState<WeatherSnapshot>> = _weatherState.asStateFlow()

    private val _calendarState = MutableStateFlow<AsyncState<List<CalendarEvent>>>(AsyncState.Idle)
    val calendarState: StateFlow<AsyncState<List<CalendarEvent>>> = _calendarState.asStateFlow()

    private val _deviceCalendars = MutableStateFlow<List<DeviceCalendarInfo>>(emptyList())
    val deviceCalendars: StateFlow<List<DeviceCalendarInfo>> = _deviceCalendars.asStateFlow()

    private val _calendarStatusMessage = MutableStateFlow<String?>(null)
    val calendarStatusMessage: StateFlow<String?> = _calendarStatusMessage.asStateFlow()

    private val _previewRinging = MutableStateFlow<PreviewRingingState?>(null)
    val previewRinging: StateFlow<PreviewRingingState?> = _previewRinging.asStateFlow()

    private val _previewSnoozeCount = MutableStateFlow(0)
    val previewSnoozeCount: StateFlow<Int> = _previewSnoozeCount.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val briefingScript: StateFlow<String> = combine(
        settings,
        _weatherState,
        _calendarState,
    ) { s, wState, cState ->
        val weather = (wState as? AsyncState.Success)?.data
        val events = (cState as? AsyncState.Success)?.data.orEmpty()
        MorningScriptBuilder.buildScript(
            tone = s.broadcastTone,
            weather = weather,
            events = events,
            calendarSourceMode = s.calendarSourceMode,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = "正在準備你的早安播報內容…",
    )

    init {
        viewModelScope.launch {
            val initial = app.preferencesRepository.getSettings()
            refreshWeather(initial)
            refreshCalendar(initial)
            if (app.outlookCalendarRepository.hasCalendarPermission()) {
                _deviceCalendars.value = app.outlookCalendarRepository.queryDeviceCalendars()
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun saveAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            app.alarmRepository.saveAlarm(alarm)
            _snackbarMessage.value = "已儲存鬧鐘 ${alarm.formattedTime()}（${alarm.difficulty.displayName}）"
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            app.alarmRepository.toggleAlarm(alarm, enabled)
            if (enabled) {
                _snackbarMessage.value = "已開啟鬧鐘 ${alarm.formattedTime()}"
            }
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            app.alarmRepository.deleteAlarm(alarm)
            _snackbarMessage.value = "已刪除鬧鐘 ${alarm.formattedTime()}"
        }
    }

    fun startPreviewRing(alarm: AlarmEntity?) {
        val currentSettings = settings.value
        _previewSnoozeCount.value = 0
        _previewRinging.value = PreviewRingingState(
            label = alarm?.label ?: "晨光體驗鬧鐘",
            difficulty = alarm?.difficulty ?: currentSettings.defaultDifficulty,
            snoozeMinutes = alarm?.snoozeMinutes ?: currentSettings.defaultSnoozeMinutes,
        )
    }

    fun exitPreviewRing() {
        _previewRinging.value = null
        _previewSnoozeCount.value = 0
    }

    fun onPreviewSnoozed() {
        val mins = _previewRinging.value?.snoozeMinutes ?: settings.value.defaultSnoozeMinutes
        val newCount = _previewSnoozeCount.value + 1
        _previewSnoozeCount.value = newCount
        val currentMode = settings.value.wakeMode
        val warning = if (newCount > WeeklyRuleUtils.SNOOZE_WARNING_THRESHOLD) {
            currentMode.overSnoozeWarning
        } else {
            null
        }
        if (!warning.isNullOrBlank()) {
            app.voiceManager.speakLoudWarning(warning)
            _snackbarMessage.value = "已延後第 $newCount 次！$warning"
        } else {
            val remaining = (WeeklyRuleUtils.SNOOZE_WARNING_THRESHOLD + 1 - newCount).coerceAtLeast(0)
            val modeHint = if (currentMode.overSnoozeWarning != null && remaining > 0) {
                "（再延後 $remaining 次將觸發${currentMode.displayName}大聲警告）"
            } else {
                ""
            }
            _snackbarMessage.value = "已模擬延後 $mins 分鐘（第 $newCount 次）$modeHint"
        }
    }

    fun onPreviewDismissed() {
        _previewRinging.value = null
        _previewSnoozeCount.value = 0
        _selectedTab.value = AppTab.BRIEFING
        viewModelScope.launch {
            val current = settings.value
            refreshWeather(current)
            refreshCalendar(current)
            if (current.autoPlayBriefingAfterDismiss) {
                // Allow script state flow to incorporate refreshed data briefly
                playBriefingVoice()
            }
        }
    }

    fun openBriefingFromRealAlarm() {
        _selectedTab.value = AppTab.BRIEFING
        viewModelScope.launch {
            val current = app.preferencesRepository.getSettings()
            refreshWeather(current)
            refreshCalendar(current)
            if (current.autoPlayBriefingAfterDismiss) {
                val w = (_weatherState.value as? AsyncState.Success)?.data
                val e = (_calendarState.value as? AsyncState.Success)?.data.orEmpty()
                val text = MorningScriptBuilder.buildScript(
                    tone = current.broadcastTone,
                    weather = w,
                    events = e,
                    calendarSourceMode = current.calendarSourceMode,
                )
                app.voiceManager.speak(text, current.speechRate, current.speechPitch)
            }
        }
    }

    fun playBriefingVoice() {
        val current = settings.value
        app.voiceManager.speak(briefingScript.value, current.speechRate, current.speechPitch)
    }

    fun stopBriefingVoice() {
        app.voiceManager.stop()
    }

    fun refreshWeather(targetSettings: UserSettings = settings.value) {
        viewModelScope.launch {
            _weatherState.value = AsyncState.Loading
            val result = app.weatherRepository.fetchWeather(
                cityName = targetSettings.cityName,
                latitude = targetSettings.latitude,
                longitude = targetSettings.longitude,
            )
            _weatherState.value = result.fold(
                onSuccess = { AsyncState.Success(it) },
                onFailure = { AsyncState.Error(it.message ?: "無法取得天氣資料，請檢查網路連線") },
            )
        }
    }

    fun refreshCalendar(targetSettings: UserSettings = settings.value) {
        viewModelScope.launch {
            when (targetSettings.calendarSourceMode) {
                CalendarSourceMode.NONE -> {
                    _calendarState.value = AsyncState.Idle
                }
                CalendarSourceMode.ICS_URL -> {
                    _calendarState.value = AsyncState.Loading
                    val res = app.outlookCalendarRepository.fetchTodayFromIcsUrl(targetSettings.outlookIcsUrl)
                    _calendarState.value = res.fold(
                        onSuccess = {
                            _calendarStatusMessage.value = "已同步 ${it.size} 項今日 Outlook 行程"
                            AsyncState.Success(it)
                        },
                        onFailure = {
                            _calendarStatusMessage.value = it.message
                            AsyncState.Error(it.message ?: "Outlook 行事曆同步失敗")
                        },
                    )
                }
                CalendarSourceMode.DEVICE_CALENDAR -> {
                    _calendarState.value = AsyncState.Loading
                    val res = app.outlookCalendarRepository.fetchTodayFromDeviceCalendar(
                        calendarId = targetSettings.selectedDeviceCalendarId,
                        calendarName = targetSettings.selectedDeviceCalendarName.ifBlank { "手機行事曆" },
                    )
                    _calendarState.value = res.fold(
                        onSuccess = {
                            _calendarStatusMessage.value = "已從手機行事曆讀取 ${it.size} 項今日行程"
                            AsyncState.Success(it)
                        },
                        onFailure = {
                            _calendarStatusMessage.value = it.message
                            AsyncState.Error(it.message ?: "讀取手機行事曆失敗")
                        },
                    )
                }
            }
        }
    }

    fun selectCity(city: CityPreset) {
        viewModelScope.launch {
            app.preferencesRepository.selectCity(city)
            val updated = app.preferencesRepository.settingsFlow.first()
            refreshWeather(updated)
            _snackbarMessage.value = "已切換天氣地區為 ${city.name}"
        }
    }

    @SuppressLint("MissingPermission")
    fun updateLocationFromGps(context: Context) {
        viewModelScope.launch {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val loc = runCatching {
                lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            }.getOrNull()

            if (loc != null) {
                app.preferencesRepository.setGpsCoordinates(loc.latitude, loc.longitude, "目前位置")
                val updated = app.preferencesRepository.settingsFlow.first()
                refreshWeather(updated)
                _snackbarMessage.value = "已更新為目前位置並抓取即時天氣"
            } else {
                _snackbarMessage.value = "暫時無法取得定位訊號，請先選擇城市或稍後再試"
            }
        }
    }

    fun saveOutlookIcsUrl(url: String) {
        viewModelScope.launch {
            val cleaned = url.trim()
            if (cleaned.isEmpty()) {
                app.preferencesRepository.disconnectCalendar()
                _calendarState.value = AsyncState.Idle
                _calendarStatusMessage.value = "已清除 Outlook 連結"
                return@launch
            }
            runCatching { app.outlookCalendarRepository.normalizeAndValidateIcsUrl(cleaned) }
                .onFailure {
                    _calendarStatusMessage.value = it.message
                    _snackbarMessage.value = it.message
                }
                .onSuccess { normalized ->
                    app.preferencesRepository.saveOutlookIcsUrl(normalized)
                    val updated = app.preferencesRepository.settingsFlow.first()
                    refreshCalendar(updated)
                    _snackbarMessage.value = "正在驗證並同步 Outlook 行事曆…"
                }
        }
    }

    fun loadDeviceCalendars() {
        viewModelScope.launch {
            val list = app.outlookCalendarRepository.queryDeviceCalendars()
            _deviceCalendars.value = list
            if (list.isEmpty()) {
                _calendarStatusMessage.value = "手機目前沒有已同步的行事曆帳號，建議改用上方 Outlook .ics 訂閱連結"
            } else {
                val outlookCount = list.count { it.isLikelyOutlook }
                _calendarStatusMessage.value = if (outlookCount > 0) {
                    "找到 $outlookCount 個 Outlook 行事曆，請點選下方項目"
                } else {
                    "找到 ${list.size} 個手機行事曆，請點選要播報的項目"
                }
            }
        }
    }

    fun selectDeviceCalendar(cal: DeviceCalendarInfo) {
        viewModelScope.launch {
            app.preferencesRepository.selectDeviceCalendar(cal.id, cal.displayName)
            val updated = app.preferencesRepository.settingsFlow.first()
            refreshCalendar(updated)
            _snackbarMessage.value = "已連結「${cal.displayName}」"
        }
    }

    fun disconnectCalendar() {
        viewModelScope.launch {
            app.preferencesRepository.disconnectCalendar()
            _calendarState.value = AsyncState.Idle
            _calendarStatusMessage.value = "已解除行事曆連結"
        }
    }

    fun setBroadcastTone(tone: BroadcastTone) {
        viewModelScope.launch { app.preferencesRepository.setBroadcastTone(tone) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { app.preferencesRepository.setSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { app.preferencesRepository.setSpeechPitch(pitch) }
    }

    fun setAutoPlayBriefing(enabled: Boolean) {
        viewModelScope.launch { app.preferencesRepository.setAutoPlayBriefing(enabled) }
    }

    fun setDefaultDifficulty(difficulty: CurveDifficulty) {
        viewModelScope.launch { app.preferencesRepository.setDefaultDifficulty(difficulty) }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        viewModelScope.launch { app.preferencesRepository.setDefaultSnoozeMinutes(minutes) }
    }

    fun setHapticEnabled(enabled: Boolean) {
        viewModelScope.launch { app.preferencesRepository.setHapticEnabled(enabled) }
    }

    fun setWakeMode(mode: WakeMode) {
        viewModelScope.launch {
            app.preferencesRepository.setWakeMode(mode)
            _snackbarMessage.value = "已切換為「${mode.displayName}」"
        }
    }

    fun setWeekLayoutMode(mode: WeekLayoutMode) {
        viewModelScope.launch {
            app.preferencesRepository.setWeekLayoutMode(mode)
            _snackbarMessage.value = "單雙週規則：${mode.displayName}"
        }
    }

    fun testWarningVoice() {
        val warning = settings.value.wakeMode.overSnoozeWarning ?: return
        app.voiceManager.speakLoudWarning(warning)
        _snackbarMessage.value = "正在播放：$warning"
    }

    fun hasCalendarPermission(): Boolean = app.outlookCalendarRepository.hasCalendarPermission()

    fun canScheduleExactAlarms(): Boolean = app.alarmScheduler.canScheduleExactAlarms()

    fun canUseFullScreenIntent(): Boolean = app.alarmScheduler.canUseFullScreenIntent()

    fun createFullScreenIntentSettingsIntent() = app.alarmScheduler.createFullScreenIntentSettingsIntent()

    fun createExactAlarmSettingsIntent() = app.alarmScheduler.createExactAlarmSettingsIntent()

    class Factory(private val app: MorningCurveApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(app) as T
        }
    }
}
