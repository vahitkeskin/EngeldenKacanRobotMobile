package com.vahitkeskin.engeldenkacanrobotmobile.data

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

actual class TcpLineClient actual constructor() {
    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: OutputStreamWriter? = null

    actual fun connect(host: String, port: Int, timeoutMs: Int) {
        close()
        val s = Socket()
        s.connect(InetSocketAddress(host, port), timeoutMs)
        s.soTimeout = 250
        s.tcpNoDelay = true
        socket = s
        reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))
        writer = OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8)
    }

    actual fun writeLine(line: String) {
        val out = writer ?: return
        out.write(line)
        out.write("\n")
        out.flush()
    }

    actual fun readLine(timeoutMs: Int): String? {
        val s = socket ?: return null
        val r = reader ?: return null
        s.soTimeout = timeoutMs
        return try {
            val line = r.readLine()
            if (line == null) close()
            line
        } catch (_: java.net.SocketTimeoutException) {
            null
        }
    }

    actual fun close() {
        try { writer?.close() } catch (_: Exception) {}
        try { reader?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        writer = null
        reader = null
        socket = null
    }

    actual fun isOpen(): Boolean = socket?.isConnected == true && socket?.isClosed == false
}
