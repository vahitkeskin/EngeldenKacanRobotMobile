package com.vahitkeskin.engeldenkacanrobotmobile

import androidx.compose.runtime.Composable

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

expect fun platformLog(tag: String, message: String)

@Composable
expect fun SetSystemBarsTheme(isDark: Boolean)

enum class DeviceHold {
    PORTRAIT,
    LANDSCAPE,
    REVERSE_LANDSCAPE;

    val isLandscape: Boolean get() = this != PORTRAIT
}

@Composable
expect fun rememberDeviceHold(): DeviceHold

@Composable
expect fun SetSystemBarsVisible(visible: Boolean)

@Composable
expect fun ApplyTelemetryOrientation(landscape: Boolean)

@Composable
expect fun HandleSystemBack(enabled: Boolean, onBack: () -> Unit)

data class RealNetworkInfo(
    val isConnected: Boolean = false,
    val ipAddress: String = "--",
    val networkName: String = "--",
    val interfaceName: String = "--",
    val subnetMask: String = "--",
    val macAddress: String = "--",
    val signalLevel: String = "--"
)

expect fun getRealNetworkInfo(): RealNetworkInfo

/**
 * Ask the OS for whatever permission is required to read the current Wi-Fi SSID.
 * Password access is not requested because neither Android nor iOS exposes it.
 */
expect fun requestConnectedWifiAccess()

/**
 * Current Wi-Fi network name, or null when it cannot be read.
 * Does not return placeholder labels such as "Wi-Fi (wlan0)".
 */
expect suspend fun fetchConnectedWifiSsid(): String?

expect fun loadSavedThemeMode(): String

expect fun saveThemeMode(mode: String)

expect fun loadSavedLanguageMode(): String

expect fun saveLanguageMode(mode: String)

expect fun loadSavedRobotTarget(): String

expect fun saveRobotTarget(target: String)

expect fun isSystemLanguageTurkish(): Boolean
