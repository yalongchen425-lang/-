package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CurveDifficulty
import com.example.data.model.WakeMode
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeeklyRuleUtils
import com.example.ui.components.ExpressiveWeatherIcon
import com.example.ui.components.SCurveDismissPad
import com.example.ui.theme.DawnPlum
import com.example.ui.theme.DawnRose
import com.example.ui.theme.SunCream
import com.example.ui.theme.SunGold
import com.example.ui.theme.TrackComplete
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RingingAlarmScreen(
    alarmLabel: String,
    difficulty: CurveDifficulty,
    snoozeMinutes: Int,
    hapticEnabled: Boolean,
    isPreviewMode: Boolean,
    isDismissSCurve: Boolean,
    weekBadgeLabel: String,
    wakeMode: WakeMode,
    snoozeCount: Int,
    weatherPreview: WeatherSnapshot?,
    onSnooze: () -> Unit,
    onDismissCompleted: () -> Unit,
    onExitPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var nowTime by remember { mutableStateOf(formatCurrentTime()) }
    var nowDate by remember { mutableStateOf(formatCurrentDate()) }
    var curveProgress by remember { mutableFloatStateOf(0f) }
    var curveResetKey by remember { mutableIntStateOf(0) }
    var feedbackText by remember(isDismissSCurve) {
        mutableStateOf(
            if (isDismissSCurve) {
                "單數週規則：從起點順著 S 形光帶滑到終點就能關閉！"
            } else {
                "雙數週規則：想延後請繞 S 形，底下大按鍵可以直接關閉喔！"
            },
        )
    }
    var actionNotice by remember { mutableStateOf<String?>(null) }

    val warningActive = snoozeCount > WeeklyRuleUtils.SNOOZE_WARNING_THRESHOLD &&
        wakeMode.overSnoozeWarning != null

    LaunchedEffect(Unit) {
        while (true) {
            nowTime = formatCurrentTime()
            nowDate = formatCurrentDate()
            delay(1_000L)
        }
    }

    val infinite = rememberInfiniteTransition(label = "ring_bg")
    val glowBreath by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_breath",
    )

    val buttonInteraction = remember { MutableInteractionSource() }
    val buttonPressed by buttonInteraction.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        targetValue = if (buttonPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "bottom_btn_scale",
    )

    val alertPulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alert_pulse",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (warningActive) {
                        listOf(Color(0xFF3A0D10), Color(0xFF4D1A1F), Color(0xFF281210))
                    } else {
                        listOf(Color(0xFF1A1014), DawnPlum, Color(0xFF281814))
                    },
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topGlowCenter = Offset(size.width * 0.5f, size.height * 0.16f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (warningActive) Color(0xFFFF4D4D) else DawnRose).copy(alpha = 0.36f),
                        Color(0xFFE05A2B).copy(alpha = 0.18f),
                        Color.Transparent,
                    ),
                    center = topGlowCenter,
                    radius = size.minDimension * 0.65f * glowBreath,
                ),
                radius = size.minDimension * 0.65f * glowBreath,
                center = topGlowCenter,
            )
            val progressGlowCenter = Offset(size.width * 0.5f, size.height * 0.52f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isDismissSCurve) SunGold else TrackComplete).copy(alpha = 0.08f + curveProgress * 0.24f),
                        Color.Transparent,
                    ),
                    center = progressGlowCenter,
                    radius = size.minDimension * (0.45f + curveProgress * 0.22f),
                ),
                radius = size.minDimension * (0.45f + curveProgress * 0.22f),
                center = progressGlowCenter,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: Week badge + Mode pill + Exit preview
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = (if (isDismissSCurve) SunGold else TrackComplete).copy(alpha = 0.20f),
                        shape = CircleShape,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = if (isDismissSCurve) SunGold else TrackComplete,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = weekBadgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SunCream,
                            )
                        }
                    }

                    if (isPreviewMode && onExitPreview != null) {
                        TextButton(
                            onClick = onExitPreview,
                            modifier = Modifier.testTag("exit_preview_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "關閉預覽",
                                tint = SunCream.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.size(4.dp))
                            Text("離開", color = SunCream.copy(alpha = 0.88f))
                        }
                    }
                }

                Surface(
                    color = if (warningActive) {
                        Color(0xFFFF3B30).copy(alpha = 0.85f)
                    } else {
                        Color.White.copy(alpha = 0.14f)
                    },
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = "${wakeMode.displayName} · 已延後 $snoozeCount 次",
                        style = MaterialTheme.typography.labelSmall,
                        color = SunCream,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Huge expressive ringing clock
            Text(
                text = nowTime,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 62.sp),
                color = SunCream,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "$nowDate · ${alarmLabel.ifBlank { "早安鬧鐘" }}",
                style = MaterialTheme.typography.titleSmall,
                color = SunCream.copy(alpha = 0.86f),
                textAlign = TextAlign.Center,
            )

            // Loud Warning Banner when snoozeCount > 3 in Student / Worker mode
            AnimatedVisibility(
                visible = warningActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    color = Color(0xFFD92626),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .scale(alertPulse)
                        .testTag("over_snooze_warning_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "警告",
                            tint = SunGold,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = wakeMode.overSnoozeWarning.orEmpty(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (weatherPreview != null && !warningActive) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = Color.White.copy(alpha = 0.10f),
                    shape = CircleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExpressiveWeatherIcon(
                            weatherCode = weatherPreview.weatherCode,
                            contentDescription = weatherPreview.conditionLabel,
                            size = 16.dp,
                        )
                        Text(
                            text = "${weatherPreview.cityName} ${weatherPreview.currentTempC.roundToInt()}° · ${weatherPreview.conditionLabel} · 關閉後語音播報",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunCream.copy(alpha = 0.90f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // S-Curve Pad Zone (Odd week = Dismiss; Even week = Snooze!)
            Surface(
                color = Color(0xFF1F1418).copy(alpha = 0.72f),
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isDismissSCurve) {
                                "繞 S 形【關閉鬧鐘】（單數週）"
                            } else {
                                "繞 S 形【延後提醒 +$snoozeMinutes 分】（雙數週）"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isDismissSCurve) SunGold else TrackComplete,
                        )
                        Text(
                            text = "${(curveProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (curveProgress >= 0.75f) TrackComplete else SunCream,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { curveProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = if (isDismissSCurve) SunGold else TrackComplete,
                        trackColor = Color.White.copy(alpha = 0.14f),
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SCurveDismissPad(
                            difficulty = difficulty,
                            hapticEnabled = hapticEnabled,
                            resetKey = curveResetKey,
                            onProgressChanged = { curveProgress = it },
                            onFeedbackMessage = { feedbackText = it },
                            onDismissCompleted = {
                                if (isDismissSCurve) {
                                    onDismissCompleted()
                                } else {
                                    val nextCount = snoozeCount + 1
                                    actionNotice = if (
                                        nextCount > WeeklyRuleUtils.SNOOZE_WARNING_THRESHOLD &&
                                        wakeMode.overSnoozeWarning != null
                                    ) {
                                        wakeMode.overSnoozeWarning
                                    } else {
                                        "成功繞完 S 形，已延後 $snoozeMinutes 分鐘！（第 $nextCount 次）"
                                    }
                                    onSnooze()
                                    curveProgress = 0f
                                    curveResetKey += 1
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    AnimatedContent(
                        targetState = actionNotice ?: feedbackText,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "feedback_swap",
                    ) { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SunCream.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = if (isDismissSCurve) {
                    "👇 單數週陷阱！底下大按鍵是「延後鍵」，不是關閉鍵"
                } else {
                    "👇 雙數週反轉！底下大按鍵才是「關閉鬧鐘」喔"
                },
                style = MaterialTheme.typography.labelSmall,
                color = SunCream.copy(alpha = 0.78f),
            )
            Spacer(Modifier.height(8.dp))

            Button(
                onClick = {
                    if (isDismissSCurve) {
                        val nextCount = snoozeCount + 1
                        actionNotice = if (
                            nextCount > WeeklyRuleUtils.SNOOZE_WARNING_THRESHOLD &&
                            wakeMode.overSnoozeWarning != null
                        ) {
                            wakeMode.overSnoozeWarning
                        } else {
                            "已為你延後 $snoozeMinutes 分鐘（第 $nextCount 次）～想立刻關掉請往上繞 S 形！"
                        }
                        onSnooze()
                    } else {
                        onDismissCompleted()
                    }
                },
                interactionSource = buttonInteraction,
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDismissSCurve) Color(0xFFE05A2B) else Color(0xFF1F8A7B),
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .testTag(if (isDismissSCurve) "ringing_snooze_button" else "ringing_dismiss_button")
                    .fillMaxWidth()
                    .height(70.dp)
                    .scale(buttonScale),
            ) {
                Icon(
                    imageVector = if (isDismissSCurve) Icons.Rounded.Snooze else Icons.Rounded.AlarmOff,
                    contentDescription = if (isDismissSCurve) "延後提醒" else "關閉鬧鐘",
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.size(10.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = if (isDismissSCurve) {
                            "延後提醒  +$snoozeMinutes 分鐘"
                        } else {
                            "關閉鬧鐘  直接起床"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = if (isDismissSCurve) {
                            "單數週：這是賴床按鈕，想關請滑 S 形！"
                        } else {
                            "雙數週：恭喜！這週按這裡直接關掉並播報"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

private fun formatCurrentTime(): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date())

private fun formatCurrentDate(): String =
    SimpleDateFormat("M月d日 EEEE", Locale.TRADITIONAL_CHINESE).format(Date())
