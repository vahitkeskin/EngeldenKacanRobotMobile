package com.vahitkeskin.engeldenkacanrobotmobile

import androidx.compose.runtime.Composable

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

@Composable
expect fun SetSystemBarsTheme(isDark: Boolean)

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

expect fun isSystemLanguageTurkish(): Boolean
