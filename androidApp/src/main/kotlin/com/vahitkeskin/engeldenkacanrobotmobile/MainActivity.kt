package com.vahitkeskin.engeldenkacanrobotmobile

import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {
    private val wifiSsidPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AndroidContextHolder.context = applicationContext
        requestWifiSsidPermissions()

        setContent {
            App()
        }
    }

    private fun requestWifiSsidPermissions() {
        val missing = androidWifiSsidPermissions().filter { permission ->
            checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            wifiSsidPermissionLauncher.launch(missing.toTypedArray())
        }
    }
}
