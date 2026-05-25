package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.ConnectionDevice
import com.example.data.ConnectionRepository
import com.example.network.ConnectionState
import com.example.network.RemoteControlClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RemoteControlViewModel(
    application: Application,
    private val repository: ConnectionRepository
) : AndroidViewModel(application) {

    val client = RemoteControlClient()
    val connectionState: StateFlow<ConnectionState> = client.connectionState

    val savedDevices: StateFlow<List<ConnectionDevice>> = repository.allDevices
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val sensitivityState = MutableStateFlow(1.5f)

    // Keep track of modifier key held states
    val ctrlHeldState = MutableStateFlow(false)
    val altHeldState = MutableStateFlow(false)
    val shiftHeldState = MutableStateFlow(false)
    val winHeldState = MutableStateFlow(false) // CMD key on Mac, Windows key on Windows

    fun connectDevice(name: String, ip: String, port: Int) {
        viewModelScope.launch {
            val success = client.connect(ip, port)
            if (success) {
                // Save or update in Room Database
                val existingDevice = savedDevices.value.find { it.ipAddress == ip }
                val deviceName = name.ifBlank { "Computer ($ip)" }
                if (existingDevice != null) {
                    repository.insert(
                        existingDevice.copy(
                            name = deviceName,
                            port = port,
                            lastConnected = System.currentTimeMillis()
                        )
                    )
                } else {
                    repository.insert(
                        ConnectionDevice(
                            name = deviceName,
                            ipAddress = ip,
                            port = port,
                            lastConnected = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    fun disconnectDevice() {
        viewModelScope.launch {
            // Clean up held key modifiers on disconnect
            resetModifiers()
            client.disconnect()
        }
    }

    fun deleteDevice(device: ConnectionDevice) {
        viewModelScope.launch {
            repository.delete(device)
        }
    }

    fun updateSensitivity(sensitivity: Float) {
        sensitivityState.value = sensitivity
    }

    fun sendMouseMove(dx: Float, dy: Float) {
        val scaledDx = dx * sensitivityState.value
        val scaledDy = dy * sensitivityState.value
        // Format to 2 decimal places to minimize bandwidth
        val formattedDx = String.format("%.2f", scaledDx)
        val formattedDy = String.format("%.2f", scaledDy)
        client.sendCommand("MOVE", "$formattedDx,$formattedDy")
    }

    fun sendMouseClick(button: String) {
        client.sendCommand("CLICK", button)
    }

    fun sendScroll(dy: Float) {
        val scaledDy = dy * sensitivityState.value
        val formattedDy = String.format("%.2f", scaledDy)
        client.sendCommand("SCROLL", formattedDy)
    }

    fun sendText(text: String) {
        client.sendCommand("TEXT", text)
    }

    fun sendKey(key: String) {
        client.sendCommand("KEY", key)
    }

    fun toggleCtrl() {
        val newState = !ctrlHeldState.value
        ctrlHeldState.value = newState
        if (newState) {
            client.sendCommand("KEY_DOWN", "ctrl")
        } else {
            client.sendCommand("KEY_UP", "ctrl")
        }
    }

    fun toggleAlt() {
        val newState = !altHeldState.value
        altHeldState.value = newState
        if (newState) {
            client.sendCommand("KEY_DOWN", "alt")
        } else {
            client.sendCommand("KEY_UP", "alt")
        }
    }

    fun toggleShift() {
        val newState = !shiftHeldState.value
        shiftHeldState.value = newState
        if (newState) {
            client.sendCommand("KEY_DOWN", "shift")
        } else {
            client.sendCommand("KEY_UP", "shift")
        }
    }

    fun toggleWin() {
        val newState = !winHeldState.value
        winHeldState.value = newState
        if (newState) {
            client.sendCommand("KEY_DOWN", "win")
        } else {
            client.sendCommand("KEY_UP", "win")
        }
    }

    private fun resetModifiers() {
        if (ctrlHeldState.value) {
            client.sendCommand("KEY_UP", "ctrl")
            ctrlHeldState.value = false
        }
        if (altHeldState.value) {
            client.sendCommand("KEY_UP", "alt")
            altHeldState.value = false
        }
        if (shiftHeldState.value) {
            client.sendCommand("KEY_UP", "shift")
            shiftHeldState.value = false
        }
        if (winHeldState.value) {
            client.sendCommand("KEY_UP", "win")
            winHeldState.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Ensure socket is disconnected on ViewModel clear
        disconnectDevice()
    }
}

class RemoteControlViewModelFactory(
    private val application: Application,
    private val repository: ConnectionRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RemoteControlViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return RemoteControlViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
