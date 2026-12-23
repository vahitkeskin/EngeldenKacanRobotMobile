package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotTelemetry
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.Strings
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors
import androidx.compose.ui.tooling.preview.Preview
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.isActive

private const val RADAR_RANGE_CM = 120f
private const val RADAR_BINS = 181
private const val PHOSPHOR_MS = 8000L

@Composable
fun RadarView(
    telemetry: RobotTelemetry,
    colors: AppColors,
    modifier: Modifier = Modifier,
    square: Boolean = true,
    fullscreen: Boolean = false,
    showExpandButton: Boolean = false,
    showCollapseButton: Boolean = false,
    onExpand: () -> Unit = {},
    onCollapse: () -> Unit = {}
) {
    val scanDistances = remember { FloatArray(RADAR_BINS) { -1f } }
    val scanTimes = remember { LongArray(RADAR_BINS) }
    var frameTimeMs by remember { mutableLongStateOf(0L) }
    var pingPhase by remember { mutableFloatStateOf(0f) }
    var beamAngle by remember { mutableFloatStateOf(telemetry.servoAngle.toFloat()) }
    var liveDistance by remember { mutableFloatStateOf(telemetry.frontDistance.toFloat()) }
    var sweepDir by remember { mutableIntStateOf(1) }
    var lastIngestAngle by remember { mutableIntStateOf(telemetry.servoAngle) }

    val latestTelemetry by rememberUpdatedState(telemetry)

    LaunchedEffect(Unit) {
        var lastFrame = 0L
        var wasLive = false
        while (isActive) {
            withFrameMillis { now ->
                val current = latestTelemetry
                val dt = if (lastFrame == 0L) 0.016f else ((now - lastFrame) / 1000f).coerceIn(0.001f, 0.05f)
                lastFrame = now
                frameTimeMs = now
                if (!current.hasSignal) {
                    if (wasLive) {
                        scanDistances.fill(-1f)
                        scanTimes.fill(0L)
                    }
                    wasLive = false
                    return@withFrameMillis
                }
                wasLive = true
                pingPhase = (pingPhase + dt * 0.95f) % 1f
                val targetAngle = current.servoAngle.toFloat().coerceIn(0f, 180f)
                val previousBeam = beamAngle
                beamAngle += (targetAngle - beamAngle) * (dt * 12f).coerceAtMost(1f)
                if (abs(beamAngle - previousBeam) > 0.04f) {
                    sweepDir = if (beamAngle >= previousBeam) 1 else -1
                }
                val targetDistance = current.frontDistance.toFloat()
                liveDistance += (targetDistance - liveDistance) * (dt * 14f).coerceAtMost(1f)
                if (current.servoAngle != lastIngestAngle || current.frontDistance > 0) {
                    ingestSweep(
                        scanDistances,
                        scanTimes,
                        lastIngestAngle,
                        current.servoAngle,
                        current.frontDistance,
                        now
                    )
                    lastIngestAngle = current.servoAngle
                }
            }
        }
    }

    val shape = RoundedCornerShape(if (fullscreen) 0.dp else 22.dp)
    Box(
        modifier = modifier
            .then(if (square) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.fillMaxSize())
            .clip(shape)
            .background(colors.radarBg)
            .then(
                if (fullscreen) Modifier else Modifier.border(1.dp, colors.border, shape)
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = 3.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height - inset
            val dx = cx - inset
            val dy = cy - inset
            val maxRadius = sqrt(dx * dx + dy * dy)
            val now = frameTimeMs

                val rings = 5
                for (i in 1..rings) {
                    val r = (maxRadius * i) / rings
                    drawArc(
                        color = colors.radarGrid,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = 1.2f)
                    )
                }

                for (a in 0..180 step 30) {
                    val rad = a * (PI / 180.0)
                    val ex = cx + (maxRadius * cos(rad)).toFloat()
                    val ey = cy - (maxRadius * sin(rad)).toFloat()
                    drawLine(
                        color = colors.radarGrid,
                        start = Offset(cx, cy),
                        end = Offset(ex, ey),
                        strokeWidth = 1f
                    )
                }

                drawLine(
                    color = colors.radarGrid,
                    start = Offset(cx - maxRadius, cy),
                    end = Offset(cx + maxRadius, cy),
                    strokeWidth = 1.4f
                )

                if (telemetry.hasSignal) {
                    val contour = Path()
                    var contourStarted = false
                    for (angle in 0 until RADAR_BINS) {
                        val dist = scanDistances[angle]
                        val age = now - scanTimes[angle]
                        if (dist < 2f || dist >= 400f || scanTimes[angle] == 0L || age > PHOSPHOR_MS) {
                            contourStarted = false
                            continue
                        }
                        val fade = (1f - age / PHOSPHOR_MS.toFloat()).coerceIn(0.16f, 1f)
                        val rNorm = radarPlotRadius(dist, maxRadius)
                        val rad = angle * (PI / 180.0)
                        val obsX = cx + (rNorm * cos(rad)).toFloat()
                        val obsY = cy - (rNorm * sin(rad)).toFloat()
                        if (!contourStarted) {
                            contour.moveTo(obsX, obsY)
                            contourStarted = true
                        } else {
                            contour.lineTo(obsX, obsY)
                        }
                        val blipColor = distanceColor(dist.toInt())
                        drawCircle(
                            color = blipColor.copy(alpha = 0.30f * fade),
                            radius = 8.5f,
                            center = Offset(obsX, obsY)
                        )
                        drawCircle(
                            color = blipColor.copy(alpha = 0.95f * fade),
                            radius = 4.2f,
                            center = Offset(obsX, obsY)
                        )
                    }
                    drawPath(
                        path = contour,
                        color = EKRobotColor.Status.Success.copy(alpha = 0.78f),
                        style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    val beamRad = beamAngle * (PI / 180.0)
                    val bx = cx + (maxRadius * cos(beamRad)).toFloat()
                    val by = cy - (maxRadius * sin(beamRad)).toFloat()

                    for (trail in 1..14) {
                        val trailAngle = (beamAngle - sweepDir * trail * 1.8f).coerceIn(0f, 180f)
                        val trailRad = trailAngle * (PI / 180.0)
                        val tx = cx + (maxRadius * cos(trailRad)).toFloat()
                        val ty = cy - (maxRadius * sin(trailRad)).toFloat()
                        drawLine(
                            color = EKRobotColor.Status.Success.copy(alpha = 0.20f / trail),
                            start = Offset(cx, cy),
                            end = Offset(tx, ty),
                            strokeWidth = 7f,
                            cap = StrokeCap.Round
                        )
                    }

                    drawLine(
                        color = EKRobotColor.Alpha.GreenGlass,
                        start = Offset(cx, cy),
                        end = Offset(bx, by),
                        strokeWidth = 11f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = EKRobotColor.Status.SuccessLight,
                        start = Offset(cx, cy),
                        end = Offset(bx, by),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round
                    )

                    val pingTravel = pingPhase * maxRadius
                    val pingX = cx + (pingTravel * cos(beamRad)).toFloat()
                    val pingY = cy - (pingTravel * sin(beamRad)).toFloat()
                    drawCircle(
                        color = EKRobotColor.Status.SuccessLight.copy(alpha = (1f - pingPhase) * 0.9f),
                        radius = 4.5f,
                        center = Offset(pingX, pingY)
                    )

                    val pingRadius = pingPhase * maxRadius
                    drawArc(
                        color = EKRobotColor.Status.SuccessLight.copy(alpha = (1f - pingPhase) * 0.35f),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - pingRadius, cy - pingRadius),
                        size = Size(pingRadius * 2f, pingRadius * 2f),
                        style = Stroke(width = 2.2f)
                    )

                    val liveHit = liveDistance in 2f..399f
                    if (liveHit) {
                        val rNorm = radarPlotRadius(liveDistance, maxRadius)
                        val obsX = cx + (rNorm * cos(beamRad)).toFloat()
                        val obsY = cy - (rNorm * sin(beamRad)).toFloat()
                        val pulse = 0.55f + 0.45f * abs(sin(pingPhase * PI.toFloat() * 2f))
                        val blipColor = distanceColor(liveDistance.toInt())
                        drawArc(
                            color = blipColor.copy(alpha = 0.85f),
                            startAngle = -beamAngle - 12f,
                            sweepAngle = 24f,
                            useCenter = false,
                            topLeft = Offset(cx - rNorm, cy - rNorm),
                            size = Size(rNorm * 2f, rNorm * 2f),
                            style = Stroke(width = 4.4f, cap = StrokeCap.Round)
                        )
                        drawCircle(
                            color = blipColor.copy(alpha = 0.34f * pulse),
                            radius = 16f,
                            center = Offset(obsX, obsY)
                        )
                        drawCircle(
                            color = blipColor,
                            radius = 7f,
                            center = Offset(obsX, obsY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 2.6f,
                            center = Offset(obsX, obsY)
                        )
                    }
                }

                drawCircle(
                    color = if (telemetry.hasSignal) EKRobotColor.Status.Success else colors.textMuted,
                    radius = 6f,
                    center = Offset(cx, cy)
                )
                drawCircle(color = Color.White, radius = 2.5f, center = Offset(cx, cy))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showCollapseButton) {
                RadarModeButton(
                    expand = false,
                    colors = colors,
                    onClick = onCollapse
                )
            }
            Text(
                text = Strings.radarTitle,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (telemetry.hasSignal) {
                if (telemetry.frontDistance in 1..399) {
                    AnimatedCountText(
                        value = telemetry.frontDistance,
                        suffix = " cm",
                        color = distanceColor(telemetry.frontDistance),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    AnimatedSwapText(
                        text = "∞",
                        color = distanceColor(telemetry.frontDistance),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (showExpandButton) {
                RadarModeButton(
                    expand = true,
                    colors = colors,
                    onClick = onExpand
                )
            }
        }

        if (!telemetry.hasSignal) {
            Text(
                text = "[${Strings.noSignal.uppercase()}]",
                color = EKRobotColor.Status.Danger,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp, bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun RadarModeButton(
    expand: Boolean,
    colors: AppColors,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(colors.bgSecondary.copy(alpha = 0.88f))
            .border(1.dp, colors.border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val stroke = 2.1f
            val arm = size.minDimension * 0.34f
            val inset = 1.2f
            val color = colors.textPrimary
            if (expand) {
                drawLine(color, Offset(inset, inset + arm), Offset(inset, inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(inset, inset), Offset(inset + arm, inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width - inset - arm, inset), Offset(size.width - inset, inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width - inset, inset), Offset(size.width - inset, inset + arm), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(inset, size.height - inset - arm), Offset(inset, size.height - inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(inset, size.height - inset), Offset(inset + arm, size.height - inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width - inset - arm, size.height - inset), Offset(size.width - inset, size.height - inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - arm), strokeWidth = stroke, cap = StrokeCap.Round)
            } else {
                drawLine(color, Offset(inset, inset), Offset(inset + arm, inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(inset, inset), Offset(inset, inset + arm), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width - inset, inset), Offset(size.width - inset - arm, inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width - inset, inset), Offset(size.width - inset, inset + arm), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(inset, size.height - inset), Offset(inset + arm, size.height - inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(inset, size.height - inset), Offset(inset, size.height - inset - arm), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width - inset, size.height - inset), Offset(size.width - inset - arm, size.height - inset), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - arm), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

private fun radarPlotRadius(distanceCm: Float, maxRadius: Float): Float {
    if (maxRadius <= 0f) return 0f
    val clamped = distanceCm.coerceIn(2f, RADAR_RANGE_CM)
    val normalized = sqrt(clamped / RADAR_RANGE_CM)
    val minRadius = maxRadius * 0.18f
    if (minRadius >= maxRadius) return maxRadius
    return (maxRadius * normalized).coerceIn(minRadius, maxRadius)
}

private fun ingestSweep(
    distances: FloatArray,
    times: LongArray,
    fromAngle: Int,
    toAngle: Int,
    distanceCm: Int,
    now: Long
) {
    val start = fromAngle.coerceIn(0, 180)
    val end = toAngle.coerceIn(0, 180)
    val step = if (end >= start) 1 else -1
    var angle = start
    while (true) {
        if (distanceCm <= 0 || distanceCm >= 400) {
            distances[angle] = -1f
            times[angle] = 0L
        } else {
            distances[angle] = distanceCm.toFloat()
            times[angle] = now
        }
        if (angle == end) break
        angle += step
    }
}

private fun distanceColor(distanceCm: Int): Color {
    return when {
        distanceCm in 1..15 -> EKRobotColor.Status.Danger
        distanceCm in 16..30 -> EKRobotColor.Status.Warning
        else -> EKRobotColor.Status.SuccessLight
    }
}

@Preview
@Composable
private fun RadarViewPreview() {
    val sample = RobotTelemetry(
        frontDistance = 28,
        servoAngle = 75,
        hasSignal = true
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.Dark.bgPrimary)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .padding(bottom = 80.dp)
    ) {
        RadarView(
            telemetry = sample,
            colors = AppColors.Dark,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
