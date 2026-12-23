package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vahitkeskin.engeldenkacanrobotmobile.SetSystemBarsTheme
import com.vahitkeskin.engeldenkacanrobotmobile.data.MockTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.data.TcpTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotTelemetry
import com.vahitkeskin.engeldenkacanrobotmobile.domain.repository.ITelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.LanguageMode
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.Strings
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor
import com.vahitkeskin.engeldenkacanrobotmobile.theme.ThemeMode
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.tooling.preview.Preview

@Composable
fun DashboardScreen(
    repository: ITelemetryRepository = remember { MockTelemetryRepository() },
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    languageMode: LanguageMode = LanguageMode.SYSTEM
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
    val scrollState = rememberScrollState()

    GlassBackground(colors = colors, isDark = isDark) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = OverlayActionClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassTopBar(
                title = Strings.appTitle,
                subtitle = Strings.homeSubtitle,
                colors = colors,
                isDark = isDark,
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
            )

            ConnectionStrip(
                telemetry = telemetry,
                isConnected = isConnected,
                colors = colors,
                isDark = isDark,
                onConnect = { repository.connect(TcpTelemetryRepository.DEFAULT_TARGET) },
                onDisconnect = { repository.disconnect() }
            )

            BatteryStatusCard(
                telemetry = telemetry,
                colors = colors
            )

            DistanceHero(telemetry = telemetry, colors = colors, isDark = isDark)

            RadarView(
                telemetry = telemetry,
                colors = colors,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(146.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ServoGaugeView(
                    telemetry = telemetry,
                    colors = colors,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                SideDistanceCard(
                    telemetry = telemetry,
                    colors = colors,
                    isDark = isDark,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        DriveActionBar(
            isConnected = isConnected || telemetry.hasSignal,
            colors = colors,
            isDark = isDark,
            onStart = { repository.startAutonomous() },
            onStop = { repository.emergencyStop() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = OverlayNavClearance)
        )
    }
}

@Composable
private fun ConnectionStrip(
    telemetry: RobotTelemetry,
    isConnected: Boolean,
    colors: AppColors,
    isDark: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    GlassCard(colors = colors, isDark = isDark, modifier = Modifier.fillMaxWidth(), corner = GlassCornerSmall) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AnimatedSwapText(
                    text = if (isConnected) Strings.statusLive else Strings.noSignal,
                    color = if (isConnected) EKRobotColor.Status.Success else EKRobotColor.Status.Danger,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                val detail = if (isConnected) {
                    val ip = telemetry.i2cInfo.ipAddress.ifBlank { TcpTelemetryRepository.DEFAULT_TARGET }
                    val ssid = telemetry.i2cInfo.wifiSsid.ifBlank { "ESP32" }
                    "$ssid · $ip"
                } else {
                    TcpTelemetryRepository.DEFAULT_TARGET
                }
                AnimatedSwapText(detail, color = colors.textMuted, fontSize = 12.sp)
            }
            GlassPillButton(
                text = if (isConnected) Strings.disconnect else Strings.connect,
                onClick = if (isConnected) onDisconnect else onConnect,
                modifier = Modifier.padding(start = 12.dp),
                filled = !isConnected,
                height = 40.dp,
                containerColor = if (isConnected) EKRobotColor.Status.DangerDark else EKRobotColor.Brand.BluePrimary,
                colors = colors,
                isDark = isDark
            )
        }
    }
}

@Composable
private fun DistanceHero(
    telemetry: RobotTelemetry,
    colors: AppColors,
    isDark: Boolean
) {
    GlassCard(colors = colors, isDark = isDark, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(Strings.sensorTitle, color = colors.textMuted, fontSize = 13.sp)
                if (telemetry.hasSignal) {
                    val distColor = when {
                        telemetry.isDanger -> EKRobotColor.Status.Danger
                        telemetry.isWarning -> EKRobotColor.Status.Warning
                        else -> EKRobotColor.Status.Success
                    }
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedCountText(
                            value = telemetry.frontDistance,
                            color = distColor,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("cm", color = colors.textMuted, fontSize = 16.sp, modifier = Modifier.padding(bottom = 6.dp))
                    }
                } else {
                    AnimatedSwapText("--", color = colors.textMuted, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SideDistanceCard(
    telemetry: RobotTelemetry,
    colors: AppColors,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    GlassCard(colors = colors, isDark = isDark, modifier = modifier, corner = GlassCornerSmall) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            SideRow(Strings.leftScan, telemetry.leftDistance, telemetry.hasSignal, colors)
            SideRow(Strings.rightScan, telemetry.rightDistance, telemetry.hasSignal, colors)
            SideRow(Strings.servoTitle, telemetry.servoAngle, telemetry.hasSignal, colors, suffix = "°")
        }
    }
}

@Composable
private fun SideRow(
    label: String,
    value: Int,
    hasSignal: Boolean,
    colors: AppColors,
    suffix: String = " cm"
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        AnimatedSwapText(label, color = colors.textMuted, fontSize = 13.sp)
        if (hasSignal && value >= 0) {
            AnimatedCountText(
                value = value,
                suffix = suffix,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            AnimatedSwapText("--", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DriveActionBar(
    isConnected: Boolean,
    colors: AppColors,
    isDark: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(colors = colors, isDark = isDark, modifier = modifier.fillMaxWidth(), corner = 28.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            GlassPillButton(
                text = Strings.btnStart,
                onClick = onStart,
                enabled = isConnected,
                modifier = Modifier.weight(1f),
                containerColor = EKRobotColor.Status.Success,
                colors = colors,
                isDark = isDark
            )
            GlassPillButton(
                text = Strings.btnStop,
                onClick = onStop,
                enabled = isConnected,
                modifier = Modifier.weight(1f),
                containerColor = EKRobotColor.Status.DangerDark,
                colors = colors,
                isDark = isDark
            )
        }
    }
}

@Preview
@Composable
private fun DashboardScreenPreview() {
    DashboardScreen(
        repository = remember { MockTelemetryRepository() },
        themeMode = ThemeMode.DARK,
        languageMode = LanguageMode.TR
    )
}
