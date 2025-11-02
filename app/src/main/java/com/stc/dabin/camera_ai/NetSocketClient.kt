package com.stc.dabin.camera_ai

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.*
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.util.concurrent.atomic.AtomicBoolean

class NetSocketClient(
    private val host: String,
    private val port: Int,
    private val onConnected: () -> Unit = {},
    private val onDisconnected: () -> Unit = {},
    private val onError: (Throwable) -> Unit = {}
) {
    companion object {
        private const val TAG = "NetSocketClient"
    }

    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private var reader: BufferedReader? = null
    private val connected = AtomicBoolean(false)

    /**
     * 发送 ByteArray 并等待服务端返回一行响应
     * - 如果未连接，会尝试重连一次
     * - 重连失败或发送/接收失败都会直接抛异常
     */
    suspend fun sendByteArrayAndWaitLine(message: ByteArray, timeoutMs: Long = 5000): String =
        withContext(Dispatchers.IO) {
            // 1️⃣ 如果未连接，尝试一次 connect
            if (!isConnected()) {
                if (!connect(timeoutMs)) {
                    throw IOException("Failed to connect to $host:$port")
                }
            }

            val out = socket?.getOutputStream() ?: throw IOException("OutputStream null")
            val input = reader ?: throw IOException("BufferedReader null")

            try {
                // 写长度前缀 + 数据
                val lenPrefix = ByteBuffer.allocate(4).putInt(message.size).array()
                out.write(lenPrefix)
                out.write(message)
                out.flush()
                Log.d(TAG, "Sent ${message.size} bytes to server")

                // 等待服务端响应
                return@withContext withTimeout(timeoutMs) {
                    input.readLine() ?: throw IOException("Stream closed while waiting for response")
                }
            } catch (e: Exception) {
                onError(e)
                closeInternal()
                throw e
            }
        }

    /** 主动连接服务器，返回是否成功 */
    suspend fun connect(timeoutMs: Long = 5000): Boolean = withContext(Dispatchers.IO) {
        try {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), timeoutMs.toInt())
            val out = BufferedWriter(OutputStreamWriter(s.getOutputStream(), Charset.defaultCharset()))
            val inp = BufferedReader(InputStreamReader(s.getInputStream(), Charset.defaultCharset()))

            closeInternal()  // 清理旧 socket
            socket = s
            writer = out
            reader = inp
            connected.set(true)
            onConnected()
            Log.d(TAG, "Connected to $host:$port")
            true
        } catch (e: Exception) {
            onError(e)
            Log.e(TAG, "Connect failed: ${e.message}", e)
            false
        }
    }

    /** 判断是否连接 */
    fun isConnected(): Boolean = connected.get()

    /** 主动关闭客户端 */
    fun close() {
        closeInternal()
        if (connected.get()) onDisconnected()
    }

    /** 内部关闭 socket/流 */
    private fun closeInternal() {
        try { reader?.close() } catch (_: Exception) {}
        try { writer?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        reader = null
        writer = null
        socket = null
        connected.set(false)
    }
}
