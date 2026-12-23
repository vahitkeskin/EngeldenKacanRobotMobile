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
    val prefix = ipv4Prefix(localIp) ?: return@withContext null
    val selfHost = localIp.substringAfterLast('.').toIntOrNull()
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
                        if (probeRobot(host, port)) {
                            found.compareAndSet(null, host)
                        }
                    }
                }
            }
            .awaitAll()
    }
    found.get()
}

internal fun ipv4Prefix(ip: String): String? {
    val parts = ip.split('.')
    if (parts.size != 4) return null
    if (parts.any { it.toIntOrNull() !in 0..255 }) return null
    return parts.take(3).joinToString(".")
}

internal fun probeRobot(host: String, port: Int): Boolean {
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
