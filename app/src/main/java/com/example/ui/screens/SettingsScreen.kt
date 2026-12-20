package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BroadcastTone
import com.example.data.model.CalendarSourceMode
import com.example.data.model.CityPreset
import com.example.data.model.CurveDifficulty
import com.example.data.model.DEFAULT_CITY_PRESETS
import com.example.data.model.DeviceCalendarInfo
import com.example.data.model.UserSettings
import com.example.data.model.WakeMode
import com.example.data.model.WeekLayoutMode
import com.example.data.model.WeeklyRuleUtils

@Composable
fun SettingsScreen(
    settings: UserSettings,
    deviceCalendars: List<DeviceCalendarInfo>,
    hasCalendarPermission: Boolean,
    calendarStatusMessage: String?,
    onSelectCity: (CityPreset) -> Unit,
    onUseGpsLocation: () -> Unit,
    onSaveOutlookIcsUrl: (String) -> Unit,
    onRequestCalendarPermissionAndLoad: () -> Unit,
    onSelectDeviceCalendar: (DeviceCalendarInfo) -> Unit,
    onDisconnectCalendar: () -> Unit,
    onSetBroadcastTone: (BroadcastTone) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetSpeechPitch: (Float) -> Unit,
    onSetAutoPlayBriefing: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onSetDefaultDifficulty: (CurveDifficulty) -> Unit,
    onSetDefaultSnoozeMinutes: (Int) -> Unit,
    onSetHapticEnabled: (Boolean) -> Unit,
    onSetWakeMode: (WakeMode) -> Unit,
    onSetWeekLayoutMode: (WeekLayoutMode) -> Unit,
    onTestWarningVoice: () -> Unit,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    canUseFullScreenIntent: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var icsInput by remember(settings.outlookIcsUrl) { mutableStateOf(settings.outlookIcsUrl) }
    LaunchedEffect(settings.outlookIcsUrl) {
        if (icsInput.isBlank() && settings.outlookIcsUrl.isNotBlank()) {
            icsInput = settings.outlookIcsUrl
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "title") {
                Text(
                    text = "個人化設定",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            // 0. Wake Mode (Student / Worker) & Odd/Even Week Layout Rules
            item(key = "wake_mode_and_week_rules") {
                val isOddNow = WeeklyRuleUtils.isDismissSCurve(settings.weekLayoutMode)
                SettingsCard(
                    icon = Icons.Rounded.Route,
                    title = "身分模式與單雙週規則",
                    subtitle = "${WeeklyRuleUtils.weekBadgeLabel(settings.weekLayoutMode)}：${
                        WeeklyRuleUtils.layoutSummary(isOddNow)
                    }",
                ) {
                    Text("起床督促身分（延後超過 3 次觸發大聲警告）", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WakeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.wakeMode == mode,
                                onClick = { onSetWakeMode(mode) },
                                label = { Text(mode.displayName) },
                                modifier = Modifier.testTag("wake_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = settings.wakeMode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            settings.wakeMode.overSnoozeWarning?.let { warning ->
                                Text(
                                    text = "警告台詞：「$warning」",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    if (settings.wakeMode.overSnoozeWarning != null) {
                        OutlinedButton(
                            onClick = onTestWarningVoice,
                            shape = CircleShape,
                            modifier = Modifier.testTag("test_warning_voice_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("試聽超次警告語音")
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("單雙週按鈕與 S 形規則", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WeekLayoutMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.weekLayoutMode == mode,
                                onClick = { onSetWeekLayoutMode(mode) },
                                label = { Text(mode.displayName) },
                                modifier = Modifier.testTag("week_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    Text(
                        text = "單數週：關閉用 S 形＋延後用按鍵\n雙數週：關閉用按鍵＋延後用 S 形\n目前套用：${WeeklyRuleUtils.layoutSummary(isOddNow)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 0.5 System Alarm & Full-Screen Intent Permissions
            item(key = "system_permissions") {
                val allGranted = hasNotificationPermission && canScheduleExactAlarms && canUseFullScreenIntent
                SettingsCard(
                    icon = Icons.Rounded.CheckCircle,
                    title = "系統鬧鐘與全螢幕權限",
                    subtitle = if (allGranted) "所有鎖定螢幕權限皆已就緒" else "開啟後才能在鎖定螢幕直接全螢幕響鈴",
                ) {
                    PermissionRow(
                        title = "通知權限",
                        description = "顯示鬧鐘狀態與背景響鈴通知",
                        granted = hasNotificationPermission,
                        actionTag = "perm_notification_button",
                        onGrant = onRequestNotificationPermission,
                    )
                    PermissionRow(
                        title = "全螢幕通知權限",
                        description = "在鎖定螢幕時直接彈出全螢幕 S 形鬧鐘畫面",
                        granted = canUseFullScreenIntent,
                        actionTag = "perm_fullscreen_button",
                        onGrant = onOpenFullScreenIntentSettings,
                    )
                    PermissionRow(
                        title = "精準鬧鐘權限",
                        description = "確保鬧鐘在指定分鐘準時觸發",
                        granted = canScheduleExactAlarms,
                        actionTag = "perm_exact_alarm_button",
                        onGrant = onOpenExactAlarmSettings,
                    )
                }
            }

            // 1. Weather location card
            item(key = "weather_settings") {
                SettingsCard(
                    icon = Icons.Rounded.WbSunny,
                    title = "天氣播報地區",
                    subtitle = "目前：${settings.cityName}${if (settings.useGpsLocation) "（GPS 定位）" else ""}",
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DEFAULT_CITY_PRESETS.forEach { city ->
                            FilterChip(
                                selected = !settings.useGpsLocation && settings.cityName == city.name,
                                onClick = { onSelectCity(city) },
                                label = { Text(city.name) },
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = onUseGpsLocation,
                        shape = CircleShape,
                        modifier = Modifier.testTag("use_gps_button"),
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("使用手機約略位置（Open-Meteo 即時天氣）")
                    }
                }
            }

            // 2. Outlook Calendar connection card
            item(key = "outlook_settings") {
                SettingsCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Outlook 行事曆連結",
                    subtitle = "來源：${settings.calendarSourceMode.displayName}",
                ) {
                    Text(
                        text = "方式一：貼上 Outlook 發布的 .ics 訂閱連結\n（Outlook 網頁版 → 設定 → 行事曆 → 共用行事曆 → 發布行事曆 → 複製 ICS 連結）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = icsInput,
                        onValueChange = { icsInput = it },
                        label = { Text("Outlook .ics 連結") },
                        placeholder = { Text("https://outlook.live.com/owa/calendar/.../calendar.ics") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("outlook_ics_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onSaveOutlookIcsUrl(icsInput) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("save_ics_button"),
                        ) {
                            Text("儲存並同步")
                        }
                        if (settings.calendarSourceMode != CalendarSourceMode.NONE) {
                            TextButton(
                                onClick = onDisconnectCalendar,
                                modifier = Modifier.testTag("disconnect_calendar_button"),
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("解除連結")
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "方式二：讀取手機已同步的 Outlook 帳號行事曆",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            OutlinedButton(
                                onClick = onRequestCalendarPermissionAndLoad,
                                shape = CircleShape,
                                modifier = Modifier.testTag("sync_device_calendar_button"),
                            ) {
                                Text(if (hasCalendarPermission) "重新掃描手機行事曆" else "授權並讀取手機行事曆")
                            }
                            if (deviceCalendars.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    deviceCalendars.forEach { cal ->
                                        val selected = settings.calendarSourceMode == CalendarSourceMode.DEVICE_CALENDAR &&
                                            settings.selectedDeviceCalendarId == cal.id
                                        Surface(
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerLowest
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onSelectDeviceCalendar(cal) },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        Icons.Rounded.CheckCircle,
                                                        contentDescription = "已選擇",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = cal.displayName + if (cal.isLikelyOutlook) "（Outlook）" else "",
                                                        style = MaterialTheme.typography.labelLarge,
                                                    )
                                                    Text(
                                                        text = cal.accountName,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!calendarStatusMessage.isNullOrBlank()) {
                        Text(
                            text = calendarStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // 3. Voice broadcast settings
            item(key = "voice_settings") {
                SettingsCard(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = "親切語音播報",
                    subtitle = "鬧鐘關閉後為你唸出天氣與今日行程",
                ) {
                    Text("播報語氣風格", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BroadcastTone.entries.forEach { tone ->
                            FilterChip(
                                selected = settings.broadcastTone == tone,
                                onClick = { onSetBroadcastTone(tone) },
                                label = { Text(tone.displayName) },
                            )
                        }
                    }
                    Text(
                        text = settings.broadcastTone.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("語速", style = MaterialTheme.typography.labelLarge)
                            Text(String.format("%.2fx", settings.speechRate), style = MaterialTheme.typography.labelMedium)
                        }
                        Slider(
                            value = settings.speechRate,
                            onValueChange = onSetSpeechRate,
                            valueRange = 0.65f..1.35f,
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("音調", style = MaterialTheme.typography.labelLarge)
                            Text(String.format("%.2fx", settings.speechPitch), style = MaterialTheme.typography.labelMedium)
                        }
                        Slider(
                            value = settings.speechPitch,
                            onValueChange = onSetSpeechPitch,
                            valueRange = 0.80f..1.30f,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "繞完 S 形後自動播放播報",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = settings.autoPlayBriefingAfterDismiss,
                            onCheckedChange = onSetAutoPlayBriefing,
                        )
                    }

                    FilledTonalButton(
                        onClick = onTestVoice,
                        shape = CircleShape,
                        modifier = Modifier.testTag("test_voice_button"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("試聽親切早安語音")
                    }
                }
            }

            // 4. Default S-Curve & Alarm preferences
            item(key = "curve_settings") {
                SettingsCard(
                    icon = Icons.Rounded.Route,
                    title = "S 形鬧鐘預設偏好",
                    subtitle = "建立新鬧鐘時的預設軌道與延後時間",
                ) {
                    Text("預設軌道難度", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurveDifficulty.entries.forEach { d ->
                            FilterChip(
                                selected = settings.defaultDifficulty == d,
                                onClick = { onSetDefaultDifficulty(d) },
                                label = { Text(d.displayName) },
                            )
                        }
                    }

                    Text("預設延後時間", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15).forEach { mins ->
                            FilterChip(
                                selected = settings.defaultSnoozeMinutes == mins,
                                onClick = { onSetDefaultSnoozeMinutes(mins) },
                                label = { Text("$mins 分鐘") },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("滑動觸覺回饋", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "經過彎道節點或滑出軌道時震動提醒",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.hapticFeedbackEnabled,
                            onCheckedChange = onSetHapticEnabled,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    granted: Boolean,
    actionTag: String,
    onGrant: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (granted) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = CircleShape,
                ) {
                    Text(
                        text = "已開啟",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onGrant,
                    shape = CircleShape,
                    modifier = Modifier.testTag(actionTag),
                ) {
                    Text("前往設定")
                }
            }
        }
    }
}
