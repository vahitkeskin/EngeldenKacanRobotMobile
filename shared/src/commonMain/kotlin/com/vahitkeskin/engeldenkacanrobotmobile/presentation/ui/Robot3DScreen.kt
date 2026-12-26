package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vahitkeskin.engeldenkacanrobotmobile.SetSystemBarsTheme
import com.vahitkeskin.engeldenkacanrobotmobile.data.MockTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotState
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotTelemetry
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.WheelDirection
import com.vahitkeskin.engeldenkacanrobotmobile.domain.repository.ITelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.LanguageMode
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.Strings
import com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui.engine3d.Camera3D
import com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui.engine3d.Robot3DViewport
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor
import com.vahitkeskin.engeldenkacanrobotmobile.theme.ThemeMode
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 🤖 Robot3DScreen
 * Tam ekranı kaplayan, iki parmakla zoom, çevirme ve gezinme yapılabilen
 * 60-120 FPS akıcı 3D Dijital İkiz Ekranı.
 *
 * Sıfırla, Üstten, Alttan ve İzometrik butonları animasyonlu kamera geçişi yapar.
 * 3D Pasif/Aktif butonu ile ekranın 3D dokunma yakalama özelliği kilitlenebilir,
 * böylece BNV/HorizontalPager ekranları arasında parmakla kaydırma serbest kalır.
 */
