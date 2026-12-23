package com.vahitkeskin.engeldenkacanrobotmobile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vahitkeskin.engeldenkacanrobotmobile.data.TcpTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.requestConnectedWifiAccess
import com.vahitkeskin.engeldenkacanrobotmobile.loadSavedThemeMode
import com.vahitkeskin.engeldenkacanrobotmobile.saveThemeMode
import com.vahitkeskin.engeldenkacanrobotmobile.loadSavedLanguageMode
import com.vahitkeskin.engeldenkacanrobotmobile.saveLanguageMode
import com.vahitkeskin.engeldenkacanrobotmobile.loadSavedRobotTarget
import com.vahitkeskin.engeldenkacanrobotmobile.isSystemLanguageTurkish
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.LanguageMode
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.Strings
import com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui.DashboardScreen
import com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui.GlassBackground
import com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui.Robot3DScreen
import com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui.RobotControllerScreen
import com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui.SettingsScreen
import com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui.SplashScreen
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor
import com.vahitkeskin.engeldenkacanrobotmobile.theme.ThemeMode
import kotlinx.coroutines.launch
import androidx.compose.ui.tooling.preview.Preview

/**
 * 📱 App - Root Multiplatform Compose Container
 * Tüm platformlarda (Android, iOS, Desktop) tam ekran kenardan kenara (edge-to-edge) çalışan,
 * ekranlar arası yatay kaydırma (HorizontalPager swipe) ve senkronize 3 sekmeli
 * Bottom Navigation View (BNV) sunan ana kapsayıcı.
 *
 * Tab 0: 📊 Telemetri (DashboardScreen)      - Radar, HC-SR04, Batarya Yönetimi ve Anasayfa Hızlı Müdahale
 * Tab 1: 🎮 Kumanda (RobotControllerScreen)  - Tam Sanal Kokpit, D-Pad Direksiyon, Servo Kadranı, Vitesler
 * Tab 2: 🤖 Robot 3D (Robot3DScreen)        - Tam ekranı kaplayan, iki parmakla zoom/çevirme destekli 3D Dijital İkiz
 * Tab 3: ⚙️ Ayarlar (SettingsScreen)        - Tema (Sistem/Koyu/Açık), Dil Tercihleri ve Donanım/Sistem Bilgileri
 */
