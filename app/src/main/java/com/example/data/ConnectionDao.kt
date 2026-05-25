package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConnectionDao {
    @Query("SELECT * FROM connection_devices ORDER BY lastConnected DESC")
    fun getAllDevices(): Flow<List<ConnectionDevice>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevice(device: ConnectionDevice)

    @Delete
    suspend fun deleteDevice(device: ConnectionDevice)

    @Query("DELETE FROM connection_devices WHERE id = :id")
    suspend fun deleteDeviceById(id: Int)
}
