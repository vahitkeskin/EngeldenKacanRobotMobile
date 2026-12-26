package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vahitkeskin.engeldenkacanrobotmobile.SetSystemBarsTheme
import com.vahitkeskin.engeldenkacanrobotmobile.data.MockTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.data.TcpTelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.domain.repository.ITelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.fetchConnectedWifiSsid
import com.vahitkeskin.engeldenkacanrobotmobile.loadSavedRobotTarget
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.LanguageMode
import com.vahitkeskin.engeldenkacanrobotmobile.i18n.Strings
import com.vahitkeskin.engeldenkacanrobotmobile.requestConnectedWifiAccess
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor
import com.vahitkeskin.engeldenkacanrobotmobile.theme.ThemeMode
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    repository: ITelemetryRepository,
    themeMode: ThemeMode,
    languageMode: LanguageMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onLanguageSelected: (LanguageMode) -> Unit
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
    val scrollState = rememberScrollState()

    var robotTarget by remember {
        mutableStateOf(loadSavedRobotTarget().ifBlank { TcpTelemetryRepository.DEFAULT_TARGET })
    }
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

    LaunchedEffect(isConnected, telemetry.i2cInfo.ipAddress) {
        val liveIp = telemetry.i2cInfo.ipAddress
        if (isConnected && liveIp.isNotBlank() && liveIp != "--") {
            robotTarget = "$liveIp:8080"
        }
    }

    GlassBackground(colors = colors, isDark = isDark) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = OverlayNavClearance)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassTopBar(
                title = Strings.settingsTitle,
                subtitle = Strings.settingsSubtitle,
                colors = colors,
                isDark = isDark
            )

            GlassSectionLabel(Strings.connectionTitle, colors)
            GlassCard(colors = colors, isDark = isDark, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isConnected) {
                            val ip = telemetry.i2cInfo.ipAddress.ifBlank { robotTarget }
                            val ssid = telemetry.i2cInfo.wifiSsid.ifBlank { "--" }
                            "$ssid · $ip"
                        } else {
                            Strings.noSignal
                        },
                        color = if (isConnected) EKRobotColor.Status.Success else colors.textMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    GlassField(
                        value = robotTarget,
                        onValueChange = { robotTarget = it },
                        label = if (Strings.isTurkish()) "Wi-Fi kartı IP:PORT (ESP32)" else "Wi-Fi board IP:PORT (ESP32)",
                        colors = colors
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        GlassPillButton(
                            text = if (isConnected) Strings.disconnect else Strings.connect,
                            onClick = {
                                if (isConnected) repository.disconnect() else repository.connect(robotTarget)
                            },
                            modifier = Modifier.weight(1f),
                            containerColor = if (isConnected) EKRobotColor.Status.DangerDark else EKRobotColor.Brand.BluePrimary,
                            colors = colors,
                            isDark = isDark
                        )
                        GlassPillButton(
                            text = "AP",
                            onClick = {
                                robotTarget = TcpTelemetryRepository.AP_TARGET
                                repository.connect(TcpTelemetryRepository.AP_TARGET)
                            },
                            modifier = Modifier.weight(0.45f),
                            filled = false,
                            colors = colors,
                            isDark = isDark
                        )
                    }
                    GlassField(
                        value = wifiSsid,
                        onValueChange = {
                            wifiSsidEditedByUser = true
                            wifiSsid = it
                        },
                        label = Strings.wifiSsidLabel,
                        colors = colors
                    )
                    GlassField(
                        value = wifiPass,
                        onValueChange = { wifiPass = it },
                        label = if (Strings.isTurkish()) "Wi-Fi şifresi" else "Wi-Fi password",
                        colors = colors,
                        password = true
                    )
                    GlassPillButton(
                        text = if (Strings.isTurkish()) "Wi-Fi kartına kaydet (ESP32)" else "Save to Wi-Fi board (ESP32)",
                        onClick = { repository.configureWifi(wifiSsid, wifiPass) },
                        enabled = isConnected && wifiSsid.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = EKRobotColor.Status.Success,
                        colors = colors,
                        isDark = isDark
                    )
                }
            }

            GlassSectionLabel(Strings.sectionAppearance, colors)
            GlassCard(colors = colors, isDark = isDark, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceRow(Strings.optSystem, themeMode == ThemeMode.SYSTEM, colors) { onThemeSelected(ThemeMode.SYSTEM) }
                    ChoiceRow(Strings.optDark, themeMode == ThemeMode.DARK, colors) { onThemeSelected(ThemeMode.DARK) }
                    ChoiceRow(Strings.optLight, themeMode == ThemeMode.LIGHT, colors) { onThemeSelected(ThemeMode.LIGHT) }
                }
            }

            GlassSectionLabel(Strings.sectionLanguage, colors)
            GlassCard(colors = colors, isDark = isDark, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceRow(Strings.optLangAuto, languageMode == LanguageMode.SYSTEM, colors) { onLanguageSelected(LanguageMode.SYSTEM) }
                    ChoiceRow(Strings.optLangTr, languageMode == LanguageMode.TR, colors) { onLanguageSelected(LanguageMode.TR) }
                    ChoiceRow(Strings.optLangEn, languageMode == LanguageMode.EN, colors) { onLanguageSelected(LanguageMode.EN) }
                }
            }

            GlassSectionLabel(Strings.sectionAppInfo, colors)
            GlassCard(colors = colors, isDark = isDark, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoLine(
                        label = Strings.hwAppVersion,
                        value = Strings.splashVersion,
                        colors = colors,
                        onLongClick = { repository.toggleEsp32Log() }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(Strings.hwI2cBus, color = colors.textMuted, fontSize = 13.sp)
                        Text(
                            text = Strings.hwI2cDesc,
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    InfoLine(Strings.hwDeveloper, Strings.splashDevelopedBy, colors)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    colors: AppColors,
    password: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        label = { Text(label, fontSize = 12.sp) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedLabelColor = colors.textMuted,
            unfocusedLabelColor = colors.textMuted,
            focusedBorderColor = EKRobotColor.Brand.BluePrimary,
            unfocusedBorderColor = colors.border,
            cursorColor = EKRobotColor.Brand.BluePrimary
        )
    )
}

@Composable
private fun ChoiceRow(
    title: String,
    selected: Boolean,
    colors: AppColors,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) EKRobotColor.Brand.BluePrimary.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (selected) EKRobotColor.Brand.BluePrimary else Color.Transparent)
                .border(1.5.dp, if (selected) EKRobotColor.Brand.BluePrimary else colors.border, CircleShape)
        )
    }
}

@Composable
private fun InfoLine(
    label: String,
    value: String,
    colors: AppColors,
    onLongClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onLongClick != null) {
                    Modifier
                        .padding(vertical = 8.dp)
                        .pointerInput(onLongClick) {
                            detectTapGestures(onLongPress = { onLongClick() })
                        }
                } else {
                    Modifier
                }
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    SettingsScreen(
        repository = MockTelemetryRepository(),
        themeMode = ThemeMode.DARK,
        languageMode = LanguageMode.TR,
        onThemeSelected = {},
        onLanguageSelected = {}
    )
}
