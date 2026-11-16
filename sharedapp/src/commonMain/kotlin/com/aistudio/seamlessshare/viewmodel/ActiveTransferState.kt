package com.aistudio.seamlessshare.viewmodel

data class ActiveTransferState(
    val peerName: String = "",
    val peerIp: String = "",
    val fileName: String = "",
    val fileSize: Long = 0,
    val bytesTransferred: Long = 0,
    val direction: String = "SEND",
    val status: String = "IDLE", // IDLE, CONNECTING, HANDSHAKE, AWAITING_APPROVAL, TRANSFERRING, COMPLETED, FAILED
    val progress: Float = 0f,
    val speedMbps: Float = 0f,
    val etaSeconds: Long = 0L,
    val verificationCode: String? = null,
    val errorMessage: String? = null,
    val localSavedPath: String? = null
)

data class IndividualMultiTransfer(
    val peerName: String,
    val peerIp: String,
    val progress: Float,
    val status: String,
    val errorMessage: String? = null,
    val verificationCode: String? = null
)

data class MultiTransferState(
    val fileName: String = "",
    val fileSize: Long = 0,
    val isActive: Boolean = false,
    val transfers: Map<String, IndividualMultiTransfer> = emptyMap()
)
