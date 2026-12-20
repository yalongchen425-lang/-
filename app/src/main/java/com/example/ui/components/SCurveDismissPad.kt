package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.CurveDifficulty
import com.example.ui.theme.SunCream
import com.example.ui.theme.SunGold
import com.example.ui.theme.TrackComplete
import com.example.ui.theme.TrackGlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class CubicSegment(
    val p0: Offset,
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
)

private fun cubicPoint(seg: CubicSegment, t: Float): Offset {
    val u = 1f - t
    val tt = t * t
    val uu = u * u
    val uuu = uu * u
    val ttt = tt * t
    val x = uuu * seg.p0.x + 3f * uu * t * seg.p1.x + 3f * u * tt * seg.p2.x + ttt * seg.p3.x
    val y = uuu * seg.p0.y + 3f * uu * t * seg.p1.y + 3f * u * tt * seg.p2.y + ttt * seg.p3.y
    return Offset(x, y)
}

private fun buildNormalizedCurveSegments(difficulty: CurveDifficulty): List<CubicSegment> {
    return when (difficulty) {
        CurveDifficulty.GENTLE -> listOf(
            // Smooth, forgiving iconic S flowing upward from bottom-left to top-right
            CubicSegment(
                p0 = Offset(0.18f, 0.85f),
                p1 = Offset(0.92f, 0.85f),
                p2 = Offset(0.84f, 0.52f),
                p3 = Offset(0.50f, 0.50f),
            ),
            CubicSegment(
                p0 = Offset(0.50f, 0.50f),
                p1 = Offset(0.16f, 0.48f),
                p2 = Offset(0.08f, 0.15f),
                p3 = Offset(0.82f, 0.15f),
            ),
        )
        CurveDifficulty.STANDARD -> listOf(
            // Expressive crisp S-curve with pronounced bends
            CubicSegment(
                p0 = Offset(0.14f, 0.87f),
                p1 = Offset(0.98f, 0.90f),
                p2 = Offset(0.96f, 0.52f),
                p3 = Offset(0.50f, 0.50f),
            ),
            CubicSegment(
                p0 = Offset(0.50f, 0.50f),
                p1 = Offset(0.04f, 0.48f),
                p2 = Offset(0.02f, 0.10f),
                p3 = Offset(0.86f, 0.13f),
            ),
        )
        CurveDifficulty.DOUBLE_S -> listOf(
            // Winding double-S ribbon (4 curves)
            CubicSegment(
                p0 = Offset(0.14f, 0.90f),
                p1 = Offset(0.94f, 0.92f),
                p2 = Offset(0.94f, 0.70f),
                p3 = Offset(0.50f, 0.68f),
            ),
            CubicSegment(
                p0 = Offset(0.50f, 0.68f),
                p1 = Offset(0.06f, 0.66f),
                p2 = Offset(0.06f, 0.50f),
                p3 = Offset(0.50f, 0.48f),
            ),
            CubicSegment(
                p0 = Offset(0.50f, 0.48f),
                p1 = Offset(0.94f, 0.46f),
                p2 = Offset(0.94f, 0.28f),
                p3 = Offset(0.50f, 0.26f),
            ),
            CubicSegment(
                p0 = Offset(0.50f, 0.26f),
                p1 = Offset(0.06f, 0.24f),
                p2 = Offset(0.08f, 0.08f),
                p3 = Offset(0.86f, 0.10f),
            ),
        )
    }
}

private fun sampleCurvePoints(
    segments: List<CubicSegment>,
    width: Float,
    height: Float,
    padX: Float,
    padY: Float,
    totalSamples: Int = 180,
): List<Offset> {
    if (width <= 0f || height <= 0f) return emptyList()
    val innerW = (width - padX * 2f).coerceAtLeast(1f)
    val innerH = (height - padY * 2f).coerceAtLeast(1f)
    val perSeg = (totalSamples / segments.size).coerceAtLeast(24)
    val points = ArrayList<Offset>(perSeg * segments.size + 1)

    segments.forEachIndexed { segIndex, seg ->
        val startStep = if (segIndex == 0) 0 else 1
        for (i in startStep..perSeg) {
            val t = i.toFloat() / perSeg.toFloat()
            val n = cubicPoint(seg, t)
            points.add(Offset(padX + n.x * innerW, padY + n.y * innerH))
        }
    }
    return points
}

