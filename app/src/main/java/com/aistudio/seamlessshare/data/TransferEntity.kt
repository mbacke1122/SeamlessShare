package com.aistudio.seamlessshare.data.room

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transfers")
data class TransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val fileName: String,
    val fileSize: Long,
    val direction: String, // "SEND" or "RECEIVE"
    val peerName: String,
    val peerIp: String,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String, // "PENDING", "COMPLETED", "FAILED"
    val errorMessage: String? = null,
    val encryptionType: String = "AES-256-GCM / HybridRSA",
    val localPath: String? = null
)
