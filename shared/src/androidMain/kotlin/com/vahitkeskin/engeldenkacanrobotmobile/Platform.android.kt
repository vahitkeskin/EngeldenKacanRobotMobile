package com.vahitkeskin.engeldenkacanrobotmobile

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.view.OrientationEventListener
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

object AndroidContextHolder {
    var context: Context? = null
}

@Composable
actual fun SetSystemBarsTheme(isDark: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val window = activity.window ?: return@SideEffect
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val controller = window.insetsController ?: return@SideEffect
                val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                if (isDark) {
                    controller.setSystemBarsAppearance(0, mask)
                } else {
                    controller.setSystemBarsAppearance(mask, mask)
                }
                if (AndroidSystemBarsState.immersive) {
                    controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                }
            } else {
                @Suppress("DEPRECATION")
                val decor = window.decorView
                @Suppress("DEPRECATION")
                var flags = if (isDark) {
                    decor.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
                } else {
                    decor.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                }
                if (AndroidSystemBarsState.immersive) {
                    flags = flags or
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                }
                decor.systemUiVisibility = flags
            }
        }
    }
}

actual fun getRealNetworkInfo(): RealNetworkInfo {
    val ctx = AndroidContextHolder.context
    var ip = "--"
    var mac = "--"
    var ifaceName = "--"
    var subnet = "--"
    var isConnected = false
    var ssid = "--"
    var signal = "--"

    try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        if (interfaces != null) {
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                val addrs = iface.interfaceAddresses
                for (addr in addrs) {
                    val inetAddr = addr.address
                    if (!inetAddr.isLoopbackAddress && inetAddr is Inet4Address) {
                        ip = inetAddr.hostAddress ?: "--"
                        ifaceName = iface.name
                        isConnected = true
                        val prefix = addr.networkPrefixLength.toInt()
                        subnet = prefixToSubnet(prefix)
                        val hw = iface.hardwareAddress
                        if (hw != null && hw.isNotEmpty()) {
                            mac = hw.joinToString(":") { "%02x".format(it) }
                        }
                        if (iface.name.contains("wlan") || iface.name.contains("eth")) {
                            break
                        }
                    }
                }
                if (isConnected && ifaceName.contains("wlan")) break
            }
        }
    } catch (ignored: Exception) {}

    // WifiManager ile gerçek SSID ve RSSI (dBm) al
    if (ctx != null) {
        try {
            val currentSsid = readAndroidWifiSsid(ctx)
            if (!currentSsid.isNullOrBlank()) {
                ssid = currentSsid
            }
            val wifiManager = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val info = currentAndroidWifiInfo(ctx, wifiManager)
            if (info != null && info.networkId != -1) {
                val rssi = info.rssi
                if (rssi != -127 && rssi < 0) {
                    signal = "$rssi dBm"
                }
                if (mac == "--") {
                    @Suppress("DEPRECATION")
                    val hwMac = info.macAddress
                    if (!hwMac.isNullOrBlank() && hwMac != "02:00:00:00:00:00") {
                        mac = hwMac
                    }
                }
            }
        } catch (ignored: Exception) {}
    }

    if (ssid == "--" && isConnected) {
        ssid = "Wi-Fi ($ifaceName)"
    }

    return RealNetworkInfo(
        isConnected = isConnected,
        ipAddress = ip,
        networkName = ssid,
        interfaceName = ifaceName,
        subnetMask = subnet,
        macAddress = mac,
        signalLevel = signal
    )
}

actual fun requestConnectedWifiAccess() {
    // Runtime permission is requested from MainActivity.
}

actual suspend fun fetchConnectedWifiSsid(): String? = withContext(Dispatchers.IO) {
    val ctx = AndroidContextHolder.context ?: return@withContext null
    readAndroidWifiSsid(ctx)
}

fun androidWifiSsidPermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.NEARBY_WIFI_DEVICES,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

private fun hasAndroidWifiSsidPermission(ctx: Context): Boolean {
    val nearbyGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ctx.checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
    val locationGranted =
        ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return nearbyGranted || locationGranted
}

private fun currentAndroidWifiInfo(ctx: Context, wifiManager: WifiManager?): WifiInfo? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val connectivity = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
        val transport = caps?.transportInfo as? WifiInfo
        if (transport != null) return transport
    }
    @Suppress("DEPRECATION")
    return wifiManager?.connectionInfo
}

