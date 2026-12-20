package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Snooze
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
import com.example.data.model.WeatherSnapshot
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
    weatherPreview: WeatherSnapshot?,
    onSnooze: () -> Unit,
    onDismissCompleted: () -> Unit,
    onExitPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var nowTime by remember { mutableStateOf(formatCurrentTime()) }
    var nowDate by remember { mutableStateOf(formatCurrentDate()) }
    var curveProgress by remember { mutableFloatStateOf(0f) }
    var feedbackText by remember { mutableStateOf("從左下角起點順著 S 形光帶滑到右上角終點！") }
    var snoozeNotice by remember { mutableStateOf<String?>(null) }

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

    val snoozeInteraction = remember { MutableInteractionSource() }
    val snoozePressed by snoozeInteraction.collectIsPressedAsState()
    val snoozeScale by animateFloatAsState(
        targetValue = if (snoozePressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "snooze_scale",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A1014), DawnPlum, Color(0xFF281814)),
                ),
            ),
    ) {
        // Expressive ambient sunrise breathing glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topGlowCenter = Offset(size.width * 0.5f, size.height * 0.16f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DawnRose.copy(alpha = 0.36f),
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
                        SunGold.copy(alpha = 0.08f + curveProgress * 0.24f),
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
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar with preview exit pill if in demo mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = SunGold.copy(alpha = 0.18f),
                    shape = CircleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = SunGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isPreviewMode) "響鈴體驗模式 · ${difficulty.displayName}" else difficulty.displayName,
                            style = MaterialTheme.typography.labelMedium,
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
                            tint = SunCream.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text("離開預覽", color = SunCream.copy(alpha = 0.85f))
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Huge expressive ringing clock
            Text(
                text = nowTime,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp),
                color = SunCream,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "$nowDate · ${alarmLabel.ifBlank { "早安鬧鐘" }}",
                style = MaterialTheme.typography.titleMedium,
                color = SunCream.copy(alpha = 0.86f),
                textAlign = TextAlign.Center,
            )

            // Live weather teaser chip
            if (weatherPreview != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = Color.White.copy(alpha = 0.10f),
                    shape = CircleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExpressiveWeatherIcon(
                            weatherCode = weatherPreview.weatherCode,
                            contentDescription = weatherPreview.conditionLabel,
                            size = 18.dp,
                        )
                        Text(
                            text = "${weatherPreview.cityName} ${weatherPreview.currentTempC.roundToInt()}° · ${weatherPreview.conditionLabel} · 關閉後為你語音播報",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunCream.copy(alpha = 0.90f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // S-Curve Dismiss Zone (Center Stage!)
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
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "繞 S 形才能關閉鬧鐘",
                            style = MaterialTheme.typography.titleSmall,
                            color = SunGold,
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
                        color = if (curveProgress >= 0.75f) TrackComplete else SunGold,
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
                            onProgressChanged = { curveProgress = it },
                            onFeedbackMessage = { feedbackText = it },
                            onDismissCompleted = onDismissCompleted,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    AnimatedContent(
                        targetState = snoozeNotice ?: feedbackText,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "feedback_swap",
                    ) { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SunCream.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Signature twist: BIG Snooze button placed right where Dismiss normally sits!
            Text(
                text = "👇 注意！底下是大家最容易按錯的「延後鍵」",
                style = MaterialTheme.typography.labelSmall,
                color = SunCream.copy(alpha = 0.72f),
            )
            Spacer(Modifier.height(8.dp))

            Button(
                onClick = {
                    snoozeNotice = "已為你延後 $snoozeMinutes 分鐘～想立刻關掉的話，往上滑 S 形喔！"
                    onSnooze()
                },
                interactionSource = snoozeInteraction,
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE05A2B),
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .testTag("ringing_snooze_button")
                    .fillMaxWidth()
                    .height(72.dp)
                    .scale(snoozeScale),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Snooze,
                    contentDescription = "延後提醒",
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.size(10.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "延後提醒  +$snoozeMinutes 分鐘",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "這裡不是關閉鍵喔，這是賴床按鈕！",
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
