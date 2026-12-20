package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.alarm.AlarmScheduler
import com.example.ui.MainViewModel
import com.example.ui.MorningCurveRoot
import com.example.ui.theme.MorningCurveTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(application as MorningCurveApp)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            var hasNotificationPermission by remember {
                mutableStateOf(checkNotificationPermission())
            }
            var canScheduleExactAlarms by remember {
                mutableStateOf(viewModel.canScheduleExactAlarms())
            }
            var canUseFullScreenIntent by remember {
                mutableStateOf(viewModel.canUseFullScreenIntent())
            }

            // Re-check all alarm system permissions immediately when returning from Settings
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        hasNotificationPermission = checkNotificationPermission()
                        canScheduleExactAlarms = viewModel.canScheduleExactAlarms()
                        canUseFullScreenIntent = viewModel.canUseFullScreenIntent()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val notificationLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                hasNotificationPermission = granted
                if (!granted) {
                    viewModel.postMessage("未授予通知權限，建議在系統設定開啟以確保準時響鈴")
                }
            }

            val locationLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                if (granted) {
                    viewModel.updateLocationFromGps(this@MainActivity)
                } else {
                    viewModel.postMessage("未取得定位權限，可直接使用上方城市選單切換天氣地區")
                }
            }

            val calendarLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                if (granted) {
                    viewModel.loadDeviceCalendars()
                } else {
                    viewModel.postMessage("未取得行事曆權限，也可改用 Outlook .ics 訂閱連結同步喔")
                }
            }

            MorningCurveTheme {
                MorningCurveRoot(
                    viewModel = viewModel,
                    hasNotificationPermission = hasNotificationPermission,
                    canScheduleExactAlarms = canScheduleExactAlarms,
                    canUseFullScreenIntent = canUseFullScreenIntent,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            hasNotificationPermission = true
                        }
                    },
                    onOpenExactAlarmSettings = {
                        runCatching { startActivity(viewModel.createExactAlarmSettingsIntent()) }
                            .onFailure { viewModel.postMessage("無法開啟精準鬧鐘設定頁面") }
                    },
                    onOpenFullScreenIntentSettings = {
                        runCatching { startActivity(viewModel.createFullScreenIntentSettingsIntent()) }
                            .onFailure { viewModel.postMessage("無法開啟全螢幕通知設定頁面") }
                    },
                    onRequestLocationPermission = {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            viewModel.updateLocationFromGps(this@MainActivity)
                        } else {
                            locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    },
                    onRequestCalendarPermission = {
                        if (viewModel.hasCalendarPermission()) {
                            viewModel.loadDeviceCalendars()
                        } else {
                            calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(AlarmScheduler.EXTRA_OPEN_BRIEFING, false) == true) {
            intent.removeExtra(AlarmScheduler.EXTRA_OPEN_BRIEFING)
            viewModel.openBriefingFromRealAlarm()
        }
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
