package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.AlarmEntity
import com.example.data.model.AsyncState
import com.example.data.model.WeeklyRuleUtils
import com.example.ui.screens.AlarmEditorSheet
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.BriefingScreen
import com.example.ui.screens.RingingAlarmScreen
import com.example.ui.screens.SettingsScreen

@Composable
fun MorningCurveRoot(
    viewModel: MainViewModel,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    canUseFullScreenIntent: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
) {
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val calendarState by viewModel.calendarState.collectAsStateWithLifecycle()
    val deviceCalendars by viewModel.deviceCalendars.collectAsStateWithLifecycle()
    val calendarStatusMessage by viewModel.calendarStatusMessage.collectAsStateWithLifecycle()
    val voiceStatus by viewModel.voiceStatus.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val briefingScript by viewModel.briefingScript.collectAsStateWithLifecycle()
    val previewRinging by viewModel.previewRinging.collectAsStateWithLifecycle()
    val previewSnoozeCount by viewModel.previewSnoozeCount.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    // Back handling when in secondary tabs or preview mode
    BackHandler(enabled = previewRinging != null) {
        viewModel.exitPreviewRing()
    }
    BackHandler(enabled = previewRinging == null && selectedTab != AppTab.ALARMS) {
        viewModel.selectTab(AppTab.ALARMS)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (selectedTab == AppTab.ALARMS && previewRinging == null) {
                    FloatingActionButton(
                        onClick = {
                            editingAlarm = null
                            showEditorSheet = true
                        },
                        shape = RoundedCornerShape(22.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_alarm_fab"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(id = R.string.cd_add_alarm),
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail && previewRinging == null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && previewRinging == null) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Crossfade(targetState = selectedTab, label = "tab_fade") { tab ->
                        when (tab) {
                            AppTab.ALARMS -> AlarmsScreen(
                                alarms = alarms,
                                weatherState = weatherState,
                                wakeMode = settings.wakeMode,
                                weekLayoutMode = settings.weekLayoutMode,
                                hasNotificationPermission = hasNotificationPermission,
                                canScheduleExactAlarms = canScheduleExactAlarms,
                                canUseFullScreenIntent = canUseFullScreenIntent,
                                onRequestNotificationPermission = onRequestNotificationPermission,
                                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                                onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                                onAddAlarm = {
                                    editingAlarm = null
                                    showEditorSheet = true
                                },
                                onEditAlarm = { alarm ->
                                    editingAlarm = alarm
                                    showEditorSheet = true
                                },
                                onToggleAlarm = viewModel::toggleAlarm,
                                onDeleteAlarm = viewModel::deleteAlarm,
                                onPreviewRing = viewModel::startPreviewRing,
                                onOpenBriefing = { viewModel.selectTab(AppTab.BRIEFING) },
                            )
                            AppTab.BRIEFING -> BriefingScreen(
                                script = briefingScript,
                                tone = settings.broadcastTone,
                                voiceStatus = voiceStatus,
                                isSpeaking = isSpeaking,
                                weatherState = weatherState,
                                calendarState = calendarState,
                                calendarSourceMode = settings.calendarSourceMode,
                                onPlayBriefing = viewModel::playBriefingVoice,
                                onStopBriefing = viewModel::stopBriefingVoice,
                                onRefreshWeather = { viewModel.refreshWeather() },
                                onRefreshCalendar = { viewModel.refreshCalendar() },
                                onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                deviceCalendars = deviceCalendars,
                                hasCalendarPermission = viewModel.hasCalendarPermission(),
                                calendarStatusMessage = calendarStatusMessage,
                                onSelectCity = viewModel::selectCity,
                                onUseGpsLocation = onRequestLocationPermission,
                                onSaveOutlookIcsUrl = viewModel::saveOutlookIcsUrl,
                                onRequestCalendarPermissionAndLoad = onRequestCalendarPermission,
                                onSelectDeviceCalendar = viewModel::selectDeviceCalendar,
                                onDisconnectCalendar = viewModel::disconnectCalendar,
                                onSetBroadcastTone = viewModel::setBroadcastTone,
                                onSetSpeechRate = viewModel::setSpeechRate,
                                onSetSpeechPitch = viewModel::setSpeechPitch,
                                onSetAutoPlayBriefing = viewModel::setAutoPlayBriefing,
                                onTestVoice = viewModel::playBriefingVoice,
                                onSetDefaultDifficulty = viewModel::setDefaultDifficulty,
                                onSetDefaultSnoozeMinutes = viewModel::setDefaultSnoozeMinutes,
                                onSetHapticEnabled = viewModel::setHapticEnabled,
                                onSetWakeMode = viewModel::setWakeMode,
                                onSetWeekLayoutMode = viewModel::setWeekLayoutMode,
                                onTestWarningVoice = viewModel::testWarningVoice,
                                hasNotificationPermission = hasNotificationPermission,
                                canScheduleExactAlarms = canScheduleExactAlarms,
                                canUseFullScreenIntent = canUseFullScreenIntent,
                                onRequestNotificationPermission = onRequestNotificationPermission,
                                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                                onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                            )
                        }
                    }
                }
            }
        }

        // In-app S-Curve Alarm Ringing Preview Overlay
        AnimatedVisibility(
            visible = previewRinging != null,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 },
        ) {
            previewRinging?.let { state ->
                val isDismissSCurve = WeeklyRuleUtils.isDismissSCurve(settings.weekLayoutMode)
                val weekBadge = WeeklyRuleUtils.weekBadgeLabel(settings.weekLayoutMode)
                RingingAlarmScreen(
                    alarmLabel = state.label,
                    difficulty = state.difficulty,
                    snoozeMinutes = state.snoozeMinutes,
                    hapticEnabled = settings.hapticFeedbackEnabled,
                    isPreviewMode = true,
                    isDismissSCurve = isDismissSCurve,
                    weekBadgeLabel = weekBadge,
                    wakeMode = settings.wakeMode,
                    snoozeCount = previewSnoozeCount,
                    weatherPreview = (weatherState as? AsyncState.Success)?.data,
                    onSnooze = viewModel::onPreviewSnoozed,
                    onDismissCompleted = viewModel::onPreviewDismissed,
                    onExitPreview = viewModel::exitPreviewRing,
                )
            }
        }

        if (showEditorSheet) {
            AlarmEditorSheet(
                initialAlarm = editingAlarm,
                defaultDifficulty = settings.defaultDifficulty,
                defaultSnoozeMinutes = settings.defaultSnoozeMinutes,
                onSave = { entity ->
                    viewModel.saveAlarm(entity)
                    showEditorSheet = false
                },
                onDelete = editingAlarm?.let { existing ->
                    {
                        viewModel.deleteAlarm(existing)
                        showEditorSheet = false
                    }
                },
                onDismiss = { showEditorSheet = false },
            )
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.ALARMS -> if (selected) Icons.Rounded.Alarm else Icons.Outlined.Alarm
    AppTab.BRIEFING -> if (selected) Icons.Rounded.RecordVoiceOver else Icons.Outlined.RecordVoiceOver
    AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
