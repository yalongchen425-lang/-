package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AlarmEntity
import com.example.data.model.CurveDifficulty
import com.example.data.model.RepeatDayUtils
import com.example.ui.components.DayOfWeekSelector
import com.example.ui.components.MiniSCurvePreview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorSheet(
    initialAlarm: AlarmEntity?,
    defaultDifficulty: CurveDifficulty,
    defaultSnoozeMinutes: Int,
    onSave: (AlarmEntity) -> Unit,
    onDelete: ((AlarmEntity) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hour by remember(initialAlarm) { mutableIntStateOf(initialAlarm?.hour ?: 7) }
    var minute by remember(initialAlarm) { mutableIntStateOf(initialAlarm?.minute ?: 0) }
    var label by remember(initialAlarm) { mutableStateOf(initialAlarm?.label ?: "晨光起床") }
    var repeatMask by remember(initialAlarm) {
        mutableIntStateOf(initialAlarm?.repeatDaysMask ?: RepeatDayUtils.WEEKDAYS_MASK)
    }
    var difficulty by remember(initialAlarm) {
        mutableStateOf(initialAlarm?.difficulty ?: defaultDifficulty)
    }
    var snoozeMinutes by remember(initialAlarm) {
        mutableIntStateOf(initialAlarm?.snoozeMinutes ?: defaultSnoozeMinutes)
    }
    var vibrate by remember(initialAlarm) { mutableStateOf(initialAlarm?.vibrate ?: true) }
    var playBriefing by remember(initialAlarm) {
        mutableStateOf(initialAlarm?.playBriefingAfterDismiss ?: true)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (initialAlarm == null) "新增鬧鐘" else "編輯鬧鐘",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (initialAlarm != null && onDelete != null) {
                    IconButton(
                        onClick = { onDelete(initialAlarm) },
                        modifier = Modifier.testTag("editor_delete_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "刪除鬧鐘",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // Expressive Time Stepper Card
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimeStepperUnit(
                        value = hour,
                        label = "時",
                        onIncrement = { hour = (hour + 1) % 24 },
                        onDecrement = { hour = (hour + 23) % 24 },
                        testTagPrefix = "hour",
                    )
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    TimeStepperUnit(
                        value = minute,
                        label = "分",
                        onIncrement = { minute = (minute + 5) % 60 },
                        onDecrement = { minute = (minute + 55) % 60 },
                        testTagPrefix = "minute",
                    )
                }
            }

            // Minute fine-adjust chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                listOf(-1, +1).forEach { delta ->
                    OutlinedButton(
                        onClick = { minute = (minute + delta + 60) % 60 },
                        shape = CircleShape,
                    ) {
                        Text(if (delta > 0) "+1 分" else "-1 分")
                    }
                }
                OutlinedButton(
                    onClick = {
                        hour = 7
                        minute = 30
                    },
                    shape = CircleShape,
                ) {
                    Text("07:30")
                }
                OutlinedButton(
                    onClick = {
                        hour = 8
                        minute = 0
                    },
                    shape = CircleShape,
                ) {
                    Text("08:00")
                }
            }

            // Label field
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(24) },
                label = { Text("鬧鐘名稱") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alarm_label_input"),
            )

            // Repeat days
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "重複日期",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = RepeatDayUtils.formatRepeatMask(repeatMask),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                DayOfWeekSelector(
                    mask = repeatMask,
                    onToggleDay = { idx -> repeatMask = RepeatDayUtils.toggleDay(repeatMask, idx) },
                )
            }

            // S-Curve Difficulty Selector with live mini curve previews
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "S 形關閉軌道難度",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CurveDifficulty.entries.forEach { option ->
                        val selected = difficulty == option
                        val bg by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            label = "diff_bg",
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            label = "diff_border",
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(bg)
                                .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(22.dp))
                                .clickable { difficulty = option }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            MiniSCurvePreview(
                                difficulty = option,
                                activeColor = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                size = 46.dp,
                            )
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Snooze duration
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "延後提醒時間（位於原本關閉鍵位置）",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { mins ->
                        FilterChip(
                            selected = snoozeMinutes == mins,
                            onClick = { snoozeMinutes = mins },
                            label = { Text("$mins 分鐘") },
                        )
                    }
                }
            }

            // Switches
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "響鈴震動",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "關閉後親切播報",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = "語音唸出即時天氣與 Outlook 行事曆",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = playBriefing, onCheckedChange = { playBriefing = it })
                    }
                }
            }

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text("取消")
                }
                Button(
                    onClick = {
                        val entity = (initialAlarm ?: AlarmEntity(hour = hour, minute = minute, label = label)).copy(
                            hour = hour,
                            minute = minute,
                            label = label.ifBlank { "早安鬧鐘" },
                            enabled = true,
                            repeatDaysMask = repeatMask,
                            difficultyName = difficulty.name,
                            snoozeMinutes = snoozeMinutes,
                            vibrate = vibrate,
                            playBriefingAfterDismiss = playBriefing,
                        )
                        onSave(entity)
                    },
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(2f)
                        .height(52.dp)
                        .testTag("save_alarm_button"),
                ) {
                    Text("儲存鬧鐘", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun TimeStepperUnit(
    value: Int,
    label: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    testTagPrefix: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onIncrement,
            modifier = Modifier.testTag("${testTagPrefix}_plus_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "增加$label",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
                    RoundedCornerShape(22.dp),
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = String.format("%02d", value),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(
            onClick = onDecrement,
            modifier = Modifier.testTag("${testTagPrefix}_minus_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "減少$label",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}