private fun readAndroidWifiSsid(ctx: Context): String? {
    if (!hasAndroidWifiSsidPermission(ctx)) return null
    return try {
        val wifiManager = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val info = currentAndroidWifiInfo(ctx, wifiManager) ?: return null
        sanitizeWifiSsid(info.ssid)
    } catch (_: Exception) {
        null
    }
}

private fun sanitizeWifiSsid(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val ssid = raw.removePrefix("\"").removeSuffix("\"").trim()
    if (ssid.isBlank()) return null
    if (ssid.equals("<unknown ssid>", ignoreCase = true)) return null
    if (ssid.equals("unknown ssid", ignoreCase = true)) return null
    if (ssid == "0x") return null
    return ssid
}

private fun prefixToSubnet(prefix: Int): String {
    val netmask = if (prefix == 0) 0 else (-1 shl (32 - prefix))
    return "${(netmask shr 24) and 0xff}.${(netmask shr 16) and 0xff}.${(netmask shr 8) and 0xff}.${netmask and 0xff}"
}

private fun uiPrefs() = AndroidContextHolder.context?.getSharedPreferences("ekrobot_ui", Context.MODE_PRIVATE)

private object AndroidSystemBarsState {
    var immersive: Boolean = false
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

private fun holdFromOrientation(degrees: Int, previous: DeviceHold): DeviceHold {
    if (degrees == OrientationEventListener.ORIENTATION_UNKNOWN) return previous
    val landscape = degrees in 55..125
    val reverseLandscape = degrees in 235..305
    val portrait = degrees <= 35 || degrees >= 325 || degrees in 145..215
    return when {
        landscape -> DeviceHold.LANDSCAPE
        reverseLandscape -> DeviceHold.REVERSE_LANDSCAPE
        portrait -> DeviceHold.PORTRAIT
        else -> previous
    }
}

@Composable
actual fun rememberDeviceHold(): DeviceHold {
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hold by remember { mutableStateOf(DeviceHold.PORTRAIT) }
    val holdRef = remember { arrayOf(DeviceHold.PORTRAIT) }

    DisposableEffect(view, lifecycleOwner) {
        val activity = view.context.findActivity()
        if (activity == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : OrientationEventListener(activity) {
            override fun onOrientationChanged(orientation: Int) {
                val next = holdFromOrientation(orientation, holdRef[0])
                holdRef[0] = next
                hold = next
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (listener.canDetectOrientation()) listener.enable()
                Lifecycle.Event.ON_PAUSE -> listener.disable()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            listener.canDetectOrientation()
        ) {
            listener.enable()
        }
        onDispose {
            listener.disable()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return hold
}

@Composable
actual fun SetSystemBarsVisible(visible: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            AndroidSystemBarsState.immersive = !visible
            val activity = view.context.findActivity() ?: return@SideEffect
            val window = activity.window ?: return@SideEffect
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val controller = window.insetsController ?: return@SideEffect
                val bars = WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
                if (visible) {
                    controller.show(bars)
                } else {
                    controller.hide(bars)
                    controller.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = if (visible) {
                    View.SYSTEM_UI_FLAG_VISIBLE
                } else {
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                }
            }
        }
    }
}

@Composable
actual fun HandleSystemBack(enabled: Boolean, onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun ApplyTelemetryOrientation(landscape: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val target = if (landscape) {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            if (activity.requestedOrientation != target) {
                activity.requestedOrientation = target
            }
        }
    }
}

actual fun loadSavedThemeMode(): String = uiPrefs()?.getString("theme", "SYSTEM") ?: "SYSTEM"

actual fun saveThemeMode(mode: String) {
    uiPrefs()?.edit()?.putString("theme", mode)?.apply()
}

actual fun loadSavedLanguageMode(): String = uiPrefs()?.getString("language", "SYSTEM") ?: "SYSTEM"

actual fun saveLanguageMode(mode: String) {
    uiPrefs()?.edit()?.putString("language", mode)?.apply()
}

actual fun loadSavedRobotTarget(): String = uiPrefs()?.getString("robot_target", "") ?: ""

actual fun saveRobotTarget(target: String) {
    uiPrefs()?.edit()?.putString("robot_target", target)?.apply()
}

actual fun isSystemLanguageTurkish(): Boolean {
    return java.util.Locale.getDefault().language.equals("tr", ignoreCase = true)
}

actual fun platformLog(tag: String, message: String) {
    android.util.Log.d(tag, message)
}
