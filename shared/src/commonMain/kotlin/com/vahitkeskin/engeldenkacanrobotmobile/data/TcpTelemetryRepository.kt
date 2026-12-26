package com.vahitkeskin.engeldenkacanrobotmobile.data

import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotState
import com.vahitkeskin.engeldenkacanrobotmobile.domain.model.RobotTelemetry
import com.vahitkeskin.engeldenkacanrobotmobile.domain.repository.ITelemetryRepository
import com.vahitkeskin.engeldenkacanrobotmobile.loadSavedRobotTarget
import com.vahitkeskin.engeldenkacanrobotmobile.platformLog
import com.vahitkeskin.engeldenkacanrobotmobile.saveRobotTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TcpTelemetryRepository : ITelemetryRepository {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val writeMutex = Mutex()
    private val client = TcpLineClient()

    private val _telemetry = MutableStateFlow(RobotTelemetry.noSignal())
    override val telemetry: StateFlow<RobotTelemetry> = _telemetry.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    override val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _esp32LogEnabled = MutableStateFlow(false)
    override val esp32LogEnabled: StateFlow<Boolean> = _esp32LogEnabled.asStateFlow()

    private var readerJob: Job? = null
    private var reconnectJob: Job? = null
    private var connectJob: Job? = null
    private var lastTarget: String = DEFAULT_TARGET
    private var shouldStayConnected = false

    override fun connect(target: String) {
        shouldStayConnected = true
        lastTarget = target.ifBlank { AUTO_TARGET }
        openSocket(lastTarget)
    }

    override fun disconnect() {
        shouldStayConnected = false
        reconnectJob?.cancel()
        reconnectJob = null
        connectJob?.cancel()
        connectJob = null
        closeSocket(logDisconnect = true)
    }

    override fun ensureConnected() {
        if (!shouldStayConnected) return
        if (_isConnected.value && client.isOpen()) return
        openSocket(lastTarget.ifBlank { AUTO_TARGET })
    }

    override fun sendDriveCommand(command: String, pwmSpeed: Int) {
        val normalized = command.uppercase().trim()
        val dir = when (normalized) {
            "FORWARD", "FWD" -> "FWD"
            "BACKWARD", "REV" -> "REV"
            "LEFT" -> "LEFT"
            "RIGHT" -> "RIGHT"
            else -> "STOP"
        }
        sendRaw(if (dir == "STOP") "DRIVE:STOP" else "DRIVE:$dir:$pwmSpeed")
        _telemetry.value = _telemetry.value.copy(
            isManualMode = true,
            state = if (dir == "STOP") RobotState.STOPPED else RobotState.MANUAL_OVERRIDE,
            manualDriveCommand = normalized,
            targetPwmSpeed = pwmSpeed
        )
    }

    override fun setServoAngle(angle: Int) {
        val clamped = angle.coerceIn(0, 180)
        sendRaw("SERVO:$clamped")
        _telemetry.value = _telemetry.value.copy(servoAngle = clamped)
    }

    override fun emergencyStop() {
        sendReliable("STOP")
        _telemetry.value = _telemetry.value.copy(
            isManualMode = false,
            state = RobotState.STOPPED,
            manualDriveCommand = "STOP"
        )
        addLog("[ACİL FREN] STOP gönderildi.")
    }

    override fun startAutonomous() {
        sendReliable("START")
        _telemetry.value = _telemetry.value.copy(isManualMode = false, state = RobotState.CRUISING)
        addLog("[Mod] START gönderildi.")
    }

    override fun setManualMode(enabled: Boolean) {
        if (enabled) {
            sendRaw("MODE:MANUAL")
            _telemetry.value = _telemetry.value.copy(
                isManualMode = true,
                state = RobotState.MANUAL_OVERRIDE,
                manualDriveCommand = "STOP"
            )
            addLog("[Mod] Manuel kumanda aktif.")
        } else {
            startAutonomous()
        }
    }

    override fun toggleChargingSimulation() {
        addLog("[Güç] Şarj simülasyonu gerçek donanımda kapalı.")
    }

    override fun configureWifi(ssid: String, password: String) {
        val cleanSsid = ssid.trim()
        if (cleanSsid.isEmpty()) {
            addLog("[Wi-Fi] SSID boş olamaz.")
            return
        }
        sendRaw("WIFI:SET:$cleanSsid:${password.trim()}")
        addLog("[Wi-Fi kartı ESP32] Ayar gönderildi: $cleanSsid")
        scheduleReconnect(2500)
    }

    override fun requestWifiStatus() {
        sendRaw("WIFI:GET")
    }

    private fun openSocket(target: String) {
        reconnectJob?.cancel()
        connectJob?.cancel()
        closeSocket(logDisconnect = false)
        val (requestedHost, port) = if (target.isBlank() || target.equals(AUTO_TARGET, ignoreCase = true)) {
            "" to 8080
        } else {
            parseTarget(target)
        }
        addLog("[Wi-Fi] Robot aranıyor...")
        connectJob = scope.launch {
            val hosts = candidateHosts(requestedHost)
            var lastError: Exception? = null
            for (candidate in hosts) {
                try {
                    if (tryConnect(candidate, port)) return@launch
                } catch (e: Exception) {
                    lastError = e
                    client.close()
                }
            }

            addLog("[Wi-Fi] Bilinen adreslerde robot yok, yerel ağ taranıyor...")
            val scanned = try {
                scanLocalRobotHost(port)
            } catch (e: Exception) {
                lastError = e
                null
            }
            if (scanned != null) {
                try {
                    if (tryConnect(scanned, port)) return@launch
                } catch (e: Exception) {
                    lastError = e
                    client.close()
                }
            }

            _isConnected.value = false
            _telemetry.value = RobotTelemetry.noSignal()
            addLog("[Wi-Fi] Bağlantı kurulamadı: ${lastError?.message ?: "robot bulunamadı"}")
            scheduleReconnect(2000)
        }
    }

    private fun candidateHosts(requestedHost: String): List<String> {
        val savedHost = parseTarget(loadSavedRobotTarget()).first
        return (listOf(requestedHost, savedHost) + FALLBACK_HOSTS)
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(AUTO_TARGET, ignoreCase = true) }
            .distinct()
    }

    private fun tryConnect(host: String, port: Int): Boolean {
        client.connect(host, port, 800)
        val handshake = mutableListOf<String>()
        var confirmed = false
        var attempts = 0
        while (!confirmed && attempts < 8) {
            attempts++
            val line = client.readLine(250)?.trim().orEmpty()
            if (line.isEmpty()) continue
            handshake += line
            if (line.contains("wifi_status") || line.contains("\"front\"")) {
                confirmed = true
            }
        }
        if (!confirmed) {
            client.close()
            return false
        }
        lastTarget = "$host:$port"
        saveRobotTarget(lastTarget)
        _isConnected.value = true
        addLog("[Wi-Fi kartı ESP32] Bağlandı: $host:$port")
        platformLog("Wi-Fi", "Robot bulundu: $host:$port")
        handshake.forEach { handleLine(it) }
        sendRaw("WIFI:GET")
        startReader()
        return true
    }

    private fun startReader() {
        readerJob?.cancel()
        readerJob = scope.launch {
            while (isActive && client.isOpen()) {
                val line = try {
                    client.readLine(400)
                } catch (e: Exception) {
                    addLog("[Wi-Fi] Okuma hatası: ${e.message}")
                    client.close()
                    break
                } ?: continue
                handleLine(line.trim())
            }
            if (_isConnected.value) {
                addLog("[Wi-Fi] Köprü hattı kapandı.")
            }
            _isConnected.value = false
            client.close()
            if (!telemetry.value.hasSignal) {
                _telemetry.value = RobotTelemetry.noSignal()
            } else {
                _telemetry.value = _telemetry.value.copy(hasSignal = false, state = RobotState.DISCONNECTED)
            }
            scheduleReconnect(1500)
        }
    }

    override fun toggleEsp32Log() {
        val enabled = !_esp32LogEnabled.value
        _esp32LogEnabled.value = enabled
        platformLog("Wi-Fi kartı ESP32", if (enabled) "logcat açık" else "logcat kapalı")
    }

    private fun handleLine(line: String) {
        if (line.isEmpty()) return
        if (_esp32LogEnabled.value) {
            beautifyJson(line).lineSequence().forEach { prettyLine ->
                platformLog("Wi-Fi kartı ESP32", prettyLine)
            }
        }
        if (line.contains("\"wifi_status\"")) {
            addLog("[Wi-Fi kartı ESP32] $line")
            val ip = extract(line, "ip")
            val ssid = extract(line, "ssid")
            val rssi = extract(line, "rssi")?.toIntOrNull()
            val packets = extract(line, "robot_packets")?.toIntOrNull()
            val age = extract(line, "robot_age_ms")?.toLongOrNull()
            val current = _telemetry.value
            val live = age != null && age < 2000 && (packets ?: 0) > 0
            _telemetry.value = current.copy(
                hasSignal = current.hasSignal || live,
                i2cInfo = current.i2cInfo.copy(
                    isWifiConnected = line.contains("CONNECTED") || line.contains("AP_MODE"),
                    wifiSsid = ssid ?: current.i2cInfo.wifiSsid,
                    ipAddress = ip ?: current.i2cInfo.ipAddress,
                    rssiDbm = rssi ?: current.i2cInfo.rssiDbm,
                    packetRateHz = if (live) 20 else 0,
                    latencyMs = age?.toInt() ?: current.i2cInfo.latencyMs,
                    isBusHealthy = live
                )
            )
            if (line.contains("\"wifi_status\":\"CONNECTED\"") && ip != null && ip != "0.0.0.0") {
                val nextTarget = "$ip:8080"
                if (nextTarget != lastTarget && !ip.startsWith("192.168.4.")) {
                    lastTarget = nextTarget
                }
            }
            return
        }
        if (line.contains("\"front\"") && line.contains("\"angle\"")) {
            parseTelemetry(line)
        } else {
            addLog("[Wi-Fi kartı ESP32] $line")
        }
    }

    private fun parseTelemetry(raw: String) {
        val front = extract(raw, "front")?.toIntOrNull() ?: return
        val angle = extract(raw, "angle")?.toIntOrNull() ?: 90
        val state = extract(raw, "state")?.toIntOrNull() ?: 0
        val left = extract(raw, "left")?.toIntOrNull() ?: -1
        val right = extract(raw, "right")?.toIntOrNull() ?: -1
        val batOk = extract(raw, "bat_ok") == "1"
        val vbat = extract(raw, "vbat")?.toFloatOrNull() ?: 0f
        val bat = extract(raw, "bat")?.toIntOrNull() ?: -1
        val chg = extract(raw, "chg") == "1"
        val usb = extract(raw, "usb") == "1"
        val vcc = extract(raw, "vcc")?.toFloatOrNull() ?: 0f
        val ir = extract(raw, "ir")?.toIntOrNull() ?: -1
        val irCount = extract(raw, "ir_n")?.toIntOrNull() ?: 0
        val current = _telemetry.value
        _telemetry.value = current.copy(
            frontDistance = front,
            servoAngle = angle,
            state = RobotState.fromCode(state),
            leftDistance = left,
            rightDistance = right,
            batteryVoltage = if (batOk) vbat else 0f,
            batteryPercentage = if (batOk) bat else -1,
            batteryValid = batOk,
            isCharging = chg,
            isUsbPowered = usb,
            boardVoltage = vcc,
            irCommand = ir,
            irCount = irCount,
            hasSignal = true,
            timestamp = 0L,
            isManualMode = state == 3,
            i2cInfo = current.i2cInfo.copy(isBusHealthy = true, packetRateHz = 20)
        )
    }

    private fun sendRaw(command: String) {
        scope.launch {
            writeMutex.withLock {
                try {
                    if (client.isOpen()) client.writeLine(command)
                } catch (e: Exception) {
                    addLog("[Wi-Fi] Komut gönderilemedi: ${e.message}")
                }
            }
        }
    }

    private fun sendReliable(command: String) {
        scope.launch {
            repeat(3) { attempt ->
                writeMutex.withLock {
                    try {
                        if (client.isOpen()) client.writeLine(command)
                    } catch (e: Exception) {
                        addLog("[Wi-Fi] Komut gönderilemedi: ${e.message}")
                    }
                }
                if (attempt < 2) delay(70)
            }
        }
    }

    private fun scheduleReconnect(delayMs: Long) {
        if (!shouldStayConnected) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            if (shouldStayConnected) {
                addLog("[Wi-Fi] Yeniden bağlanılıyor: $lastTarget")
                openSocket(lastTarget.ifBlank { AUTO_TARGET })
            }
        }
    }

    private fun closeSocket(logDisconnect: Boolean) {
        readerJob?.cancel()
        readerJob = null
        client.close()
        if (logDisconnect && _isConnected.value) addLog("[Wi-Fi] Bağlantı kesildi.")
        _isConnected.value = false
        if (logDisconnect) _telemetry.value = RobotTelemetry.noSignal()
    }

    private fun beautifyJson(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return raw
        val out = StringBuilder()
        var indent = 0
        var inString = false
        var escape = false
        for (ch in trimmed) {
            when {
                escape -> {
                    out.append(ch)
                    escape = false
                }
                ch == '\\' && inString -> {
                    out.append(ch)
                    escape = true
                }
                ch == '"' -> {
                    inString = !inString
                    out.append(ch)
                }
                inString -> out.append(ch)
                ch == '{' || ch == '[' -> {
                    out.append(ch)
                    indent++
                    out.append('\n')
                    out.append("  ".repeat(indent))
                }
                ch == '}' || ch == ']' -> {
                    indent = (indent - 1).coerceAtLeast(0)
                    out.append('\n')
                    out.append("  ".repeat(indent))
                    out.append(ch)
                }
                ch == ',' -> {
                    out.append(ch)
                    out.append('\n')
                    out.append("  ".repeat(indent))
                }
                ch == ':' -> out.append(": ")
                ch.isWhitespace() -> Unit
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun addLog(msg: String) {
        val current = _logs.value.toMutableList()
        if (current.size > 40) current.removeAt(0)
        current.add(msg)
        _logs.value = current
    }

    companion object {
        const val DEFAULT_TARGET = "192.168.1.102:8080"
        const val AUTO_TARGET = "auto"
        const val AP_TARGET = "192.168.4.1:8080"
        val FALLBACK_HOSTS = listOf("192.168.1.102", "192.168.1.101", "192.168.4.1")

        fun parseTarget(target: String): Pair<String, Int> {
            val clean = target.trim().removePrefix("tcp://")
            if (clean.isBlank() || clean.equals(AUTO_TARGET, ignoreCase = true)) {
                return "" to 8080
            }
            val parts = clean.split(":")
            val host = parts[0].ifBlank { "192.168.1.102" }
            val port = parts.getOrNull(1)?.toIntOrNull() ?: 8080
            return host to port
        }

        fun extract(json: String, key: String): String? {
            val pattern = "\"$key\"\\s*:\\s*\"?([^\",}]+)\"?".toRegex()
            return pattern.find(json)?.groupValues?.getOrNull(1)
        }
    }
}
