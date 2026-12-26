package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vahitkeskin.engeldenkacanrobotmobile.SetSystemBarsTheme
import com.vahitkeskin.engeldenkacanrobotmobile.data.MockTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotState
import com.vahitkeskin.engeldenkacanrobotmobile.domain.repository.ITelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.LanguageMode
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.Strings
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor
import com.vahitkeskin.engeldenkacanrobotmobile.theme.ThemeMode
import androidx.compose.ui.tooling.preview.Preview

/**
 * 🎮 RobotControllerScreen - Sanal Kokpit & Robota Doğrudan Müdahale Kumandası
 * KMP (Android, iOS, Desktop) üzerinde çalışan, robotun tüm motorlarına,
 * servosuna, acil frenine ve bataryasına doğrudan hükmeden uzaktan kumanda paneli.
 */
@Composable
fun RobotControllerScreen(
    repository: ITelemetryRepository,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    languageMode: LanguageMode = LanguageMode.SYSTEM,
    onNavigateTo3D: () -> Unit = {}
) {
    val systemInDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemInDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colors = if (isDark) AppColors.Dark else AppColors.Light
    SetSystemBarsTheme(isDark = isDark)
    Strings.currentLanguage = languageMode

    val telemetry by repository.telemetry.collectAsState()
    val isConnected by repository.isConnected.collectAsState()

    var activeDriveDirection by remember { mutableStateOf("STOP") }
    var currentSpeedPwm by remember { mutableStateOf(180f) }
    var manualServoAngle by remember { mutableStateOf(90f) }

    // Telemetrideki servo açısını manuel açıyla senkronize et (otonom moddayken)
    LaunchedEffect(telemetry.servoAngle) {
        if (!telemetry.isManualMode) {
            manualServoAngle = telemetry.servoAngle.toFloat()
        }
    }

    GlassBackground(colors = colors, isDark = isDark) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = OverlayNavClearance)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassTopBar(
                title = Strings.navController,
                subtitle = if (isConnected) Strings.statusLive else Strings.noSignal,
                colors = colors,
                isDark = isDark,
                trailing = {
                    GlassPillButton(
                        text = Strings.btnStop,
                        onClick = {
                            activeDriveDirection = "STOP"
                            repository.emergencyStop()
                        },
                        height = 40.dp,
                        containerColor = EKRobotColor.Status.DangerDark,
                        colors = colors,
                        isDark = isDark
                    )
                }
            )

            // 3. SÜRÜŞ MODU SEÇİCİ (OTONOM vs MANUEL)
            DrivingModeSelector(
                isManual = telemetry.isManualMode,
                colors = colors,
                isDark = isDark,
                onSelectMode = { isManual ->
                    repository.setManualMode(isManual)
                }
            )

            // 4. D-PAD DİREKSİYON & SERVO KONTROL KONSOLU
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // SOL: Taktil D-Pad (Yön Butonları)
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.White)
                        .border(1.dp, if (isDark) Color.White.copy(alpha = 0.16f) else colors.border, RoundedCornerShape(22.dp))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Text(
                            text = Strings.btnForward,
                            color = colors.textMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )

                        // İLERİ BUTONU
                        DPadButton(
                            label = "▲ ${Strings.btnForward}",
                            isActive = activeDriveDirection == "FORWARD",
                            colors = colors,
                            accentColor = EKRobotColor.Status.Success,
                            modifier = Modifier.width(96.dp).height(46.dp),
                            onPress = {
                                activeDriveDirection = "FORWARD"
                                repository.sendDriveCommand("FORWARD", currentSpeedPwm.toInt())
                            },
                            onRelease = {
                                activeDriveDirection = "STOP"
                                repository.sendDriveCommand("STOP", currentSpeedPwm.toInt())
                            }
                        )

                        // ORTA SATIR: SOL - DUR - SAĞ
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DPadButton(
                                label = "◀ ${Strings.btnLeft}",
                                isActive = activeDriveDirection == "LEFT",
                                colors = colors,
                                accentColor = EKRobotColor.Brand.BlueLight,
                                modifier = Modifier.weight(1f).height(44.dp),
                                onPress = {
                                    activeDriveDirection = "LEFT"
                                    repository.sendDriveCommand("LEFT", currentSpeedPwm.toInt())
                                },
                                onRelease = {
                                    activeDriveDirection = "STOP"
                                    repository.sendDriveCommand("STOP", currentSpeedPwm.toInt())
                                }
                            )

                            // DURDUR BUTONU
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(if (activeDriveDirection == "STOP") EKRobotColor.Status.Danger else colors.bgPrimary)
                                    .border(1.5.dp, EKRobotColor.Status.Danger, CircleShape)
                                    .clickable {
                                        activeDriveDirection = "STOP"
                                        repository.sendDriveCommand("STOP", 0)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "■",
                                    color = if (activeDriveDirection == "STOP") Color.White else EKRobotColor.Status.Danger,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            DPadButton(
                                label = "${Strings.btnRight} ▶",
                                isActive = activeDriveDirection == "RIGHT",
                                colors = colors,
                                accentColor = EKRobotColor.Brand.BlueLight,
                                modifier = Modifier.weight(1f).height(44.dp),
                                onPress = {
                                    activeDriveDirection = "RIGHT"
                                    repository.sendDriveCommand("RIGHT", currentSpeedPwm.toInt())
                                },
                                onRelease = {
                                    activeDriveDirection = "STOP"
                                    repository.sendDriveCommand("STOP", currentSpeedPwm.toInt())
                                }
                            )
                        }

                        // GERİ BUTONU
                        DPadButton(
                            label = "▼ ${Strings.btnBackward}",
                            isActive = activeDriveDirection == "BACKWARD",
                            colors = colors,
                            accentColor = EKRobotColor.Status.Warning,
                            modifier = Modifier.width(96.dp).height(46.dp),
                            onPress = {
                                activeDriveDirection = "BACKWARD"
                                repository.sendDriveCommand("BACKWARD", currentSpeedPwm.toInt())
                            },
                            onRelease = {
                                activeDriveDirection = "STOP"
                                repository.sendDriveCommand("STOP", currentSpeedPwm.toInt())
                            }
                        )
                    }
                }

                // SAĞ: Servo Açı Ayarı & Radar Yönü
                Column(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.White)
                        .border(1.dp, if (isDark) Color.White.copy(alpha = 0.16f) else colors.border, RoundedCornerShape(22.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = Strings.servoTitle,
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Anlık Servo Açısı
                    AnimatedCountText(
                        value = manualServoAngle.toInt(),
                        suffix = "°",
                        color = EKRobotColor.Brand.BluePrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )

                    AnimatedSwapText(
                        text = when {
                            manualServoAngle.toInt() in 85..95 -> "🎯 ${Strings.center}"
                            manualServoAngle.toInt() > 95 -> "◀ ${Strings.leftScan}"
                            else -> "▶ ${Strings.rightScan}"
                        },
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Servo Slider
                    Slider(
                        value = manualServoAngle,
                        onValueChange = {
                            manualServoAngle = it
                            repository.setServoAngle(it.toInt())
                        },
                        valueRange = 0f..180f,
                        steps = 11,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Hızlı Açı Butonları
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        QuickAngleBtn("160°", colors, modifier = Modifier.weight(1f)) {
                            manualServoAngle = 160f
                            repository.setServoAngle(160)
                        }
                        QuickAngleBtn("90°", colors, modifier = Modifier.weight(1f)) {
                            manualServoAngle = 90f
                            repository.setServoAngle(90)
                        }
                        QuickAngleBtn("20°", colors, modifier = Modifier.weight(1f)) {
                            manualServoAngle = 20f
                            repository.setServoAngle(20)
                        }
                    }
                }
            }

            // 5. MOTOR HIZ AYARI (PWM SLIDER & VİTES PRESETLERİ)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (isDark) Color.White.copy(alpha = 0.16f) else colors.border)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚡ ${Strings.speedLabel}",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        AnimatedSwapText(
                            text = "${currentSpeedPwm.toInt()} PWM (%${(currentSpeedPwm / 255f * 100).toInt()})",
                            color = EKRobotColor.Brand.BluePrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Slider(
                        value = currentSpeedPwm,
                        onValueChange = {
                            currentSpeedPwm = it
                            if (activeDriveDirection != "STOP") {
                                repository.sendDriveCommand(activeDriveDirection, it.toInt())
                            }
                        },
                        valueRange = 80f..255f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Vites Seçenekleri (Eko / Normal / Turbo)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GearButton(Strings.gearEco, currentSpeedPwm == 120f, colors, Modifier.weight(1f)) {
                            currentSpeedPwm = 120f
                        }
                        GearButton(Strings.gearStandard, currentSpeedPwm == 180f, colors, Modifier.weight(1f)) {
                            currentSpeedPwm = 180f
                        }
                        GearButton(Strings.gearTurbo, currentSpeedPwm == 255f, colors, Modifier.weight(1f)) {
                            currentSpeedPwm = 255f
                        }
                    }
                }
            }

            Text(
                text = when {
                    !telemetry.hasSignal -> Strings.irWaiting
                    telemetry.irCommand < 0 -> Strings.irNone
                    else -> Strings.irCode(telemetry.irCommand, telemetry.irCount)
                },
                color = colors.textSecondary,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth()
            )

        }
    }
}

