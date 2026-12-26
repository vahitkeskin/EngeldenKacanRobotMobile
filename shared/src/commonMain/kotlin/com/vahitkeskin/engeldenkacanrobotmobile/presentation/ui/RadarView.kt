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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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
import kotlinx.coroutines.isActive

private const val RADAR_RANGE_PORTRAIT_CM = 100f
private const val RADAR_RANGE_LANDSCAPE_CM = 400f
private const val RADAR_BINS = 181
private const val PHOSPHOR_MS = 8000L
private const val SIREN_DISTANCE_CM = 5
private val RadarFace = Color(0xFF000000)
private val RadarGreen = Color(0xFF39FF14)
private val RadarRed = Color(0xFFFF2A2A)

@Composable
fun RadarView(
    telemetry: RobotTelemetry,
    colors: AppColors,
    modifier: Modifier = Modifier,
    square: Boolean = true,
    fullscreen: Boolean = false,
    showExpandButton: Boolean = false,
    showCollapseButton: Boolean = false,
    showDistanceReading: Boolean = false,
    rangeCm: Float = RADAR_RANGE_PORTRAIT_CM,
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
    val textMeasurer = rememberTextMeasurer()
    val sirenActive = telemetry.hasSignal && telemetry.frontDistance in 1..SIREN_DISTANCE_CM
    val sirenMix = if (sirenActive) {
        (sin(frameTimeMs / 90.0).toFloat() + 1f) / 2f
    } else {
        0f
    }
    val radarAccent = if (sirenActive) lerp(RadarGreen, RadarRed, sirenMix) else RadarGreen
    val blipAccent = if (sirenActive) radarAccent else RadarRed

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
            .background(RadarFace)
            .then(
                if (fullscreen) Modifier else Modifier.border(1.dp, colors.border, shape)
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val displayRangeCm = rangeCm.coerceIn(RADAR_RANGE_PORTRAIT_CM, RADAR_RANGE_LANDSCAPE_CM)
            val ringStepCm = if (displayRangeCm <= 150f) 20 else 50
            val ringLabelEveryCm = if (displayRangeCm <= 150f) 20 else 100
            val anglePad = 16.dp.toPx()
            val topReserve = (if (fullscreen) 58.dp else 42.dp).toPx() + anglePad
            val bottomReserve = 20.dp.toPx()
            val sideInset = 18.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height - bottomReserve
            val maxRadius = minOf(cx - sideInset, cy - topReserve).coerceAtLeast(1f)
            val now = frameTimeMs
            val gridColor = radarAccent.copy(alpha = 0.92f)
            val labelStyle = TextStyle(
                color = radarAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            val angleLabelStyle = TextStyle(
                color = radarAccent,
                fontSize = if (fullscreen) 10.sp else 8.sp,
                fontWeight = FontWeight.Bold
            )

            var ringCm = ringStepCm
            while (ringCm <= displayRangeCm.toInt()) {
                val r = maxRadius * (ringCm / displayRangeCm)
                val major = ringCm % ringLabelEveryCm == 0
                drawArc(
                    color = gridColor.copy(alpha = if (major) 0.95f else 0.45f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = if (major) 2.2f else 1.2f)
                )
                if (major) {
                    val label = textMeasurer.measure("$ringCm cm", labelStyle)
                    drawText(
                        textLayoutResult = label,
                        topLeft = Offset(
                            cx + 5.dp.toPx(),
                            (cy - r + 3.dp.toPx()).coerceAtMost(cy - label.size.height)
                        )
                    )
                }
                ringCm += ringStepCm
            }

            for (a in 0..180 step 30) {
                val rad = a * (PI / 180.0)
                val ex = cx + (maxRadius * cos(rad)).toFloat()
                val ey = cy - (maxRadius * sin(rad)).toFloat()
                drawLine(
                    color = gridColor.copy(alpha = if (a == 90) 1f else 0.85f),
                    start = Offset(cx, cy),
                    end = Offset(ex, ey),
                    strokeWidth = if (a == 90) 2.2f else 1.4f
                )
            }

            drawLine(
                color = gridColor,
                start = Offset(cx - maxRadius, cy),
                end = Offset(cx + maxRadius, cy),
                strokeWidth = 2.2f
            )

            for (angle in 0..180) {
                val rad = angle * (PI / 180.0)
                val major = angle % 10 == 0
                val mid = angle % 5 == 0
                val tick = when {
                    major -> 9.dp.toPx()
                    mid -> 6.dp.toPx()
                    else -> 3.2.dp.toPx()
                }
                val innerX = cx + (maxRadius * cos(rad)).toFloat()
                val innerY = cy - (maxRadius * sin(rad)).toFloat()
                val outerX = cx + ((maxRadius + tick) * cos(rad)).toFloat()
                val outerY = cy - ((maxRadius + tick) * sin(rad)).toFloat()
                drawLine(
                    color = gridColor.copy(alpha = if (major) 1f else if (mid) 0.8f else 0.45f),
                    start = Offset(innerX, innerY),
                    end = Offset(outerX, outerY),
                    strokeWidth = if (major) 1.8f else if (mid) 1.3f else 0.9f,
                    cap = StrokeCap.Round
                )
                if (angle % 10 == 0) {
                    val label = textMeasurer.measure("$angle", angleLabelStyle)
                    val labelRadius = maxRadius + 13.dp.toPx()
                    val lx = cx + (labelRadius * cos(rad)).toFloat() - label.size.width / 2f
                    val ly = cy - (labelRadius * sin(rad)).toFloat() - label.size.height / 2f
                    drawText(
                        textLayoutResult = label,
                        topLeft = Offset(
                            lx.coerceIn(2.dp.toPx(), size.width - label.size.width - 2.dp.toPx()),
                            ly.coerceIn(2.dp.toPx(), size.height - label.size.height - 2.dp.toPx())
                        )
                    )
                }
            }

            if (telemetry.hasSignal) {
                val contour = Path()
                var contourStarted = false
                for (angle in 0 until RADAR_BINS) {
                    val dist = scanDistances[angle]
                    val age = now - scanTimes[angle]
                    if (dist < 2f || dist > RADAR_RANGE_LANDSCAPE_CM || scanTimes[angle] == 0L || age > PHOSPHOR_MS) {
                        contourStarted = false
                        continue
                    }
                    val fade = (1f - age / PHOSPHOR_MS.toFloat()).coerceIn(0.16f, 1f)
                    val rNorm = radarPlotRadius(dist, maxRadius, displayRangeCm)
                    val rad = angle * (PI / 180.0)
                    val obsX = cx + (rNorm * cos(rad)).toFloat()
                    val obsY = cy - (rNorm * sin(rad)).toFloat()
                    if (!contourStarted) {
                        contour.moveTo(obsX, obsY)
                        contourStarted = true
                    } else {
                        contour.lineTo(obsX, obsY)
                    }
                    drawCircle(
                        color = blipAccent.copy(alpha = 0.28f * fade),
                        radius = 8.5f,
                        center = Offset(obsX, obsY)
                    )
                    drawCircle(
                        color = blipAccent.copy(alpha = 0.95f * fade),
                        radius = 4.2f,
                        center = Offset(obsX, obsY)
                    )
                }
                drawPath(
                    path = contour,
                    color = blipAccent.copy(alpha = 0.82f),
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val beamRad = beamAngle * (PI / 180.0)
                val bx = cx + (maxRadius * cos(beamRad)).toFloat()
                val by = cy - (maxRadius * sin(beamRad)).toFloat()

                for (trail in 1..42) {
                    val trailAngle = (beamAngle - sweepDir * trail * 0.85f).coerceIn(0f, 180f)
                    val trailRad = trailAngle * (PI / 180.0)
                    val tx = cx + (maxRadius * cos(trailRad)).toFloat()
                    val ty = cy - (maxRadius * sin(trailRad)).toFloat()
                    drawLine(
                        color = radarAccent.copy(alpha = (0.55f / trail).coerceAtMost(0.42f)),
                        start = Offset(cx, cy),
                        end = Offset(tx, ty),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                }

                drawLine(
                    color = radarAccent,
                    start = Offset(cx, cy),
                    end = Offset(bx, by),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )

                val liveHit = liveDistance in 2f..RADAR_RANGE_LANDSCAPE_CM
                if (liveHit) {
                    val rNorm = radarPlotRadius(liveDistance, maxRadius, displayRangeCm)
                    val obsX = cx + (rNorm * cos(beamRad)).toFloat()
                    val obsY = cy - (rNorm * sin(beamRad)).toFloat()
                    val pulse = 0.55f + 0.45f * abs(sin(pingPhase * PI.toFloat() * 2f))
                    drawCircle(
                        color = blipAccent.copy(alpha = 0.34f * pulse),
                        radius = 14f,
                        center = Offset(obsX, obsY)
                    )
                    drawCircle(
                        color = blipAccent,
                        radius = 6.5f,
                        center = Offset(obsX, obsY)
                    )
                }
            }

            drawCircle(
                color = if (telemetry.hasSignal) radarAccent else colors.textMuted,
                radius = 4.5f,
                center = Offset(cx, cy)
            )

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
                color = radarAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            if (telemetry.hasSignal) {
                Text(
                    text = if (Strings.isTurkish()) {
                        "Açı: ${telemetry.servoAngle}°"
                    } else {
                        "Angle: ${telemetry.servoAngle}°"
                    },
                    color = radarAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            if (showDistanceReading && telemetry.hasSignal) {
                if (telemetry.frontDistance in 1..400) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatedCountText(
                            value = telemetry.frontDistance,
                            color = radarAccent,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "cm",
                            color = radarAccent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                } else {
                    AnimatedSwapText(
                        text = "∞",
                        color = radarAccent,
                        fontSize = 32.sp,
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

private fun radarPlotRadius(distanceCm: Float, maxRadius: Float, rangeCm: Float): Float {
    if (maxRadius <= 0f) return 0f
    val clamped = distanceCm.coerceIn(2f, rangeCm)
    return maxRadius * (clamped / rangeCm)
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
        if (distanceCm <= 0 || distanceCm > 400) {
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
            square = false,
            showExpandButton = true,
            rangeCm = 100f,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )
    }
}
