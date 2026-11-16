package com.aistudio.seamlessshare.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM known_devices ORDER BY lastSeen DESC")
    fun getAllDevices(): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM known_devices WHERE deviceId = :deviceId")
    suspend fun getDeviceById(deviceId: String): DeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateDevice(device: DeviceEntity)

    @Query("UPDATE known_devices SET customName = :customName WHERE deviceId = :deviceId")
    suspend fun updateCustomName(deviceId: String, customName: String?)

    @Query("UPDATE known_devices SET isRemembered = :remembered WHERE deviceId = :deviceId")
    suspend fun updateRemembered(deviceId: String, remembered: Boolean)

    @Query("DELETE FROM known_devices WHERE deviceId = :deviceId")
    suspend fun deleteDevice(deviceId: String)
}
