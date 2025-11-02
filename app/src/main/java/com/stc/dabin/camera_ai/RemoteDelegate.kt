package com.stc.dabin.camera_ai

import android.util.Log
import com.stc.dabin.camera_ai.NetSocketClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * RemoteTPU: Simple wrapper for NetSocketClient to communicate with a remote TPU server.
 * It handles connection, sending, and receiving in a single call.
 */
class RemoteDelegate(
    private val host: String,
    private val port: Int
) {

    // Internal socket client
    private val client = NetSocketClient(
        host = host,
        port = port,
        onConnected = { println("✅ RemoteTPU connected to $host:$port") },
        onDisconnected = { println("⚠️ RemoteTPU disconnected from $host:$port") },
        onError = { e -> println("❌ RemoteTPU error: ${e.message}") }
    )


    /**
     * Send data and wait for response (blocking).
     * Returns response string or null on timeout/error.
     */
    suspend fun interp(input: ByteArray): String {
        return withContext(Dispatchers.IO) {
            try {
                client.sendByteArrayAndWaitLine(input)
            } catch (e: Exception) {
                Log.e("Error","Connect failed: ${e.message}", e)
                ""
            }

        }
    }


    /**
     * Gracefully close connection.
     */
    fun stop() {
        client.close()
    }

    /**
     * Connection status.
     */
    fun isConnected(): Boolean = client.isConnected()
}
