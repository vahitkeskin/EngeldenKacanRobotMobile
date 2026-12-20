package com.vahitkeskin.engeldenkacanrobotmobile.data

import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.posix.AF_INET
import platform.posix.IPPROTO_TCP
import platform.posix.POLLIN
import platform.posix.SOCK_STREAM
import platform.posix.close
import platform.posix.connect
import platform.posix.freeaddrinfo
import platform.posix.getaddrinfo
import platform.posix.addrinfo
import platform.posix.memset
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.send
import platform.posix.socket

@OptIn(ExperimentalForeignApi::class)
actual class TcpLineClient actual constructor() {
    private var fd: Int = -1
    private var leftover: String = ""

    actual fun connect(host: String, port: Int, timeoutMs: Int) {
        close()
        memScoped {
            val hints = alloc<addrinfo>()
            memset(hints.ptr, 0, sizeOf<addrinfo>().convert())
            hints.ai_family = AF_INET
            hints.ai_socktype = SOCK_STREAM
            hints.ai_protocol = IPPROTO_TCP
            val resultPtr = alloc<CPointerVar<addrinfo>>()
            val rc = getaddrinfo(host, port.toString(), hints.ptr, resultPtr.ptr)
            if (rc != 0 || resultPtr.value == null) {
                error("ESP32 adresi çözülemedi ($host:$port)")
            }
            val info = resultPtr.value!!
            val sock = socket(info.pointed.ai_family, info.pointed.ai_socktype, info.pointed.ai_protocol)
            if (sock < 0) {
                freeaddrinfo(info)
                error("TCP soket açılamadı")
            }
            val connected = connect(sock, info.pointed.ai_addr, info.pointed.ai_addrlen)
            freeaddrinfo(info)
            if (connected != 0) {
                close(sock)
                error("ESP32 bağlantısı kurulamadı ($host:$port)")
            }
            fd = sock
        }
        leftover = ""
    }

    actual fun writeLine(line: String) {
        if (fd < 0) return
        val payload = (line + "\n").encodeToByteArray()
        payload.usePinned { pinned ->
            send(fd, pinned.addressOf(0), payload.size.convert(), 0)
        }
    }

    actual fun readLine(timeoutMs: Int): String? {
        if (fd < 0) return null
        val newline = leftover.indexOf('\n')
        if (newline >= 0) {
            val line = leftover.substring(0, newline).trimEnd('\r')
            leftover = leftover.substring(newline + 1)
            return line
        }

        memScoped {
            val pfd = alloc<pollfd>()
            pfd.fd = fd
            pfd.events = POLLIN.convert()
            val ready = poll(pfd.ptr, 1.convert(), timeoutMs)
            if (ready <= 0) return null
        }

        val buffer = ByteArray(512)
        val n = buffer.usePinned { pinned ->
            recv(fd, pinned.addressOf(0), buffer.size.convert(), 0).toInt()
        }
        if (n <= 0) {
            close()
            return null
        }
        leftover += buffer.decodeToString(0, n)
        val idx = leftover.indexOf('\n')
        if (idx < 0) return null
        val line = leftover.substring(0, idx).trimEnd('\r')
        leftover = leftover.substring(idx + 1)
        return line
    }

    actual fun close() {
        if (fd >= 0) {
            close(fd)
            fd = -1
        }
        leftover = ""
    }

    actual fun isOpen(): Boolean = fd >= 0
}
