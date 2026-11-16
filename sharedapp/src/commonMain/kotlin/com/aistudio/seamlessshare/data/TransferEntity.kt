package com.aistudio.seamlessshare.data

data class TransferEntity(
    val id: Int = 0,
    val fileName: String,
    val fileSize: Long,
    val direction: String, // "SEND" or "RECEIVE"
    val peerName: String,
    val peerIp: String,
    val timestamp: Long,
    val status: String, // "COMPLETED", "FAILED", "CANCELLED"
    val errorMessage: String? = null,
    val encryptionType: String = "RSA-3072/AES-GCM-256",
    val localPath: String? = null
)
