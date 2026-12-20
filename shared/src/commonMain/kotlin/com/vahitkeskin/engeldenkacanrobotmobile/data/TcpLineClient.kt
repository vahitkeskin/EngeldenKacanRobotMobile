package com.vahitkeskin.engeldenkacanrobotmobile.data

expect class TcpLineClient() {
    fun connect(host: String, port: Int, timeoutMs: Int)
    fun writeLine(line: String)
    fun readLine(timeoutMs: Int): String?
    fun close()
    fun isOpen(): Boolean
}
