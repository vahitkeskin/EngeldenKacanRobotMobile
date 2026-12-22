package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.StrokeCap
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
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.isActive

private const val RADAR_RANGE_CM = 120f
private const val RADAR_BINS = 181
private const val PHOSPHOR_MS = 4500L

@Composable
fun RadarView(
    telemetry: RobotTelemetry,
    colors: AppColors,
    modifier: Modifier = Modifier
) {
    val scanDistances = remember { FloatArray(RADAR_BINS) { -1f } }
    val scanTimes = remember { LongArray(RADAR_BINS) }
    var frameTimeMs by remember { mutableLongStateOf(0L) }
    var pingPhase by remember { mutableFloatStateOf(0f) }
    var beamAngle by remember { mutableFloatStateOf(telemetry.servoAngle.toFloat()) }
    var liveDistance by remember { mutableFloatStateOf(telemetry.frontDistance.toFloat()) }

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
                pingPhase = (pingPhase + dt * 0.85f) % 1f
                val targetAngle = current.servoAngle.toFloat().coerceIn(0f, 180f)
                beamAngle += (targetAngle - beamAngle) * (dt * 10f).coerceAtMost(1f)
                val targetDistance = current.frontDistance.toFloat()
                liveDistance += (targetDistance - liveDistance) * (dt * 12f).coerceAtMost(1f)
                ingestScan(scanDistances, scanTimes, current.servoAngle, current.frontDistance, now)
                if (current.leftDistance in 2..399) {
                    ingestScan(scanDistances, scanTimes, 160, current.leftDistance, now)
                }
                if (current.rightDistance in 2..399) {
                    ingestScan(scanDistances, scanTimes, 20, current.rightDistance, now)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.radarBg)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = Strings.radarTitle,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                minLines = 2,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            if (telemetry.hasSignal) {
                Text(
                    text = liveDistanceLabel(telemetry.frontDistance),
                    color = distanceColor(telemetry.frontDistance),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2
                val cy = size.height - 10f
                val maxRadius = min(cx - 16f, cy - 8f)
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

                drawCircle(
                    color = if (telemetry.hasSignal) EKRobotColor.Status.Success else colors.textMuted,
                    radius = 6f,
                    center = Offset(cx, cy)
                )
                drawCircle(color = Color.White, radius = 2.5f, center = Offset(cx, cy))

                if (telemetry.hasSignal) {
                    for (angle in 0 until RADAR_BINS) {
                        val dist = scanDistances[angle]
                        val age = now - scanTimes[angle]
                        if (dist < 2f || dist >= 400f || scanTimes[angle] == 0L || age > PHOSPHOR_MS) continue
                        val fade = (1f - age / PHOSPHOR_MS.toFloat()).coerceIn(0.12f, 1f)
                        val rNorm = radarPlotRadius(dist, maxRadius)
                        val rad = angle * (PI / 180.0)
                        val obsX = cx + (rNorm * cos(rad)).toFloat()
                        val obsY = cy - (rNorm * sin(rad)).toFloat()
                        val blipColor = distanceColor(dist.toInt())
                        drawCircle(
                            color = blipColor.copy(alpha = 0.28f * fade),
                            radius = 8f,
                            center = Offset(obsX, obsY)
                        )
                        drawCircle(
                            color = blipColor.copy(alpha = 0.9f * fade),
                            radius = 4.2f,
                            center = Offset(obsX, obsY)
                        )
                    }

                    val beamRad = beamAngle * (PI / 180.0)
                    val bx = cx + (maxRadius * cos(beamRad)).toFloat()
                    val by = cy - (maxRadius * sin(beamRad)).toFloat()

                    for (trail in 1..7) {
                        val trailAngle = (beamAngle - trail * 2.4f).coerceIn(0f, 180f)
                        val trailRad = trailAngle * (PI / 180.0)
                        val tx = cx + (maxRadius * cos(trailRad)).toFloat()
                        val ty = cy - (maxRadius * sin(trailRad)).toFloat()
                        drawLine(
                            color = EKRobotColor.Status.Success.copy(alpha = 0.16f / trail),
                            start = Offset(cx, cy),
                            end = Offset(tx, ty),
                            strokeWidth = 5f,
                            cap = StrokeCap.Round
                        )
                    }

                    drawLine(
                        color = EKRobotColor.Alpha.GreenGlass,
                        start = Offset(cx, cy),
                        end = Offset(bx, by),
                        strokeWidth = 10f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = EKRobotColor.Status.SuccessLight,
                        start = Offset(cx, cy),
                        end = Offset(bx, by),
                        strokeWidth = 2.4f,
                        cap = StrokeCap.Round
                    )

                    val pingRadius = pingPhase * maxRadius
                    drawArc(
                        color = EKRobotColor.Status.SuccessLight.copy(alpha = (1f - pingPhase) * 0.85f),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - pingRadius, cy - pingRadius),
                        size = Size(pingRadius * 2f, pingRadius * 2f),
                        style = Stroke(width = 3.2f)
                    )
                    val liveHit = liveDistance in 2f..399f
                    if (liveHit) {
                        val rNorm = radarPlotRadius(liveDistance, maxRadius)
                        val obsX = cx + (rNorm * cos(beamRad)).toFloat()
                        val obsY = cy - (rNorm * sin(beamRad)).toFloat()
                        val pulse = 0.55f + 0.45f * abs(sin(pingPhase * PI.toFloat() * 2f))
                        val blipColor = distanceColor(liveDistance.toInt())
                        drawArc(
                            color = blipColor.copy(alpha = 0.8f),
                            startAngle = -beamAngle - 14f,
                            sweepAngle = 28f,
                            useCenter = false,
                            topLeft = Offset(cx - rNorm, cy - rNorm),
                            size = Size(rNorm * 2f, rNorm * 2f),
                            style = Stroke(width = 4.2f, cap = StrokeCap.Round)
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
            }

            if (!telemetry.hasSignal) {
                Text(
                    text = "[${Strings.noSignal.uppercase()}]",
                    color = EKRobotColor.Status.Danger,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 2.dp)
                )
            }
        }
    }
}

private fun radarPlotRadius(distanceCm: Float, maxRadius: Float): Float {
    val clamped = distanceCm.coerceIn(2f, RADAR_RANGE_CM)
    val normalized = sqrt(clamped / RADAR_RANGE_CM)
    return (maxRadius * normalized).coerceIn(maxRadius * 0.18f, maxRadius)
}

private fun ingestScan(
    distances: FloatArray,
    times: LongArray,
    angle: Int,
    distanceCm: Int,
    now: Long
) {
    if (distanceCm <= 0) return
    val bin = angle.coerceIn(0, 180)
    distances[bin] = distanceCm.toFloat()
    times[bin] = now
}

private fun liveDistanceLabel(distanceCm: Int): String {
    return if (distanceCm in 1..399) "$distanceCm cm" else "∞"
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
            modifier = Modifier.fillMaxWidth().height(228.dp)
        )
    }
}