@Composable
private fun CockpitHeader(
    telemetry: com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotTelemetry,
    isConnected: Boolean,
    colors: AppColors,
    onEmergencyBrake: () -> Unit
) {
    ControllerHeaderCard(
        telemetry = telemetry,
        isConnected = isConnected,
        colors = colors,
        onEmergencyBrake = onEmergencyBrake
    )
}

@Composable
fun BatteryStatusCard(
    telemetry: com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotTelemetry,
    colors: AppColors
) {
    val valid = telemetry.batteryValid
    val pct = if (valid) telemetry.batteryPercentage.coerceIn(0, 100) else 0
    val volt = telemetry.batteryVoltage
    val isChg = telemetry.isCharging
    val isUsb = telemetry.isUsbPowered

    val barColor = when {
        isChg || isUsb -> EKRobotColor.Status.Success
        !valid -> colors.textMuted
        pct <= 15 -> EKRobotColor.Status.Danger
        pct <= 35 -> EKRobotColor.Status.Warning
        else -> EKRobotColor.Status.Success
    }

    val statusText = when {
        isChg -> Strings.batteryCharging
        isUsb && !valid -> Strings.batteryUsbPower
        !valid -> Strings.batteryUnknown
        pct <= 15 -> Strings.batteryCritical
        else -> Strings.batteryDischarging
    }

    val metricText = when {
        valid -> "%$pct (${volt} V / 8.4V)"
        isUsb -> Strings.batteryUsbPower
        else -> "--"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgSecondary)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isChg) "⚡" else "🔋",
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = Strings.batteryTitle,
                        color = colors.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Durum Rozeti (Şarj Oluyor / Kullanımda)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(barColor.copy(alpha = 0.15f))
                        .border(1.dp, barColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    AnimatedSwapText(
                        text = statusText,
                        color = barColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Batarya Doluluk Barı & Metrik
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // İlerleme Çubuğu
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(colors.bgPrimary)
                        .border(0.8.dp, colors.border, RoundedCornerShape(7.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(pct / 100f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(barColor)
                    )
                }

                // Yüzde ve Voltaj Göstergesi
                AnimatedSwapText(
                    text = metricText,
                    color = colors.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun DrivingModeSelector(
    isManual: Boolean,
    colors: AppColors,
    isDark: Boolean,
    onSelectMode: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.White)
            .border(1.dp, if (isDark) Color.White.copy(alpha = 0.16f) else colors.border, RoundedCornerShape(18.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // OTONOM MOD TAB
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(if (!isManual) EKRobotColor.Status.Success else Color.Transparent)
                .clickable { onSelectMode(false) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = Strings.modeAutonomous,
                color = if (!isManual) Color.White else colors.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // MANUEL MOD TAB
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(if (isManual) EKRobotColor.Brand.BluePrimary else Color.Transparent)
                .clickable { onSelectMode(true) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = Strings.modeManual,
                color = if (isManual) Color.White else colors.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DPadButton(
    label: String,
    isActive: Boolean,
    colors: AppColors,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) accentColor else colors.bgPrimary)
            .border(1.2.dp, if (isActive) accentColor else colors.border, RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isActive) Color.White else colors.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun QuickAngleBtn(
    label: String,
    colors: AppColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.bgPrimary)
            .border(0.8.dp, colors.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun GearButton(
    label: String,
    isSelected: Boolean,
    colors: AppColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (isSelected) EKRobotColor.Brand.BluePrimary else colors.bgPrimary)
            .border(1.dp, if (isSelected) EKRobotColor.Brand.BluePrimary else colors.border, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isSelected) Color.White else colors.textMuted,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

// ==========================================
// COMPOSE PREVIEW (BNV ÜSTÜ GÜVENLİ ALAN)
// ==========================================
@Preview
@Composable
private fun RobotControllerScreenPreview() {
    RobotControllerScreen(
        repository = remember { MockTelemetryRepository() },
        themeMode = ThemeMode.DARK,
        languageMode = LanguageMode.TR
    )
}

