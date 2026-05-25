package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "connection_devices")
data class ConnectionDevice(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val ipAddress: String,
    val port: Int = 8080,
    val lastConnected: Long = System.currentTimeMillis()
)
