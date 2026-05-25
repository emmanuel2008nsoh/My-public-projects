package com.example.data

import kotlinx.coroutines.flow.Flow

class ConnectionRepository(private val connectionDao: ConnectionDao) {
    val allDevices: Flow<List<ConnectionDevice>> = connectionDao.getAllDevices()

    suspend fun insert(device: ConnectionDevice) {
        connectionDao.insertDevice(device)
    }

    suspend fun delete(device: ConnectionDevice) {
        connectionDao.deleteDevice(device)
    }

    suspend fun deleteById(id: Int) {
        connectionDao.deleteDeviceById(id)
    }
}