@Composable
fun SCurveDismissPad(
    difficulty: CurveDifficulty,
    hapticEnabled: Boolean,
    onProgressChanged: (Float) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onDismissCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Int = 0,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val currentDifficulty by rememberUpdatedState(difficulty)
    val currentHapticEnabled by rememberUpdatedState(hapticEnabled)
    val currentOnProgress by rememberUpdatedState(onProgressChanged)
    val currentOnFeedback by rememberUpdatedState(onFeedbackMessage)
    val currentOnDismiss by rememberUpdatedState(onDismissCompleted)

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val segments = remember(difficulty) { buildNormalizedCurveSegments(difficulty) }

    val trackStrokePx = with(density) { (if (difficulty == CurveDifficulty.DOUBLE_S) 28.dp else 36.dp).toPx() }
    val padPx = with(density) { 26.dp.toPx() }
    val points = remember(segments, canvasSize, trackStrokePx, padPx) {
        sampleCurvePoints(
            segments = segments,
            width = canvasSize.width.toFloat(),
            height = canvasSize.height.toFloat(),
            padX = padPx + trackStrokePx * 0.25f,
            padY = padPx + trackStrokePx * 0.25f,
            totalSamples = if (difficulty == CurveDifficulty.DOUBLE_S) 220 else 180,
        )
    }

    val animatedProgress = remember { Animatable(0f) }
    val completionBurst = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isCompleted by remember { mutableStateOf(false) }
    var offTrackFlash by remember { mutableFloatStateOf(0f) }
    var lastMilestone by remember { mutableIntStateOf(0) }
    var currentIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(difficulty, resetKey) {
        animatedProgress.snapTo(0f)
        completionBurst.snapTo(0f)
        isDragging = false
        isCompleted = false
        currentIndex = 0
        lastMilestone = 0
    }

    val infinite = rememberInfiniteTransition(label = "scurve_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_ring",
    )
    val chevronPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "chevron_flow",
    )

    val fullPath = remember(points) {
        Path().apply {
            if (points.isNotEmpty()) {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .testTag("scurve_dismiss_pad")
            .semantics {
                contentDescription = "S形滑動關閉鬧鐘軌道，從左下角起點順著彎道滑到右上角終點即可關閉鬧鐘"
            }
            .onSizeChanged { canvasSize = it }
            .pointerInput(points, difficulty, resetKey) {
                if (points.size < 10) return@pointerInput
                awaitEachGesture {
                    if (isCompleted) return@awaitEachGesture
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPt = points.first()
                    val startGrabRadius = trackStrokePx * 1.6f
                    val distToStart = hypot(down.position.x - startPt.x, down.position.y - startPt.y)

                    if (distToStart > startGrabRadius) {
                        currentOnFeedback("請從左下角發光的起點圓圈開始滑動喔！")
                        if (currentHapticEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        return@awaitEachGesture
                    }

                    isDragging = true
                    currentIndex = 0
                    lastMilestone = 0
                    offTrackFlash = 0f
                    down.consume()
                    scope.launch { animatedProgress.snapTo(0f) }
                    currentOnProgress(0f)
                    currentOnFeedback("很好！保持在光帶裡面順著 S 形往上滑～")
                    if (currentHapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }

                    val corridorRadius = trackStrokePx * 1.18f * currentDifficulty.toleranceMultiplier
                    val forwardWindow = (points.size / 11).coerceIn(10, 22)
                    var failedOffTrack = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()

                        val pos = change.position
                        val minSearch = (currentIndex - 4).coerceAtLeast(0)
                        val maxSearch = (currentIndex + forwardWindow).coerceAtMost(points.lastIndex)

                        var bestIdx = currentIndex
                        var bestDist = Float.MAX_VALUE
                        for (i in minSearch..maxSearch) {
                            val d = hypot(pos.x - points[i].x, pos.y - points[i].y)
                            if (d < bestDist) {
                                bestDist = d
                                bestIdx = i
                            }
                        }

                        if (bestDist > corridorRadius) {
                            failedOffTrack = true
                            offTrackFlash = 1f
                            if (currentHapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            currentOnFeedback("哎呀滑出彎道囉～別走捷徑，再順著 S 形滑一次！")
                            break
                        }

                        if (bestIdx > currentIndex) {
                            currentIndex = bestIdx
                            val prog = currentIndex.toFloat() / points.lastIndex.toFloat()
                            scope.launch { animatedProgress.snapTo(prog) }
                            currentOnProgress(prog)

                            val milestone = when {
                                prog >= 0.75f -> 3
                                prog >= 0.50f -> 2
                                prog >= 0.25f -> 1
                                else -> 0
                            }
                            if (milestone > lastMilestone) {
                                lastMilestone = milestone
                                if (currentHapticEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                val msg = when (milestone) {
                                    1 -> "第一個彎道過關！繼續往左上方繞～"
                                    2 -> "過一半囉！再轉個彎就清醒啦！"
                                    else -> "快到終點太陽了！衝刺最後一段！"
                                }
                                currentOnFeedback(msg)
                            }

                            if (prog >= 0.94f) {
                                isCompleted = true
                                isDragging = false
                                currentOnProgress(1f)
                                if (currentHapticEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                scope.launch {
                                    animatedProgress.animateTo(1f, tween(160))
                                    completionBurst.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
                                    delay(160)
                                    currentOnDismiss()
                                }
                                break
                            }
                        }
                    }

                    if (!isCompleted) {
                        isDragging = false
                        val reached = currentIndex.toFloat() / points.lastIndex.toFloat()
                        if (!failedOffTrack && reached > 0.08f) {
                            currentOnFeedback("差一點點！別放手，一口氣滑到右上角終點喔～")
                        }
                        currentIndex = 0
                        lastMilestone = 0
                        currentOnProgress(0f)
                        scope.launch {
                            animatedProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                            offTrackFlash = 0f
                        }
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (points.size < 2) return@Canvas
            val progress = animatedProgress.value.coerceIn(0f, 1f)
            val activeIdx = (progress * (points.lastIndex)).toInt().coerceIn(0, points.lastIndex)

            // Outer ambient halo along the S-curve
            drawPath(
                path = fullPath,
                color = if (offTrackFlash > 0f) {
                    Color(0xFFFF6B6B).copy(alpha = 0.28f)
                } else {
                    TrackGlow.copy(alpha = 0.16f)
                },
                style = Stroke(
                    width = trackStrokePx * 1.48f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )

            // Base recessed track
            drawPath(
                path = fullPath,
                color = Color(0xFF2E2226).copy(alpha = 0.88f),
                style = Stroke(
                    width = trackStrokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )

            // Inner dashed guide line showing the S centerline
            drawPath(
                path = fullPath,
                color = SunCream.copy(alpha = 0.30f),
                style = Stroke(
                    width = trackStrokePx * 0.11f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 18f), -chevronPhase * 72f),
                ),
            )

            // Animated directional chevrons gliding along the curve
            val arrowCount = if (difficulty == CurveDifficulty.DOUBLE_S) 7 else 5
            for (k in 0 until arrowCount) {
                val frac = ((k.toFloat() / arrowCount.toFloat()) + chevronPhase * 0.28f) % 1f
                if (frac < progress + 0.04f || frac > 0.94f || frac < 0.06f) continue
                val idx = (frac * (points.lastIndex - 1)).toInt().coerceIn(0, points.lastIndex - 1)
                val p = points[idx]
                val next = points[idx + 1]
                val angle = atan2(next.y - p.y, next.x - p.x)
                val arm = trackStrokePx * 0.22f
                val arrowPath = Path().apply {
                    moveTo(
                        p.x + cos(angle - 2.4f) * arm,
                        p.y + sin(angle - 2.4f) * arm,
                    )
                    lineTo(p.x + cos(angle) * (arm * 0.35f), p.y + sin(angle) * (arm * 0.35f))
                    lineTo(
                        p.x + cos(angle + 2.4f) * arm,
                        p.y + sin(angle + 2.4f) * arm,
                    )
                }
                drawPath(
                    path = arrowPath,
                    color = SunGold.copy(alpha = 0.65f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            // Active progress ribbon
            if (activeIdx >= 1) {
                val activePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1..activeIdx) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                drawPath(
                    path = activePath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFE05A2B), SunGold, TrackComplete),
                        start = points.first(),
                        end = points.last(),
                    ),
                    style = Stroke(
                        width = trackStrokePx * 0.78f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            // Checkpoint dots at 25%, 50%, 75%
            listOf(0.25f, 0.50f, 0.75f).forEach { cp ->
                val cpIdx = (cp * points.lastIndex).toInt().coerceIn(0, points.lastIndex)
                val cpPt = points[cpIdx]
                val reached = progress >= cp - 0.01f
                drawCircle(
                    color = if (reached) TrackComplete else SunCream.copy(alpha = 0.35f),
                    radius = if (reached) 8.dp.toPx() else 5.5.dp.toPx(),
                    center = cpPt,
                )
            }

            // End target beacon (top-right)
            val endPt = points.last()
            drawCircle(
                color = (if (isCompleted) TrackComplete else SunGold).copy(alpha = (1f - pulse) * 0.42f),
                radius = trackStrokePx * (0.58f + pulse * 0.50f),
                center = endPt,
            )
            drawCircle(
                color = if (isCompleted) TrackComplete else SunGold.copy(alpha = 0.90f),
                radius = trackStrokePx * 0.44f,
                center = endPt,
            )
            drawCircle(
                color = Color(0xFF1F1614),
                radius = trackStrokePx * 0.20f,
                center = endPt,
            )

            // Start/active glowing sun puck
            val puckPt = points[activeIdx]
            if (!isDragging && progress < 0.05f && !isCompleted) {
                drawCircle(
                    color = TrackGlow.copy(alpha = (1f - pulse) * 0.55f),
                    radius = trackStrokePx * (0.65f + pulse * 0.65f),
                    center = puckPt,
                )
            }
            drawCircle(
                color = SunGold.copy(alpha = if (isDragging) 0.36f else 0.24f),
                radius = trackStrokePx * if (isDragging) 0.85f else 0.72f,
                center = puckPt,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isCompleted) {
                        listOf(SunCream, TrackComplete)
                    } else {
                        listOf(SunCream, SunGold, Color(0xFFE05A2B))
                    },
                    center = puckPt,
                    radius = trackStrokePx * 0.62f,
                ),
                radius = trackStrokePx * if (isDragging) 0.58f else 0.50f,
                center = puckPt,
            )
            drawCircle(
                color = Color(0xFFFFFBF2),
                radius = trackStrokePx * 0.20f,
                center = puckPt,
            )

            // Completion sunrise burst
            val burst = completionBurst.value
            if (burst > 0f) {
                val maxR = size.minDimension * 0.45f
                drawCircle(
                    color = TrackComplete.copy(alpha = (1f - burst) * 0.6f),
                    radius = maxR * burst,
                    center = endPt,
                    style = Stroke(width = 8.dp.toPx() * (1f - burst * 0.6f)),
                )
                for (i in 0 until 12) {
                    val a = (i * 30.0) * (PI / 180.0)
                    val dist = (28.dp.toPx() + maxR * 0.65f * burst)
                    val sparkCenter = Offset(
                        endPt.x + (cos(a) * dist).toFloat(),
                        endPt.y + (sin(a) * dist).toFloat(),
                    )
                    drawCircle(
                        color = (if (i % 2 == 0) SunGold else TrackComplete).copy(alpha = 1f - burst),
                        radius = 7.dp.toPx() * (1f - burst * 0.5f),
                        center = sparkCenter,
                    )
                }
            }
        }
    }
}

@Composable
fun MiniSCurvePreview(
    difficulty: CurveDifficulty,
    activeColor: Color,
    trackColor: Color,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    val segments = remember(difficulty) { buildNormalizedCurveSegments(difficulty) }
    Canvas(modifier = modifier.size(size)) {
        val pts = sampleCurvePoints(
            segments = segments,
            width = this.size.width,
            height = this.size.height,
            padX = 6.dp.toPx(),
            padY = 6.dp.toPx(),
            totalSamples = 60,
        )
        if (pts.size < 2) return@Canvas
        val path = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
        }
        drawPath(
            path = path,
            color = trackColor,
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            path = path,
            color = activeColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = activeColor, radius = 3.5.dp.toPx(), center = pts.first())
        drawCircle(color = SunGold, radius = 3.5.dp.toPx(), center = pts.last())
    }
}
