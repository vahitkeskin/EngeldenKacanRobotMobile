package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotState
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotTelemetry
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.Strings
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors

/**
 * 🔋 HeaderBatteryPill
 * Yüksek çözünürlüklü donanım/IoT batarya göstergesi.
 * Mikro pil hücresi vektörü (kasa, anot çıkıntısı, doluluk barı) ve net yüzdelik metni içerir.
 * Asla satır atlamaz, ezilmez ve her ekranda kusursuz görünür.
 */
@Composable
fun HeaderBatteryPill(
    batteryPercentage: Int,
    isCharging: Boolean,
    colors: AppColors,
    modifier: Modifier = Modifier,
    batteryValid: Boolean = true,
    isUsbPowered: Boolean = false
) {
    val pct = batteryPercentage.coerceIn(0, 100)
    val batColor = when {
        isCharging || isUsbPowered -> EKRobotColor.Status.Success
        !batteryValid -> colors.textMuted
        pct <= 15 -> EKRobotColor.Status.Danger
        pct <= 35 -> EKRobotColor.Status.Warning
        else -> EKRobotColor.Status.Success
    }

    Box(
        modifier = modifier
            .height(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(batColor.copy(alpha = 0.12f))
            .border(0.8.dp, batColor.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isCharging) {
                Text(
                    text = "⚡",
                    fontSize = 10.sp,
                    color = batColor
                )
            } else if (isUsbPowered && !batteryValid) {
                Text(
                    text = "USB",
                    fontSize = 9.sp,
                    color = batColor,
                    fontWeight = FontWeight.Bold
                )
            } else {
                // Mikro Pil Vektörü (Kasa, Anot Ucu ve Seviye Barı)
                Canvas(modifier = Modifier.size(width = 17.dp, height = 10.dp)) {
                    val strokeW = 1.dp.toPx()
                    val bodyWidth = 14.5.dp.toPx()
                    val bodyHeight = size.height
                    val cornerR = 2.dp.toPx()
                    val nubWidth = 2.dp.toPx()
                    val nubHeight = 4.dp.toPx()

                    // Pil Dış Çerçevesi
                    drawRoundRect(
                        color = batColor,
                        topLeft = Offset(0f, 0f),
                        size = Size(bodyWidth, bodyHeight),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                        style = Stroke(width = strokeW)
                    )

                    // Pozitif (+) Terminal Ucu
                    drawRoundRect(
                        color = batColor,
                        topLeft = Offset(bodyWidth + 0.5.dp.toPx(), (bodyHeight - nubHeight) / 2f),
                        size = Size(nubWidth, nubHeight),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    )

                    // İç Doluluk Barı
                    val fillPad = 2.dp.toPx()
                    val maxFillW = bodyWidth - fillPad * 2f
                    val actualFillW = if (!batteryValid || pct <= 0) 0f else (maxFillW * (pct / 100f)).coerceIn(1.5f, maxFillW)
                    drawRoundRect(
                        color = batColor,
                        topLeft = Offset(fillPad, fillPad),
                        size = Size(actualFillW, bodyHeight - fillPad * 2f),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    )
                }
            }

            if (batteryValid) {
                AnimatedCountText(
                    value = pct,
                    prefix = "%",
                    color = batColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = if (isUsbPowered) Strings.batteryUsbPower else "--",
                    color = batColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * 📡 HeaderStatusBadge
 * Robotun bağlantı ve hareket durumunu gösteren, asla satır atlamayan kompakt rozet.
 */
@Composable
fun HeaderStatusBadge(
    telemetryHasSignal: Boolean,
    robotState: RobotState,
    colors: AppColors,
    modifier: Modifier = Modifier
) {
    val badgeText = if (!telemetryHasSignal) {
        Strings.noSignal
    } else {
        when (robotState) {
            RobotState.CRUISING -> if (Strings.isTurkish()) "Seyir" else "Cruise"
            RobotState.AVOIDING -> if (Strings.isTurkish()) "Kaçış" else "Avoid"
            RobotState.MANUAL_OVERRIDE -> if (Strings.isTurkish()) "Manuel" else "Manual"
            RobotState.STOPPED -> if (Strings.isTurkish()) "Durduruldu" else "Stopped"
            else -> Strings.noSignal
        }
    }

    val badgeColor = if (telemetryHasSignal) robotState.badgeColor else EKRobotColor.Status.Danger
    val dotColor = if (telemetryHasSignal) EKRobotColor.Status.Success else EKRobotColor.Status.Danger

    Box(
        modifier = modifier
            .height(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(badgeColor.copy(alpha = 0.16f))
            .border(0.8.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            AnimatedSwapText(
                text = badgeText,
                color = if (telemetryHasSignal) colors.textPrimary else badgeColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * 🧭 DashboardHeaderCard (Telemetri Ekranı Üst Toolbar)
 */
@Composable
fun DashboardHeaderCard(
    telemetry: RobotTelemetry,
    colors: AppColors,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgSecondary.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (telemetry.hasSignal) EKRobotColor.Status.Success else EKRobotColor.Status.Danger)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = Strings.appTitle,
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Strings.i2cBus,
                    color = colors.textMuted,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HeaderBatteryPill(
                batteryPercentage = telemetry.batteryPercentage,
                isCharging = telemetry.isCharging,
                colors = colors,
                batteryValid = telemetry.batteryValid,
                isUsbPowered = telemetry.isUsbPowered
            )
            HeaderStatusBadge(
                telemetryHasSignal = telemetry.hasSignal,
                robotState = telemetry.state,
                colors = colors
            )
        }
    }
}

/**
 * 🤖 Robot3DHeaderCard (3D Dijital İkiz Ekranı Üst Toolbar)
 */
@Composable
fun Robot3DHeaderCard(
    telemetry: RobotTelemetry,
    colors: AppColors,
    onNavigateToTelemetry: () -> Unit,
    modifier: Modifier = Modifier,
    showExpandButton: Boolean = false,
    onExpand: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgSecondary.copy(alpha = 0.78f))
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (telemetry.hasSignal) EKRobotColor.Status.Success else EKRobotColor.Status.Danger)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (Strings.isTurkish()) "Robot 3D" else "Robot 3D",
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HeaderBatteryPill(
                batteryPercentage = telemetry.batteryPercentage,
                isCharging = telemetry.isCharging,
                colors = colors,
                batteryValid = telemetry.batteryValid,
                isUsbPowered = telemetry.isUsbPowered
            )
            HeaderStatusBadge(
                telemetryHasSignal = telemetry.hasSignal,
                robotState = telemetry.state,
                colors = colors
            )
            if (showExpandButton) {
                Robot3DModeButton(
                    expand = true,
                    colors = colors,
                    onClick = onExpand
                )
            }
        }
    }
}

@Composable
internal fun Robot3DModeButton(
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

/**
 * 🎮 ControllerHeaderCard (Sanal Kokpit & Kumanda Ekranı Üst Toolbar)
 */
@Composable
fun ControllerHeaderCard(
    telemetry: RobotTelemetry,
    isConnected: Boolean,
    colors: AppColors,
    onEmergencyBrake: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgSecondary.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) EKRobotColor.Status.Success else EKRobotColor.Status.Danger)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = Strings.cockpitTitle,
                    color = colors.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Strings.cockpitSubtitle,
                    color = colors.textMuted,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HeaderBatteryPill(
                batteryPercentage = telemetry.batteryPercentage,
                isCharging = telemetry.isCharging,
                colors = colors,
                batteryValid = telemetry.batteryValid,
                isUsbPowered = telemetry.isUsbPowered
            )

            // ACİL FREN BUTONU
            Button(
                onClick = onEmergencyBrake,
                shape = RoundedCornerShape(7.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EKRobotColor.Status.DangerDark),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text(
                    text = Strings.btnEmergencyStop,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

// ==========================================
// COMPOSE PREVIEW (BNV ÜSTÜ GÜVENLİ ALAN)
// ==========================================
@Preview
@Composable
private fun AppToolbarPreview() {
    val sample = RobotTelemetry(
        frontDistance = 35,
        batteryPercentage = -1,
        batteryVoltage = 0f,
        batteryValid = false,
        hasSignal = false
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EKRobotColor.Alpha.NightDeepest)
            .padding(16.dp)
            .padding(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DashboardHeaderCard(telemetry = sample, colors = AppColors.Dark)
        Robot3DHeaderCard(telemetry = sample, colors = AppColors.Dark, onNavigateToTelemetry = {})
        ControllerHeaderCard(telemetry = sample, isConnected = false, colors = AppColors.Dark, onEmergencyBrake = {})
    }
}

