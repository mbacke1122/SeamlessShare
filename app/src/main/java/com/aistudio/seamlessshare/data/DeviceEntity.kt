package com.aistudio.seamlessshare.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "known_devices")
data class DeviceEntity(
    @PrimaryKey val deviceId: String, // Can be a persistent unique ID if available, or just name
    val name: String,
    val customName: String? = null,
    val lastIp: String,
    val lastSeen: Long = System.currentTimeMillis(),
    val isRemembered: Boolean = false,
    val trustLevel: Int = 0 // 0: Normal, 1: Trusted (Auto-connect)
)
