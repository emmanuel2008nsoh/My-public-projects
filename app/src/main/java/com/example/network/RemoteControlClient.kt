package com.example.network

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.InputStream
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket

sealed interface ConnectionState {
    object Disconnected : ConnectionState
    object Connecting : ConnectionState
    data class Connected(val ip: String, val port: Int) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

class RemoteControlClient {
    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    private val scope = CoroutineScope(Dispatchers.IO)

    suspend fun connect(ip: String, port: Int): Boolean {
        return withContext(Dispatchers.IO) {
            _connectionState.value = ConnectionState.Connecting
            try {
                val newSocket = Socket()
                newSocket.connect(InetSocketAddress(ip, port), 3000)
                socket = newSocket
                writer = BufferedWriter(OutputStreamWriter(newSocket.getOutputStream(), "UTF-8"))
                _connectionState.value = ConnectionState.Connected(ip, port)

                // Start monitor coroutine to detect disconnect
                scope.launch {
                    monitorConnection(newSocket)
                }
                true
            } catch (e: Exception) {
                Log.e("RemoteControlClient", "Connection failed", e)
                _connectionState.value = ConnectionState.Error(e.localizedMessage ?: "Unknown connection error")
                false
            }
        }
    }

    private suspend fun monitorConnection(connectedSocket: Socket) {
        withContext(Dispatchers.IO) {
            try {
                val inputStream: InputStream = connectedSocket.getInputStream()
                val buffer = ByteArray(1024)
                while (_connectionState.value is ConnectionState.Connected) {
                    val read = inputStream.read(buffer)
                    if (read == -1) {
                        // Connection closed from server side
                        disconnect()
                        break
                    }
                }
            } catch (e: Exception) {
                Log.d("RemoteControlClient", "Monitor disconnected or exception", e)
                disconnect()
            }
        }
    }

    suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            try {
                writer?.close()
                socket?.close()
            } catch (e: Exception) {
                Log.e("RemoteControlClient", "Error disconnecting", e)
            } finally {
                writer = null
                socket = null
                _connectionState.value = ConnectionState.Disconnected
            }
        }
    }

    fun sendCommand(cmd: String, args: String? = null) {
        scope.launch {
            val writerRef = writer
            if (writerRef != null && socket?.isConnected == true) {
                try {
                    val line = if (args != null) "$cmd:$args\n" else "$cmd\n"
                    writerRef.write(line)
                    writerRef.flush()
                } catch (e: Exception) {
                    Log.e("RemoteControlClient", "Failed to send command", e)
                    disconnect()
                }
            }
        }
    }
}