@Composable
fun App() {
    val repository = remember { TcpTelemetryRepository() }
    var themeMode by remember { mutableStateOf(ThemeMode.fromSaved(loadSavedThemeMode())) }
    var languageMode by remember { mutableStateOf(LanguageMode.fromSaved(loadSavedLanguageMode())) }
    Strings.systemLanguageTurkish = isSystemLanguageTurkish()
    Strings.currentLanguage = languageMode

    LaunchedEffect(Unit) {
        requestConnectedWifiAccess()
        val savedTarget = loadSavedRobotTarget()
        repository.connect(savedTarget.ifBlank { TcpTelemetryRepository.AUTO_TARGET })
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, repository) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                repository.ensureConnected()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val systemInDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemInDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colors = if (isDark) AppColors.Dark else AppColors.Light

    // Status bar & Nav bar ikon renklerini anlık senkronize et
    SetSystemBarsTheme(isDark = isDark)
    Strings.currentLanguage = languageMode

    // EKRANLAR ARASI KAYDIRMA (HorizontalPager Swipe) - 4 SEKMELİ YAPI
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val coroutineScope = rememberCoroutineScope()
    // 3D Etkileşim Kilidi: 3D aktifken HorizontalPager kaydırma KESİNLİKLE engellenir
    var is3dActive by remember { mutableStateOf(false) }

    // Başlangıç Teşhis ve Donanım Yükleme Ekranı (Splash Screen)
    var showSplash by remember { mutableStateOf(true) }
    var manualRadarFullscreen by remember { mutableStateOf(false) }
    var manualRobot3dFullscreen by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != 0) {
            manualRadarFullscreen = false
        }
        if (pagerState.currentPage != 2) {
            manualRobot3dFullscreen = false
        }
    }
    val radarFullscreen = !showSplash && pagerState.currentPage == 0 && manualRadarFullscreen
    val robot3dFullscreen = !showSplash && pagerState.currentPage == 2 && manualRobot3dFullscreen
    val immersiveLandscape = radarFullscreen || robot3dFullscreen
    ApplyTelemetryOrientation(landscape = immersiveLandscape)
    SetSystemBarsVisible(visible = !immersiveLandscape)
    HandleSystemBack(enabled = immersiveLandscape) {
        manualRadarFullscreen = false
        manualRobot3dFullscreen = false
    }

    // Sayfa geçiş fonksiyonu (Kullanıcı İsteği: Yan yana veya kaydırmada animasyonlu, 1'den fazla sekme atlamasında direkt geçiş)
    val navigateToTab: (Int) -> Unit = { targetIndex ->
        val current = pagerState.currentPage
        val diff = kotlin.math.abs(targetIndex - current)
        coroutineScope.launch {
            if (diff <= 1) {
                pagerState.animateScrollToPage(targetIndex)
            } else {
                pagerState.scrollToPage(targetIndex)
            }
        }
    }

    MaterialTheme(
        colorScheme = if (isDark) darkColorScheme() else lightColorScheme()
    ) {
        AnimatedContent(
            targetState = showSplash,
            transitionSpec = {
                fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(400))
            },
            label = "SplashTransition"
        ) { isSplash ->
            if (isSplash) {
                SplashScreen(
                    onFinished = { showSplash = false },
                    themeMode = themeMode,
                    languageMode = languageMode,
                    onThemeSelected = {
                        themeMode = it
                        saveThemeMode(it.name)
                    },
                    onLanguageSelected = {
                        languageMode = it
                        saveLanguageMode(it.name)
                    }
                )
            } else {
                GlassBackground(colors = colors, isDark = isDark) {
                    // 1. KAYDIRILABİLİR EKRAN SAYFALARI (Swipe / Gestures)
                    // 3D aktifken ekran kaydırma kesinlikle bloke edilir; sadece butonla geri dönülebilir!
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize().clipToBounds(),
                        userScrollEnabled = when {
                            immersiveLandscape -> false
                            pagerState.currentPage == 2 -> !is3dActive
                            else -> true
                        }
                    ) { page ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                        ) {
                            when (page) {
                                0 -> DashboardScreen(
                                    repository = repository,
                                    themeMode = themeMode,
                                    languageMode = languageMode,
                                    radarFullscreen = radarFullscreen,
                                    onRadarExpand = { manualRadarFullscreen = true },
                                    onRadarCollapse = { manualRadarFullscreen = false }
                                )
                                1 -> RobotControllerScreen(
                                    repository = repository,
                                    themeMode = themeMode,
                                    languageMode = languageMode,
                                    onNavigateTo3D = { navigateToTab(2) }
                                )
                                2 -> Robot3DScreen(
                                    repository = repository,
                                    is3dActive = is3dActive,
                                    onToggle3dActive = { is3dActive = !is3dActive },
                                    onNavigateToTelemetry = { navigateToTab(0) },
                                    themeMode = themeMode,
                                    languageMode = languageMode,
                                    robot3dFullscreen = robot3dFullscreen,
                                    onRobot3dExpand = { manualRobot3dFullscreen = true },
                                    onRobot3dCollapse = { manualRobot3dFullscreen = false }
                                )
                                3 -> SettingsScreen(
                                    repository = repository,
                                    themeMode = themeMode,
                                    languageMode = languageMode,
                                    onThemeSelected = {
                                        themeMode = it
                                        saveThemeMode(it.name)
                                    },
                                    onLanguageSelected = {
                                        languageMode = it
                                        saveLanguageMode(it.name)
                                    }
                                )
                            }
                        }
                    }

                    // 2. BOTTOM NAVIGATION VIEW (BNV)
                    AnimatedVisibility(
                        visible = !immersiveLandscape,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        enter = fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 2 },
                        exit = fadeOut(tween(360, easing = FastOutSlowInEasing)) +
                            slideOutVertically(tween(360, easing = FastOutSlowInEasing)) { it / 2 }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding() // Sistemin alt gezinme çubuğunun kesinlikle üstünde durur
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            BottomNavigationBar(
                                selectedTab = pagerState.currentPage,
                                languageMode = languageMode,
                                onTabSelected = navigateToTab,
                                colors = colors
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavigationBar(
    selectedTab: Int,
    languageMode: LanguageMode,
    onTabSelected: (Int) -> Unit,
    colors: AppColors
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(colors.bgSecondary.copy(alpha = 0.96f))
            .border(1.dp, colors.border, RoundedCornerShape(28.dp))
            .padding(5.dp)
    ) {
        val tabCount = 4
        val tabWidth = maxWidth / tabCount
        val animatedOffset by animateFloatAsState(
            targetValue = selectedTab.toFloat(),
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            label = "BnvIndicatorOffset"
        )

        // Animasyonlu Kayan Vurgu Kapsülü (Sliding Indicator Pill)
        Box(
            modifier = Modifier
                .offset(x = tabWidth * animatedOffset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(23.dp))
                .background(EKRobotColor.Brand.BluePrimary.copy(alpha = 0.92f))
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // TAB 1: TELEMETRİ
            BottomNavItem(
                icon = "📊",
                label = Strings.navTelemetry,
                isSelected = selectedTab == 0,
                colors = colors,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(0) }
            )

            // TAB 2: KUMANDA (KOKPİT)
            BottomNavItem(
                icon = "🎮",
                label = Strings.navController,
                isSelected = selectedTab == 1,
                colors = colors,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(1) }
            )

            // TAB 3: ROBOT 3D DİJİTAL İKİZ
            BottomNavItem(
                icon = "🤖",
                label = Strings.navRobotTwin,
                isSelected = selectedTab == 2,
                colors = colors,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(2) }
            )

            // TAB 4: AYARLAR (Settings)
            BottomNavItem(
                icon = "⚙️",
                label = Strings.navSettings,
                isSelected = selectedTab == 3,
                colors = colors,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(3) }
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: String,
    label: String,
    isSelected: Boolean,
    colors: AppColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) Color.White else colors.textMuted
            )
        }
    }
}

// ==========================================
// COMPOSE PREVIEW
// ==========================================
@Preview
@Composable
private fun AppPreview() {
    App()
}