@Composable
fun Robot3DScreen(
    repository: ITelemetryRepository,
    is3dActive: Boolean = false,
    onToggle3dActive: () -> Unit = {},
    onNavigateToTelemetry: () -> Unit = {},
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    languageMode: LanguageMode = LanguageMode.SYSTEM,
    robot3dFullscreen: Boolean = false,
    onRobot3dExpand: () -> Unit = {},
    onRobot3dCollapse: () -> Unit = {}
) {
    val systemInDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemInDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    SetSystemBarsTheme(isDark)
    val colors = if (isDark) AppColors.Dark else AppColors.Light
    Strings.currentLanguage = languageMode

    val telemetry by repository.telemetry.collectAsState()
    val isConnected by repository.isConnected.collectAsState()
    val fullscreenProgress by animateFloatAsState(
        targetValue = if (robot3dFullscreen) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "Robot3dFullscreenProgress"
    )
    val portraitChromeAlpha = (1f - fullscreenProgress).coerceIn(0f, 1f)
    val landscapeChromeAlpha = fullscreenProgress.coerceIn(0f, 1f)

    // 3D Kamera Durumu
    val camera = remember { Camera3D() }

    val coroutineScope = rememberCoroutineScope()
    var animationJob by remember { mutableStateOf<Job?>(null) }
    var isTourPlaying by remember { mutableStateOf(false) }

    fun stopTour() {
        if (isTourPlaying) {
            animationJob?.cancel()
            animationJob = null
            isTourPlaying = false
        }
    }

    // İki açı arasındaki en kısa rotasyon farkını hesaplar (-180°..+180°)
    fun shortestDeltaYaw(from: Float, to: Float): Float {
        var d = (to - from) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    // Animasyonlu yumuşak kamera geçiş motoru
    fun animateCameraTo(
        targetYaw: Float,
        targetPitch: Float,
        targetZoom: Float,
        targetPanX: Float = 0f,
        targetPanY: Float = 0f,
        durationMs: Int = 600
    ) {
        stopTour()
        animationJob?.cancel()
        animationJob = coroutineScope.launch {
            val startYaw = camera.yaw
            val startPitch = camera.pitch
            val startZoom = camera.zoom
            val startPanX = camera.panX
            val startPanY = camera.panY

            val deltaYaw = shortestDeltaYaw(startYaw, targetYaw)

            val anim = Animatable(0f)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
            ) {
                val t = value
                camera.yaw = (startYaw + deltaYaw * t) % 360f
                camera.pitch = startPitch + (targetPitch - startPitch) * t
                camera.zoom = startZoom + (targetZoom - startZoom) * t
                camera.panX = startPanX + (targetPanX - startPanX) * t
                camera.panY = startPanY + (targetPanY - startPanY) * t
            }
        }
    }

    // Kullanıcı İsteği: "Oynat butonu sonsuz çalışsın her açıdan bakacak şekilde olsun"
    // Sinematik Sonsuz 3D Tur: 360° orbital süzülme, ön sonar/servo yakın çekimi, üst kuşbakışı,
    // alttan şasi & motorlar ve yan profil arasında kesintisiz döngü (while isActive).
    fun playTour() {
        stopTour()
        isTourPlaying = true
        if (!is3dActive) {
            onToggle3dActive()
        }

        animationJob = coroutineScope.launch {
            try {
                while (isActive) {
                    // 1. AŞAMA: 360° Kesintisiz Çevre Turu (Panoramik Orbital Gezinti)
                    val orbitStartYaw = camera.yaw
                    val orbitAnim = Animatable(0f)
                    orbitAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 5500, easing = LinearEasing)
                    ) {
                        camera.yaw = (orbitStartYaw + 360f * value) % 360f
                        camera.pitch = 32f + 12f * kotlin.math.sin(value * 2f * kotlin.math.PI.toFloat())
                        camera.zoom = 2.0f + 0.2f * kotlin.math.cos(value * 2f * kotlin.math.PI.toFloat())
                        camera.panX = 0f
                        camera.panY = Camera3D.DEFAULT_PAN_Y
                    }

                    if (!isActive) break

                    // 2. AŞAMA: Ön Cephe & HC-SR04 Sensör + SG90 Servo Yakın Detay Açısı
                    val fStartYaw = camera.yaw
                    val fStartPitch = camera.pitch
                    val fStartZoom = camera.zoom
                    val fDeltaYaw = shortestDeltaYaw(fStartYaw, 0f)
                    val frontAnim = Animatable(0f)
                    frontAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 2400, easing = FastOutSlowInEasing)
                    ) {
                        val t = value
                        camera.yaw = (fStartYaw + fDeltaYaw * t) % 360f
                        camera.pitch = fStartPitch + (16f - fStartPitch) * t
                        camera.zoom = fStartZoom + (2.8f - fStartZoom) * t
                        camera.panX = 0f
                        camera.panY = Camera3D.DEFAULT_PAN_Y + 14f * t
                    }

                    if (!isActive) break

                    // 3. AŞAMA: Üst Kuşbakışı Mühendislik Planı (Top-Down 80°)
                    val tStartYaw = camera.yaw
                    val tStartPitch = camera.pitch
                    val tStartZoom = camera.zoom
                    val tStartPanY = camera.panY
                    val tDeltaYaw = shortestDeltaYaw(tStartYaw, 45f)
                    val topAnim = Animatable(0f)
                    topAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 2600, easing = FastOutSlowInEasing)
                    ) {
                        val t = value
                        camera.yaw = (tStartYaw + tDeltaYaw * t) % 360f
                        camera.pitch = tStartPitch + (80f - tStartPitch) * t
                        camera.zoom = tStartZoom + (2.0f - tStartZoom) * t
                        camera.panY = tStartPanY + (Camera3D.DEFAULT_PAN_Y - tStartPanY) * t
                    }

                    if (!isActive) break

                    // 4. AŞAMA: Alttan Şasi, Sarhoş Teker ve DC Motorlar İncelemesi (Underbody -70°)
                    val bStartYaw = camera.yaw
                    val bStartPitch = camera.pitch
                    val bStartZoom = camera.zoom
                    val bDeltaYaw = shortestDeltaYaw(bStartYaw, 180f)
                    val bottomAnim = Animatable(0f)
                    bottomAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 2800, easing = FastOutSlowInEasing)
                    ) {
                        val t = value
                        camera.yaw = (bStartYaw + bDeltaYaw * t) % 360f
                        camera.pitch = bStartPitch + (-70f - bStartPitch) * t
                        camera.zoom = bStartZoom + (2.1f - bStartZoom) * t
                        camera.panY = Camera3D.DEFAULT_PAN_Y
                    }

                    if (!isActive) break

                    // 5. AŞAMA: Yan Profil, Sarı Tahrik Tekerlekleri ve 2S Batarya Paketi (Side 90°)
                    val sStartYaw = camera.yaw
                    val sStartPitch = camera.pitch
                    val sStartZoom = camera.zoom
                    val sDeltaYaw = shortestDeltaYaw(sStartYaw, 90f)
                    val sideAnim = Animatable(0f)
                    sideAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 2500, easing = FastOutSlowInEasing)
                    ) {
                        val t = value
                        camera.yaw = (sStartYaw + sDeltaYaw * t) % 360f
                        camera.pitch = sStartPitch + (24f - sStartPitch) * t
                        camera.zoom = sStartZoom + (2.3f - sStartZoom) * t
                        camera.panY = Camera3D.DEFAULT_PAN_Y
                    }

                    if (!isActive) break

                    // 6. AŞAMA: Yumuşak İzometrik Standart Duruşa Dönüş
                    val hStartYaw = camera.yaw
                    val hStartPitch = camera.pitch
                    val hStartZoom = camera.zoom
                    val hDeltaYaw = shortestDeltaYaw(hStartYaw, -35f)
                    val homeAnim = Animatable(0f)
                    homeAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing)
                    ) {
                        val t = value
                        camera.yaw = (hStartYaw + hDeltaYaw * t) % 360f
                        camera.pitch = hStartPitch + (32f - hStartPitch) * t
                        camera.zoom = hStartZoom + (2.0f - hStartZoom) * t
                        camera.panX = 0f
                        camera.panY = Camera3D.DEFAULT_PAN_Y
                    }
                }
            } finally {
                isTourPlaying = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color.Transparent)
    ) {
        // 1. TAM EKRANI KAPLAYAN 3D VİEWPORT (Robot Tam Ortada ve Ekrana Hakim)
        Robot3DViewport(
            telemetry = telemetry,
            camera = camera,
            is3dActive = is3dActive,
            isDark = isDark,
            modifier = Modifier.fillMaxSize(),
            onDoubleTapReset = {
                animateCameraTo(-35f, 32f, 2.0f, 0f, Camera3D.DEFAULT_PAN_Y)
            },
            onUserInteraction = {
                stopTour()
            }
        )

        // 2. ÜST YÜZEN BİLGİ VE KAMERA KONTROL KARTI
        if (portraitChromeAlpha > 0.02f) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .alpha(portraitChromeAlpha),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Başlık & FSM Rozeti
                FloatingHeader(
                    telemetry = telemetry,
                    colors = colors,
                    onNavigateToTelemetry = onNavigateToTelemetry,
                    showExpandButton = fullscreenProgress < 0.2f,
                    onExpand = onRobot3dExpand
                )

                // Kamera & Hızlı Bakış Çubuğu (Yenilenmiş Yüksek Ergonomi & UX)
                FloatingCameraBar(
                    is3dActive = is3dActive,
                    onToggle3dActive = onToggle3dActive,
                    onReset = { animateCameraTo(-35f, 32f, 2.0f, 0f, Camera3D.DEFAULT_PAN_Y) },
                    onTopView = { animateCameraTo(0f, 85f, 2.0f, 0f, Camera3D.DEFAULT_PAN_Y) },
                    onBottomView = { animateCameraTo(180f, -70f, 2.1f, 0f, Camera3D.DEFAULT_PAN_Y) },
                    onFrontView = { animateCameraTo(0f, 16f, 2.6f, 0f, Camera3D.DEFAULT_PAN_Y + 12f) },
                    onRearView = { animateCameraTo(180f, 16f, 2.6f, 0f, Camera3D.DEFAULT_PAN_Y + 12f) },
                    onRightView = { animateCameraTo(90f, 20f, 2.3f, 0f, Camera3D.DEFAULT_PAN_Y) },
                    onLeftView = { animateCameraTo(-90f, 20f, 2.3f, 0f, Camera3D.DEFAULT_PAN_Y) },
                    isTourPlaying = isTourPlaying,
                    onPlayTour = { playTour() },
                    onStopTour = { stopTour() },
                    colors = colors
                )
            }
        }

        if (landscapeChromeAlpha > 0.02f) {
            LandscapeCameraRail(
                is3dActive = is3dActive,
                onToggle3dActive = onToggle3dActive,
                onReset = { animateCameraTo(-35f, 32f, 2.0f, 0f, Camera3D.DEFAULT_PAN_Y) },
                onTopView = { animateCameraTo(0f, 85f, 2.0f, 0f, Camera3D.DEFAULT_PAN_Y) },
                onBottomView = { animateCameraTo(180f, -70f, 2.1f, 0f, Camera3D.DEFAULT_PAN_Y) },
                onFrontView = { animateCameraTo(0f, 16f, 2.6f, 0f, Camera3D.DEFAULT_PAN_Y + 12f) },
                onRearView = { animateCameraTo(180f, 16f, 2.6f, 0f, Camera3D.DEFAULT_PAN_Y + 12f) },
                onRightView = { animateCameraTo(90f, 20f, 2.3f, 0f, Camera3D.DEFAULT_PAN_Y) },
                onLeftView = { animateCameraTo(-90f, 20f, 2.3f, 0f, Camera3D.DEFAULT_PAN_Y) },
                isTourPlaying = isTourPlaying,
                onPlayTour = { playTour() },
                onStopTour = { stopTour() },
                onCollapse = onRobot3dCollapse,
                colors = colors,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .alpha(landscapeChromeAlpha)
            )
        }

        // 3. ALT YÜZEN TELEMETRİ VE BİLEŞEN METRİK PANELİ + JEST İPUCU
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = if (landscapeChromeAlpha > 0.5f) 10.dp else OverlayNavClearance)
                .padding(horizontal = 12.dp)
                .padding(
                    start = if (landscapeChromeAlpha > 0.5f) 156.dp else 0.dp,
                    end = if (landscapeChromeAlpha > 0.5f) 108.dp else 0.dp
                )
                .alpha(if (landscapeChromeAlpha > 0.5f) 1f else portraitChromeAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Jest / Mod İpucu Rozeti (Açık ve Koyu Temada %100 Uyumlu & Çok Dilli)
            val badgeBg = when {
                isTourPlaying -> if (isDark) EKRobotColor.Alpha.AmberDarkBg else EKRobotColor.Status.WarningBgLight
                is3dActive -> if (isDark) EKRobotColor.Alpha.SlateGlassDark else EKRobotColor.Status.SuccessBgLight
                else -> if (isDark) EKRobotColor.Alpha.SlateGlassSoft else colors.bgSecondary.copy(alpha = 0.95f)
            }
            val badgeBorder = when {
                isTourPlaying -> EKRobotColor.Status.Warning
                is3dActive -> if (isDark) EKRobotColor.Alpha.GreenGlow else EKRobotColor.Status.Success
                else -> if (isDark) EKRobotColor.Alpha.WhiteLine else colors.border
            }
            val badgeTextColor = when {
                isTourPlaying -> if (isDark) EKRobotColor.Status.WarningGold else EKRobotColor.Status.WarningTextLight
                is3dActive -> if (isDark) EKRobotColor.Theme.Dark.LogText else EKRobotColor.Status.SuccessTextLight
                else -> if (isDark) EKRobotColor.Theme.Dark.TextSecondary else colors.textSecondary
            }
            val badgeText = when {
                isTourPlaying -> Strings.hintTourActive
                is3dActive -> Strings.hint3dActive
                else -> Strings.hint3dPassive
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(badgeBg)
                    .border(0.6.dp, badgeBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                AnimatedSwapText(
                    text = badgeText,
                    color = badgeTextColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (landscapeChromeAlpha <= 0.5f) {
                FloatingHardwareMetrics(telemetry, colors)
            }
        }

        if (landscapeChromeAlpha > 0.02f) {
            LandscapeHardwareMetrics(
                telemetry = telemetry,
                colors = colors,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .alpha(landscapeChromeAlpha)
            )
        }
    }
}

@Composable
private fun FloatingHeader(
    telemetry: RobotTelemetry,
    colors: AppColors,
    onNavigateToTelemetry: () -> Unit,
    showExpandButton: Boolean = false,
    onExpand: () -> Unit = {}
) {
    Robot3DHeaderCard(
        telemetry = telemetry,
        colors = colors,
        onNavigateToTelemetry = onNavigateToTelemetry,
        showExpandButton = showExpandButton,
        onExpand = onExpand
    )
}

@Composable
private fun LandscapeCameraRail(
    is3dActive: Boolean,
    onToggle3dActive: () -> Unit,
    onReset: () -> Unit,
    onTopView: () -> Unit,
    onBottomView: () -> Unit,
    onFrontView: () -> Unit,
    onRearView: () -> Unit,
    onRightView: () -> Unit,
    onLeftView: () -> Unit,
    isTourPlaying: Boolean,
    onPlayTour: () -> Unit,
    onStopTour: () -> Unit,
    onCollapse: () -> Unit,
    colors: AppColors,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(148.dp)
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.bgSecondary.copy(alpha = 0.86f))
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Robot3DModeButton(
            expand = false,
            colors = colors,
            onClick = onCollapse
        )
        LandscapeActionButton(
            text = if (is3dActive) "🔓 ${Strings.mode3dActive}" else "🔒 ${Strings.mode3dPassive}",
            active = is3dActive,
            activeColor = EKRobotColor.Status.Success,
            colors = colors,
            onClick = onToggle3dActive
        )
        LandscapeActionButton(
            text = if (isTourPlaying) "⏸️ ${Strings.tourStop}" else "🎬 ${Strings.tourPlayInfinite}",
            active = isTourPlaying,
            activeColor = EKRobotColor.Status.Warning,
            colors = colors,
            onClick = { if (isTourPlaying) onStopTour() else onPlayTour() }
        )
        CameraPresetChip("🎯", Strings.viewStandard, colors, Modifier.fillMaxWidth(), onReset)
        CameraPresetChip("🔝", Strings.viewTop, colors, Modifier.fillMaxWidth(), onTopView)
        CameraPresetChip("🔽", Strings.viewBottom, colors, Modifier.fillMaxWidth(), onBottomView)
        CameraPresetChip("🚘", Strings.viewFront, colors, Modifier.fillMaxWidth(), onFrontView)
        CameraPresetChip("🚗", Strings.viewRear, colors, Modifier.fillMaxWidth(), onRearView)
        CameraPresetChip("➡️", Strings.viewRight, colors, Modifier.fillMaxWidth(), onRightView)
        CameraPresetChip("⬅️", Strings.viewLeft, colors, Modifier.fillMaxWidth(), onLeftView)
    }
}

