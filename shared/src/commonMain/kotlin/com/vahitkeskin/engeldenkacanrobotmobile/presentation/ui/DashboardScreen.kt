package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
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
    languageMode: LanguageMode = LanguageMode.SYSTEM,
    radarFullscreen: Boolean = false,
    onRadarExpand: () -> Unit = {},
    onRadarCollapse: () -> Unit = {}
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
    val fullscreenProgress by animateFloatAsState(
        targetValue = if (radarFullscreen) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "RadarFullscreenProgress"
    )
    val radarDocked = !radarFullscreen && fullscreenProgress < 0.01f
    var radarSlotX by remember { mutableFloatStateOf(0f) }
    var radarSlotY by remember { mutableFloatStateOf(0f) }
    var radarSlotW by remember { mutableFloatStateOf(0f) }
    var radarSlotH by remember { mutableFloatStateOf(0f) }
    var overlayRootX by remember { mutableFloatStateOf(0f) }
    var overlayRootY by remember { mutableFloatStateOf(0f) }
    val radarPlacement = remember { RadarPlacement() }
    val colorsState = rememberUpdatedState(colors)
    val onRadarExpandState = rememberUpdatedState(onRadarExpand)
    val onRadarCollapseState = rememberUpdatedState(onRadarCollapse)
    val radarMovable = remember(repository, radarPlacement) {
        movableContentOf {
            DashboardRadarHost(
                repository = repository,
                placement = radarPlacement,
                colors = colorsState.value,
                onExpand = onRadarExpandState.value,
                onCollapse = onRadarCollapseState.value
            )
        }
    }

    GlassBackground(colors = colors, isDark = isDark) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val root = coords.positionInRoot()
                    overlayRootX = root.x
                    overlayRootY = root.y
                }
        ) {
            val parentW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val parentH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val portraitChromeAlpha = (1f - fullscreenProgress).coerceIn(0f, 1f)
            val radarX = lerp(radarSlotX - overlayRootX, 0f, fullscreenProgress)
            val radarY = lerp(radarSlotY - overlayRootY, 0f, fullscreenProgress)
            val radarW = lerp(radarSlotW.takeIf { it > 1f } ?: parentW, parentW, fullscreenProgress)
            val radarH = lerp(radarSlotH.takeIf { it > 1f } ?: parentW, parentH, fullscreenProgress)
            val radarCorner = lerp(22f, 0f, fullscreenProgress)
            radarPlacement.docked = radarDocked
            radarPlacement.progress = fullscreenProgress
            radarPlacement.x = radarX
            radarPlacement.y = radarY
            radarPlacement.w = radarW
            radarPlacement.h = radarH
            radarPlacement.corner = radarCorner

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 18.dp)
                    .padding(top = 10.dp, bottom = OverlayActionClearance)
                    .alpha(portraitChromeAlpha),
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
                    onConnect = { repository.connect(TcpTelemetryRepository.AUTO_TARGET) },
                    onDisconnect = { repository.disconnect() }
                )

                BatteryStatusCard(
                    telemetry = telemetry,
                    colors = colors
                )

                DistanceHero(telemetry = telemetry, colors = colors, isDark = isDark)

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val radarCardHeight = 42.dp + 16.dp + (maxWidth / 2) + 20.dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(radarCardHeight)
                            .onGloballyPositioned { coords ->
                                val root = coords.positionInRoot()
                                radarSlotX = root.x
                                radarSlotY = root.y
                                radarSlotW = coords.size.width.toFloat()
                                radarSlotH = coords.size.height.toFloat()
                            }
                    ) {
                        if (radarDocked) {
                            radarMovable()
                        }
                    }
                }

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

            if (!radarDocked && (radarSlotW > 1f || radarFullscreen || fullscreenProgress > 0f)) {
                radarMovable()
            }

            if (portraitChromeAlpha > 0.02f) {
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
                        .alpha(portraitChromeAlpha)
                )
            }
        }
    }
}

private class RadarPlacement {
    var docked by mutableStateOf(true)
    var progress by mutableFloatStateOf(0f)
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var w by mutableFloatStateOf(0f)
    var h by mutableFloatStateOf(0f)
    var corner by mutableFloatStateOf(22f)
}

@Composable
private fun DashboardRadarHost(
    repository: ITelemetryRepository,
    placement: RadarPlacement,
    colors: AppColors,
    onExpand: () -> Unit,
    onCollapse: () -> Unit
) {
    val telemetry by repository.telemetry.collectAsState()
    val density = LocalDensity.current
    val progress = placement.progress
    RadarView(
        telemetry = telemetry,
        colors = colors,
        square = false,
        fullscreen = progress > 0.98f,
        showExpandButton = progress < 0.2f,
        showCollapseButton = progress > 0.8f,
        showDistanceReading = progress > 0.8f,
        rangeCm = lerp(100f, 400f, progress),
        onExpand = onExpand,
        onCollapse = onCollapse,
        modifier = if (placement.docked) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .offset { IntOffset(placement.x.roundToInt(), placement.y.roundToInt()) }
                .size(
                    width = with(density) { placement.w.coerceAtLeast(1f).toDp() },
                    height = with(density) { placement.h.coerceAtLeast(1f).toDp() }
                )
                .clip(RoundedCornerShape(placement.corner.dp))
        }
    )
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction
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
                    if (Strings.isTurkish()) "Yerel ağda robot aranıyor" else "Looking for robot on local network"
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

@Preview(name = "Radar Landscape", widthDp = 850, heightDp = 384)
@Composable
private fun DashboardScreenLandscapeRadarPreview() {
    DashboardScreen(
        repository = remember { MockTelemetryRepository() },
        themeMode = ThemeMode.DARK,
        languageMode = LanguageMode.TR,
        radarFullscreen = true
    )
}
