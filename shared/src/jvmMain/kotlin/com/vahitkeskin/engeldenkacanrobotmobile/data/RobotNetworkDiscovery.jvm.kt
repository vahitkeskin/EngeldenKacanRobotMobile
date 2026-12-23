package com.vahitkeskin.engeldenkacanrobotmobile.data

import com.vahitkeskin.engeldenkacanrobotmobile.getRealNetworkInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicReference

internal actual suspend fun scanLocalRobotHost(port: Int): String? = withContext(Dispatchers.IO) {
    val localIp = getRealNetworkInfo().ipAddress
    val parts = localIp.split('.')
    if (parts.size != 4 || parts.any { it.toIntOrNull() !in 0..255 }) return@withContext null
    val prefix = parts.take(3).joinToString(".")
    val selfHost = parts[3].toInt()
    val found = AtomicReference<String?>(null)
    val gate = Semaphore(4)

    coroutineScope {
        (1..254)
            .filter { it != selfHost }
            .map { last ->
                async {
                    if (found.get() != null) return@async
                    gate.withPermit {
                        if (found.get() != null) return@withPermit
                        val host = "$prefix.$last"
                        if (probeJvmRobot(host, port)) {
                            found.compareAndSet(null, host)
                        }
                    }
                }
            }
            .awaitAll()
    }
    found.get()
}

private fun probeJvmRobot(host: String, port: Int): Boolean {
    return try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), 180)
            socket.soTimeout = 450
            socket.tcpNoDelay = true
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
            val line = reader.readLine().orEmpty()
            line.contains("wifi_status") || line.contains("\"front\"")
        }
    } catch (_: Exception) {
        false
    }
}