@Composable
private fun LandscapeActionButton(
    text: String,
    active: Boolean,
    activeColor: Color,
    colors: AppColors,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeColor.copy(alpha = 0.22f) else colors.bgPrimary)
            .border(1.dp, if (active) activeColor else colors.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) activeColor else colors.textPrimary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun FloatingCameraBar(
    is3dActive: Boolean,
    onToggle3dActive: () -> Unit,
    onReset: () -> Unit,
    onTopView: () -> Unit,
    onBottomView: () -> Unit,
    onFrontView: () -> Unit,
    onRearView: () -> Unit,
    onRightView: () -> Unit,
    onLeftView: () -> Unit,
    isTourPlaying: Boolean,
    onPlayTour: () -> Unit,
    onStopTour: () -> Unit,
    colors: AppColors
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.bgSecondary.copy(alpha = 0.78f))
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // ==========================================
            // 1. BİRİNCİL EYLEM ÇUBUĞU (3D Mod & Sonsuz Tur & Ayarlar)
            // ==========================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 3D ETKİLEŞİM / SAYFA KAYDIRMA BUTONU
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (is3dActive) EKRobotColor.Status.Success.copy(alpha = 0.22f)
                            else colors.bgPrimary
                        )
                        .border(
                            1.dp,
                            if (is3dActive) EKRobotColor.Status.Success else colors.border,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable(onClick = onToggle3dActive)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (is3dActive) EKRobotColor.Status.Success else colors.textMuted)
                        )
                        Text(
                            text = if (is3dActive) "🔓 ${Strings.mode3dActive}" else "🔒 ${Strings.mode3dPassive}",
                            color = if (is3dActive) EKRobotColor.Status.Success else colors.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // SONSUZ SİNEMATİK TUR (OYNAT / DURDUR)
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isTourPlaying) EKRobotColor.Status.Warning.copy(alpha = 0.25f)
                            else EKRobotColor.Brand.BlueLight.copy(alpha = 0.16f)
                        )
                        .border(
                            1.dp,
                            if (isTourPlaying) EKRobotColor.Status.Warning else EKRobotColor.Brand.BlueLight.copy(alpha = 0.5f),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            if (isTourPlaying) onStopTour() else onPlayTour()
                        }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (isTourPlaying) "⏸️" else "🎬",
                            fontSize = 12.sp
                        )
                        Text(
                            text = if (isTourPlaying) Strings.tourStop else Strings.tourPlayInfinite,
                            color = if (isTourPlaying) EKRobotColor.Status.Warning else EKRobotColor.Brand.BlueMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // ==========================================
            // 2. KAMERA PERSPEKTİFLERİ (HIZLI AÇI DOCK)
            // ==========================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraPresetChip("🎯", Strings.viewStandard, colors, Modifier.weight(1f), onReset)
                CameraPresetChip("🔝", Strings.viewTop, colors, Modifier.weight(1f), onTopView)
                CameraPresetChip("🔽", Strings.viewBottom, colors, Modifier.weight(1f), onBottomView)
                CameraPresetChip("🚘", Strings.viewFront, colors, Modifier.weight(1f), onFrontView)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraPresetChip("🚗", Strings.viewRear, colors, Modifier.weight(1f), onRearView)
                CameraPresetChip("➡️", Strings.viewRight, colors, Modifier.weight(1f), onRightView)
                CameraPresetChip("⬅️", Strings.viewLeft, colors, Modifier.weight(1f), onLeftView)
            }
        }
    }
}

