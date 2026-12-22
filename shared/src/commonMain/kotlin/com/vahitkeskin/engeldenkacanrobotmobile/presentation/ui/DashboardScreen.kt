package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.vahitkeskin.engeldenkacanrobotmobile.SetSystemBarsTheme
import com.vahitkeskin.engeldenkacanrobotmobile.fetchConnectedWifiSsid
import com.vahitkeskin.engeldenkacanrobotmobile.requestConnectedWifiAccess
import com.vahitkeskin.engeldenkacanrobotmobile.data.MockTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.data.TcpTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotState
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotTelemetry
import com.vahitkeskin.engeldenkacanrobotmobile.domain.repository.ITelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.LanguageMode
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.Strings
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor
import com.vahitkeskin.engeldenkacanrobotmobile.theme.ThemeMode
import androidx.compose.ui.tooling.preview.Preview

@Composable
fun DashboardScreen(
    repository: ITelemetryRepository = remember { MockTelemetryRepository() },
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    languageMode: LanguageMode = LanguageMode.SYSTEM
) {
    // Sistem teması ve seçilen modun çözümlenmesi
    val systemInDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemInDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colors = if (isDark) AppColors.Dark else AppColors.Light

    // Telefonun sistem status barı ve navigation bar ikonlarını anlık değiştir
    SetSystemBarsTheme(isDark = isDark)
    Strings.currentLanguage = languageMode

    val telemetry by repository.telemetry.collectAsState()
    val logs by repository.logs.collectAsState()
    val isConnected by repository.isConnected.collectAsState()
    var robotTarget by remember { mutableStateOf(TcpTelemetryRepository.DEFAULT_TARGET) }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPass by remember { mutableStateOf("") }
    var wifiSsidEditedByUser by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        requestConnectedWifiAccess()
        repeat(40) {
            if (wifiSsidEditedByUser) return@LaunchedEffect
            val connectedSsid = fetchConnectedWifiSsid()
            if (!connectedSsid.isNullOrBlank() && wifiSsid.isBlank()) {
                wifiSsid = connectedSsid
                return@LaunchedEffect
            }
            delay(500)
        }
    }

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    var containerScreenY by remember { mutableStateOf(0f) }
    var cardScreenY by remember { mutableStateOf(0f) }

    fun scrollToI2CCardTop() {
        coroutineScope.launch {
            // 1. Frame senkronizasyonu için kısa bir gecikme ver (AnimatedVisibility genişleme başlangıcı)
            delay(50)
            val delta1 = cardScreenY - containerScreenY
            val target1 = (scrollState.value + delta1).toInt().coerceAtLeast(0)
            scrollState.animateScrollTo(
                value = target1,
                animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
            )
            // 2. Genişleme animasyonu tamamlandığında pixel-perfect hassas hizalama
            delay(120)
            val delta2 = cardScreenY - containerScreenY
            if (kotlin.math.abs(delta2) > 2f) {
                val target2 = (scrollState.value + delta2).toInt().coerceAtLeast(0)
                scrollState.animateScrollTo(
                    value = target2,
                    animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    // 1. TÜM EKRAN (Edge-to-Edge Arka Plan)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
    ) {
        // 2. İÇERİK ALANI (Dikey Scroll Edilebilir, Status Bar Altında ve BNV Üstünde)
        // Kullanıcı İsteği: I2C kartı açıldığında üst mesafe tam 10.dp olsun ve HC-SR04 kartının en alt çizgisi asla görünmesin
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 10.dp) // Status bar ile I2C kartı arasındaki mesafe tam 10.dp (HC-SR04 ile arasındaki 10.dp ile birebir aynı)
                .clipToBounds()      // HC-SR04 kartının en alt çizgisinin taşmasını kesin olarak engeller
                .onGloballyPositioned { coordinates ->
                    containerScreenY = coordinates.positionInWindow().y
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 96.dp)  // BNV için en az 16.dp üzerinde güvenli alan
                    .imePadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            // BAŞLIK & DURUM ROZETİ KARTI (BATARYA ROZETİ ENTEGRELİ)
            HeaderCard(
                telemetry = telemetry,
                colors = colors
            )

            WifiBridgeCard(
                colors = colors,
                telemetry = telemetry,
                robotTarget = robotTarget,
                wifiSsid = wifiSsid,
                wifiPass = wifiPass,
                isConnected = isConnected,
                onTargetChange = { robotTarget = it },
                onSsidChange = {
                    wifiSsidEditedByUser = true
                    wifiSsid = it
                },
                onPassChange = { wifiPass = it },
                onConnectToggle = {
                    if (isConnected) repository.disconnect() else repository.connect(robotTarget)
                },
                onConnectAp = {
                    robotTarget = TcpTelemetryRepository.AP_TARGET
                    repository.connect(TcpTelemetryRepository.AP_TARGET)
                },
                onSendWifi = { repository.configureWifi(wifiSsid, wifiPass) },
                onRefreshWifi = { repository.requestWifiStatus() },
                onStart = { repository.startAutonomous() },
                onStop = { repository.emergencyStop() }
            )

            // BATARYA & GÜÇ YÖNETİM KARTI (2S Li-Ion: 7.4V / 8.4V)
            BatteryStatusCard(
                telemetry = telemetry,
                colors = colors,
                onToggleCharging = { repository.toggleChargingSimulation() }
            )

            // GÖRSEL TELEMETRİ PANELLERİ (Radar ve Servo Göstergesi - Yan Yana)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RadarView(
                    telemetry = telemetry,
                    colors = colors,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                ServoGaugeView(
                    telemetry = telemetry,
                    colors = colors,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            // MESAFE METRİK KARTI
            MetricCards(
                telemetry = telemetry,
                colors = colors
            )

            // I2C VERİYOLU & AĞ BİLGİLERİ (Açılır / Kapanır UI & Otomatik En Üste Animasyonlu Kaydırma)
            I2CNetworkCard(
                telemetry = telemetry,
                colors = colors,
                modifier = Modifier.onGloballyPositioned { coordinates ->
                    cardScreenY = coordinates.positionInWindow().y
                },
                onScrollToTop = {
                    scrollToI2CCardTop()
                }
            )

            // TELEMETRİ GÜNLÜĞÜ (Kompakt ve Scroll Edilebilir Terminal)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Strings.logTitle,
                    color = colors.textMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = if (telemetry.hasSignal) "● ${Strings.statusLiveStream}" else "○ ${Strings.statusStandby}",
                    color = if (telemetry.hasSignal) EKRobotColor.Status.Success else colors.textMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.logBg)
                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = true
                ) {
                    if (logs.isEmpty()) {
                        item {
                            Text(
                                text = if (telemetry.hasSignal) Strings.waitingTelemetryStream else "> ${Strings.noSignal}",
                                color = colors.textMuted,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    } else {
                        items(logs.reversed()) { logLine ->
                            Text(
                                text = logLine,
                                color = colors.logText,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Alt kenar boşluğu
            Spacer(modifier = Modifier.height(12.dp))
        }
        }
    }
}

@Composable
private fun HeaderCard(
    telemetry: RobotTelemetry,
    colors: AppColors
) {
    DashboardHeaderCard(
        telemetry = telemetry,
        colors = colors
    )
}

@Composable
private fun WifiBridgeCard(
    colors: AppColors,
    telemetry: RobotTelemetry,
    robotTarget: String,
    wifiSsid: String,
    wifiPass: String,
    isConnected: Boolean,
    onTargetChange: (String) -> Unit,
    onSsidChange: (String) -> Unit,
    onPassChange: (String) -> Unit,
    onConnectToggle: () -> Unit,
    onConnectAp: () -> Unit,
    onSendWifi: () -> Unit,
    onRefreshWifi: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.bgCard)
            .border(0.8.dp, colors.border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (Strings.isTurkish()) "ESP32 WI-FI KÖPRÜSÜ" else "ESP32 WI-FI BRIDGE",
            color = colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isConnected) {
                val ip = telemetry.i2cInfo.ipAddress.ifBlank { robotTarget }
                val ssid = telemetry.i2cInfo.wifiSsid.ifBlank { "--" }
                "● $ssid  •  $ip  •  RSSI ${telemetry.i2cInfo.rssiDbm} dBm"
            } else {
                if (Strings.isTurkish()) "○ ESP32 bağlantısı yok" else "○ ESP32 disconnected"
            },
            color = if (isConnected) EKRobotColor.Status.Success else colors.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = if (Strings.isTurkish())
                "UART: pin 1 → D21, pin 0 → D22, GND → GND. Telefon ESP32 ile aynı ağda olmalı."
            else
                "UART: pin 1 → D21, pin 0 → D22, GND → GND. Phone must share the ESP32 network.",
            color = colors.textMuted,
            fontSize = 10.sp
        )
        OutlinedTextField(
            value = robotTarget,
            onValueChange = onTargetChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("ESP32 IP:PORT", fontSize = 11.sp) }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onConnectToggle,
                modifier = Modifier.weight(1f).height(38.dp),
                contentPadding = PaddingValues(0.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isConnected) EKRobotColor.Status.DangerDark else EKRobotColor.Brand.BluePrimary
                )
            ) {
                Text(
                    text = if (isConnected) "⚡ " + Strings.disconnect else "🔌 " + Strings.connect,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Button(
                onClick = onConnectAp,
                modifier = Modifier.weight(1f).height(38.dp),
                contentPadding = PaddingValues(0.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EKRobotColor.Brand.BluePrimary)
            ) {
                Text(
                    text = if (Strings.isTurkish()) "AP 192.168.4.1" else "AP 192.168.4.1",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        OutlinedTextField(
            value = wifiSsid,
            onValueChange = onSsidChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(if (Strings.isTurkish()) "Wi-Fi adı" else "Wi-Fi SSID", fontSize = 11.sp) }
        )
        OutlinedTextField(
            value = wifiPass,
            onValueChange = onPassChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            label = { Text(if (Strings.isTurkish()) "Wi-Fi şifresi" else "Wi-Fi password", fontSize = 11.sp) }
        )
        Text(
            text = if (Strings.isTurkish())
                "Telefon bağlı olduğu Wi-Fi adını doldurur. Şifreyi işletim sistemi vermez; şifreyi buraya yazın. İki alan da sonradan değiştirilebilir."
            else
                "The phone fills the connected Wi-Fi name. The OS does not expose the password; type it here. Both fields stay editable.",
            color = colors.textMuted,
            fontSize = 10.sp
        )
        Button(
            onClick = onSendWifi,
            enabled = isConnected && wifiSsid.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(36.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EKRobotColor.Status.Success)
        ) {
            Text(
                text = if (Strings.isTurkish()) "Wi-Fi bilgisini ESP32'ye yaz" else "Write Wi-Fi to ESP32",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onRefreshWifi,
                enabled = isConnected,
                modifier = Modifier.weight(1f).height(36.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (Strings.isTurkish()) "Durum" else "Status", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onStart,
                enabled = isConnected,
                modifier = Modifier.weight(1f).height(36.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EKRobotColor.Status.Success)
            ) {
                Text(Strings.btnStart, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Button(
                onClick = onStop,
                enabled = isConnected,
                modifier = Modifier.weight(1f).height(36.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EKRobotColor.Status.DangerDark)
            ) {
                Text(Strings.btnStop, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        Text(
            text = if (Strings.isTurkish())
                "İlk kurulum: telefonda EKRobot_WiFi ağına bağlan, sonra AP 192.168.4.1 ile ESP32'ye yaz."
            else
                "First setup: join EKRobot_WiFi on the phone, then write Wi-Fi through AP 192.168.4.1.",
            color = colors.textMuted,
            fontSize = 10.sp
        )
    }
}

// ==========================================
// COMPOSE PREVIEW (BNV ÜSTÜ GÜVENLİ ALAN)
// ==========================================
@Preview
@Composable
private fun DashboardScreenPreview() {
    DashboardScreen(
        repository = remember { MockTelemetryRepository() },
        themeMode = ThemeMode.DARK,
        languageMode = LanguageMode.TR
    )
}

