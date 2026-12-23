package com.vahitkeskin.engeldenkacanrobotmobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.NetworkExtension.NEHotspotNetwork
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIStatusBarStyleDarkContent
import platform.UIKit.UIStatusBarStyleLightContent
import platform.UIKit.setStatusBarStyle
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

class IOSPlatform: Platform {
    override val name: String = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
}

actual fun getPlatform(): Platform = IOSPlatform()

@Composable
actual fun SetSystemBarsTheme(isDark: Boolean) {
    SideEffect {
        val style = if (isDark) UIStatusBarStyleLightContent else UIStatusBarStyleDarkContent
        UIApplication.sharedApplication.setStatusBarStyle(style, animated = true)
    }
}

@Composable
actual fun rememberDeviceHold(): DeviceHold = DeviceHold.PORTRAIT

@Composable
actual fun SetSystemBarsVisible(visible: Boolean) {
}

@Composable
actual fun ApplyTelemetryOrientation(landscape: Boolean) {
}

@Composable
actual fun HandleSystemBack(enabled: Boolean, onBack: () -> Unit) {
}

private val iosLocationManager = CLLocationManager()
private var cachedIosSsid: String? = null

actual fun getRealNetworkInfo(): RealNetworkInfo {
    return RealNetworkInfo(
        isConnected = true,
        ipAddress = "192.168.1.100",
        networkName = cachedIosSsid ?: "Wi-Fi (en0)",
        interfaceName = "en0",
        subnetMask = "255.255.255.0",
        macAddress = "en0 (iOS Device)",
        signalLevel = "Aktif"
    )
}

actual fun requestConnectedWifiAccess() {
    dispatch_async(dispatch_get_main_queue()) {
        if (iosLocationManager.authorizationStatus == kCLAuthorizationStatusNotDetermined) {
            iosLocationManager.requestWhenInUseAuthorization()
        }
    }
}

actual suspend fun fetchConnectedWifiSsid(): String? = withContext(Dispatchers.Main) {
    val ssid = fetchIosHotspotSsid()
    if (!ssid.isNullOrBlank()) {
        cachedIosSsid = ssid
    }
    ssid
}

private suspend fun fetchIosHotspotSsid(): String? = suspendCancellableCoroutine { continuation ->
    NEHotspotNetwork.fetchCurrentWithCompletionHandler { network ->
        val ssid = network?.SSID?.trim()?.ifBlank { null }
        if (continuation.isActive) {
            continuation.resume(ssid)
        }
    }
}

actual fun loadSavedThemeMode(): String =
    platform.Foundation.NSUserDefaults.standardUserDefaults.stringForKey("ekrobot_theme") ?: "SYSTEM"

actual fun saveThemeMode(mode: String) {
    platform.Foundation.NSUserDefaults.standardUserDefaults.setObject(mode, forKey = "ekrobot_theme")
}

actual fun loadSavedLanguageMode(): String =
    platform.Foundation.NSUserDefaults.standardUserDefaults.stringForKey("ekrobot_language") ?: "SYSTEM"

actual fun saveLanguageMode(mode: String) {
    platform.Foundation.NSUserDefaults.standardUserDefaults.setObject(mode, forKey = "ekrobot_language")
}

actual fun loadSavedRobotTarget(): String =
    platform.Foundation.NSUserDefaults.standardUserDefaults.stringForKey("ekrobot_robot_target") ?: ""

actual fun saveRobotTarget(target: String) {
    platform.Foundation.NSUserDefaults.standardUserDefaults.setObject(target, forKey = "ekrobot_robot_target")
}

actual fun isSystemLanguageTurkish(): Boolean {
    val preferred = platform.Foundation.NSLocale.preferredLanguages.firstOrNull() as? String ?: "en"
    return preferred.startsWith("tr", ignoreCase = true)
}

actual fun platformLog(tag: String, message: String) {
    println("$tag: $message")
}