@Composable
private fun CameraPresetChip(
    icon: String,
    label: String,
    colors: AppColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(colors.bgPrimary)
            .border(0.8.dp, colors.border, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = icon, fontSize = 11.sp, maxLines = 1)
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FloatingHardwareMetrics(
    telemetry: RobotTelemetry,
    colors: AppColors
) {
    val metrics = hardwareMetricItems(telemetry, colors)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        metrics.forEach { item ->
            MiniMetricPill(
                title = item.title,
                value = item.value,
                color = item.color,
                colors = colors,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LandscapeHardwareMetrics(
    telemetry: RobotTelemetry,
    colors: AppColors,
    modifier: Modifier = Modifier
) {
    val metrics = hardwareMetricItems(telemetry, colors)
    Column(
        modifier = modifier
            .padding(end = 10.dp)
            .width(92.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        metrics.forEach { item ->
            MiniMetricPill(
                title = item.title,
                value = item.value,
                color = item.color,
                colors = colors,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private data class HardwareMetricItem(
    val title: String,
    val value: String,
    val color: Color
)

private fun hardwareMetricItems(
    telemetry: RobotTelemetry,
    colors: AppColors
): List<HardwareMetricItem> {
    val leftState = telemetry.leftWheelState
    val rightState = telemetry.rightWheelState
    val distColor = when {
        !telemetry.hasSignal -> colors.textMuted
        telemetry.isDanger -> EKRobotColor.Status.Danger
        telemetry.isWarning -> EKRobotColor.Status.Warning
        else -> EKRobotColor.Status.Success
    }
    return listOf(
        HardwareMetricItem(
            title = Strings.leftWheel,
            value = if (telemetry.hasSignal) "${leftState.direction.symbol} ${leftState.speedPwm}" else "--",
            color = if (leftState.direction == WheelDirection.FORWARD) EKRobotColor.Status.Success else if (leftState.direction == WheelDirection.BACKWARD) EKRobotColor.Status.Danger else colors.textMuted
        ),
        HardwareMetricItem(
            title = Strings.rightWheel,
            value = if (telemetry.hasSignal) "${rightState.speedPwm} ${rightState.direction.symbol}" else "--",
            color = if (rightState.direction == WheelDirection.FORWARD) EKRobotColor.Status.Success else if (rightState.direction == WheelDirection.BACKWARD) EKRobotColor.Status.Danger else colors.textMuted
        ),
        HardwareMetricItem(
            title = Strings.servoMotor,
            value = if (telemetry.hasSignal) "${telemetry.servoAngle}°" else "--°",
            color = EKRobotColor.Brand.BlueLight
        ),
        HardwareMetricItem(
            title = Strings.ultrasonicSensor,
            value = if (telemetry.hasSignal && telemetry.frontDistance > 0) "${telemetry.frontDistance}cm" else "--",
            color = distColor
        )
    )
}

@Composable
private fun MiniMetricPill(
    title: String,
    value: String,
    color: Color,
    colors: AppColors,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Column(
        modifier = modifier
            .background(colors.bgSecondary.copy(alpha = 0.96f), RoundedCornerShape(if (compact) 6.dp else 8.dp))
            .border(1.dp, colors.border, RoundedCornerShape(if (compact) 6.dp else 8.dp))
            .padding(
                horizontal = if (compact) 4.dp else 6.dp,
                vertical = if (compact) 3.dp else 6.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = colors.textMuted,
            fontSize = if (compact) 7.sp else 8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Text(
            text = value,
            color = color,
            fontSize = if (compact) 10.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

// ==========================================
// COMPOSE PREVIEW (BNV ÜSTÜ GÜVENLİ ALAN)
// ==========================================
@Preview
@Composable
private fun Robot3DScreenPreview() {
    Robot3DScreen(
        repository = remember { MockTelemetryRepository() },
        is3dActive = true,
        themeMode = ThemeMode.DARK,
        languageMode = LanguageMode.TR
    )
}

@Preview(name = "Robot 3D Landscape", widthDp = 850, heightDp = 384, showBackground = true)
@Composable
private fun Robot3DScreenLandscapePreview() {
    Robot3DScreen(
        repository = remember { MockTelemetryRepository() },
        is3dActive = true,
        themeMode = ThemeMode.DARK,
        languageMode = LanguageMode.TR,
        robot3dFullscreen = true
    )
}

