package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.model.AsyncState
import com.example.data.model.WakeMode
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeekLayoutMode
import com.example.data.model.WeeklyRuleUtils
import com.example.ui.components.CompactDayChips
import com.example.ui.components.ExpressiveWeatherIcon
import com.example.ui.components.MiniSCurvePreview
import com.example.ui.theme.SunCream
import com.example.ui.theme.SunGold
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AlarmsScreen(
    alarms: List<AlarmEntity>,
    weatherState: AsyncState<WeatherSnapshot>,
    wakeMode: WakeMode,
    weekLayoutMode: WeekLayoutMode,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    canUseFullScreenIntent: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onAddAlarm: () -> Unit,
    onEditAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onPreviewRing: (AlarmEntity?) -> Unit,
    onOpenBriefing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var liveClock by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.US).format(Date())) }
    var liveDate by remember {
        mutableStateOf(SimpleDateFormat("M月d日 EEEE", Locale.TRADITIONAL_CHINESE).format(Date()))
    }

    LaunchedEffect(Unit) {
        while (true) {
            val now = Date()
            liveClock = SimpleDateFormat("HH:mm", Locale.US).format(now)
            liveDate = SimpleDateFormat("M月d日 EEEE", Locale.TRADITIONAL_CHINESE).format(now)
            delay(10_000L)
        }
    }

    val nextEnabled = remember(alarms, liveClock) {
        alarms.filter { it.enabled }
            .map { it to AlarmScheduler.calculateNextTriggerMillis(it.hour, it.minute, it.repeatDaysMask) }
            .minByOrNull { it.second }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Expressive Dawn Hero Card
            item(key = "hero") {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_dawn_hills_1797747747167),
                            contentDescription = stringResource(id = R.string.cd_dawn_hills),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(0.92f),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF281722).copy(alpha = 0.62f),
                                            Color(0xFF24151B).copy(alpha = 0.45f),
                                            Color(0xFF2E1A16).copy(alpha = 0.80f),
                                        ),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = liveDate,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SunCream.copy(alpha = 0.92f),
                                )
                                if (weatherState is AsyncState.Success) {
                                    val w = weatherState.data
                                    Surface(
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(onClick = onOpenBriefing),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            ExpressiveWeatherIcon(
                                                weatherCode = w.weatherCode,
                                                contentDescription = w.conditionLabel,
                                                size = 16.dp,
                                            )
                                            Text(
                                                text = "${w.cityName} ${w.currentTempC.roundToInt()}°",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SunCream,
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = liveClock,
                                style = MaterialTheme.typography.displayLarge,
                                color = SunCream,
                            )

                            Surface(
                                color = SunGold.copy(alpha = 0.22f),
                                shape = CircleShape,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = SunGold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (nextEnabled != null) {
                                            "下一個鬧鐘 ${nextEnabled.first.formattedTime()} · ${
                                                AlarmScheduler.formatCountdown(nextEnabled.second)
                                            }"
                                        } else {
                                            "目前沒有啟用中的鬧鐘"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SunCream,
                                    )
                                }
                            }

                            val isOddRule = WeeklyRuleUtils.isDismissSCurve(weekLayoutMode)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = CircleShape,
                                ) {
                                    Text(
                                        text = "${WeeklyRuleUtils.weekBadgeLabel(weekLayoutMode)} · ${
                                            WeeklyRuleUtils.layoutSummary(isOddRule)
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SunCream,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                                Surface(
                                    color = SunGold.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                ) {
                                    Text(
                                        text = if (wakeMode.overSnoozeWarning != null) {
                                            "${wakeMode.displayName} · 延後 >3 次大聲提醒"
                                        } else {
                                            wakeMode.displayName
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SunCream,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { onPreviewRing(nextEnabled?.first ?: alarms.firstOrNull()) },
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SunGold,
                                        contentColor = Color(0xFF332000),
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("preview_ring_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("預覽 S 形響鈴", style = MaterialTheme.typography.labelLarge)
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .clickable(onClick = onOpenBriefing)
                                        .testTag("open_briefing_chip"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RecordVoiceOver,
                                            contentDescription = "早安播報",
                                            tint = SunCream,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "早安播報",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SunCream,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Permission nudge banner (only if needed)
            item(key = "perm_banner") {
                val missingAny = !hasNotificationPermission || !canScheduleExactAlarms || !canUseFullScreenIntent
                AnimatedVisibility(
                    visible = missingAny,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    val bannerTitle = when {
                        !hasNotificationPermission -> "建議開啟通知權限"
                        !canUseFullScreenIntent -> "需要「全螢幕通知」權限"
                        else -> "建議開啟精準鬧鐘權限"
                    }
                    val bannerDesc = when {
                        !hasNotificationPermission -> "鎖定螢幕時才能收到鬧鐘提醒"
                        !canUseFullScreenIntent -> "開啟後才能在鎖定螢幕直接彈出全螢幕 S 形鬧鐘"
                        else -> "確保每天都在設定的分鐘準時叫醒你"
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bannerTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = bannerDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            TextButton(
                                onClick = {
                                    when {
                                        !hasNotificationPermission -> onRequestNotificationPermission()
                                        !canUseFullScreenIntent -> onOpenFullScreenIntentSettings()
                                        else -> onOpenExactAlarmSettings()
                                    }
                                },
                                modifier = Modifier.testTag("grant_permission_button"),
                            ) {
                                Text("前往開啟")
                            }
                        }
                    }
                }
            }

            // Section Header
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "我的鬧鐘",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "共 ${alarms.size} 組",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (alarms.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AlarmAdd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                            Text(
                                text = "還沒有設定鬧鐘喔",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "新增一個屬於你的 S 形鬧鐘，關閉後還能聽見溫暖的天氣與 Outlook 行事曆早安播報！",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = onAddAlarm,
                                shape = CircleShape,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("empty_add_alarm_button"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("新增第一個鬧鐘")
                            }
                        }
                    }
                }
            } else {
                items(alarms, key = { it.id }) { alarm ->
                    ExpressiveAlarmCard(
                        alarm = alarm,
                        onClick = { onEditAlarm(alarm) },
                        onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                        onDelete = { onDeleteAlarm(alarm) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveAlarmCard(
    alarm: AlarmEntity,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val cardBg by animateColorAsState(
        targetValue = if (alarm.enabled) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
        },
        label = "alarm_card_bg",
    )

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(28.dp),
        tonalElevation = if (alarm.enabled) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .testTag("alarm_item_card_${alarm.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MiniSCurvePreview(
                difficulty = alarm.difficulty,
                activeColor = if (alarm.enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                size = 48.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = alarm.formattedTime(),
                        style = MaterialTheme.typography.displaySmall,
                        color = if (alarm.enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = alarm.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }

                CompactDayChips(mask = alarm.repeatDaysMask, enabled = alarm.enabled)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = if (alarm.enabled) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        shape = CircleShape,
                    ) {
                        Text(
                            text = "${alarm.difficulty.displayName} · 延後${alarm.snoozeMinutes}分",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (alarm.enabled) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (alarm.playBriefingAfterDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = "已開啟早安播報",
                            tint = if (alarm.enabled) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("alarm_toggle_${alarm.id}"),
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("alarm_delete_${alarm.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(id = R.string.cd_delete_alarm),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
