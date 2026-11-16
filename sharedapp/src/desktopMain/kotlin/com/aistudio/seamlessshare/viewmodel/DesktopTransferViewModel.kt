package com.aistudio.seamlessshare.viewmodel

import com.aistudio.seamlessshare.CryptoUtils
import com.aistudio.seamlessshare.DesktopTransferClient
import com.aistudio.seamlessshare.DesktopTransferServer
import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.ui.SharedTransferViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

class DesktopTransferViewModel : SharedTransferViewModel {

    private val scope = CoroutineScope(Dispatchers.IO)
    private val rsaKeyPair = CryptoUtils.generateRsaKeyPair()

    private val _activeTransfer = MutableStateFlow(ActiveTransferState())
    override val activeTransfer: StateFlow<ActiveTransferState> = _activeTransfer.asStateFlow()

    private val _multiTransferState = MutableStateFlow(MultiTransferState())
    override val multiTransferState: StateFlow<MultiTransferState> = _multiTransferState.asStateFlow()

    private val discoveryManager = com.aistudio.seamlessshare.network.DesktopDiscoveryManager()
    
    override val discoveredDevices: StateFlow<List<DiscoveryDevice>> = discoveryManager.discoveredDevices
    override val isDiscovering: StateFlow<Boolean> = discoveryManager.isDiscovering

    private val _directTargetIp = MutableStateFlow("")
    override val directTargetIp: StateFlow<String> = _directTargetIp.asStateFlow()

    private val _recentPeers = MutableStateFlow<List<DiscoveryDevice>>(emptyList())
    override val recentPeers: StateFlow<List<DiscoveryDevice>> = _recentPeers.asStateFlow()

    private val _transferHistory = MutableStateFlow<List<TransferEntity>>(emptyList())
    override val transferHistory: StateFlow<List<TransferEntity>> = _transferHistory.asStateFlow()

    private val _activeServerPort = MutableStateFlow(-1)
    override val activeServerPort: StateFlow<Int> = _activeServerPort.asStateFlow()

    private val _isWebPortalActive = MutableStateFlow(false)
    override val isWebPortalActive: StateFlow<Boolean> = _isWebPortalActive.asStateFlow()

    private val _webPortalPort = MutableStateFlow(8080)
    override val webPortalPort: StateFlow<Int> = _webPortalPort.asStateFlow()

    private val _webPortalPin = MutableStateFlow<String?>(null)
    override val webPortalPin: StateFlow<String?> = _webPortalPin.asStateFlow()

    private val _webPortalClients = MutableStateFlow<List<String>>(emptyList())
    override val webPortalClients: StateFlow<List<String>> = _webPortalClients.asStateFlow()

    private val _currentTheme = MutableStateFlow("System")
    override val currentTheme: StateFlow<String> = _currentTheme.asStateFlow()

    override val localDeviceName: String = discoveryManager.localDeviceName

    // ---- TCP Engine ----
    private val transferCallback = object : DesktopTransferServer.TransferCallback {
        override fun onHandshakeComplete(
            peerName: String,
            peerIp: String,
            verificationCode: String,
            onApprove: () -> Unit,
            onReject: () -> Unit
        ) {
            // Les deux côtés doivent valider le code : l'émetteur le confirme (confirmOutgoingCode),
            // le receveur accepte (approveIncomingTransfer).
            pendingApprove = onApprove
            pendingReject = onReject
            _activeTransfer.value = _activeTransfer.value.copy(
                peerName = peerName,
                peerIp = peerIp,
                verificationCode = verificationCode,
                status = if (_activeTransfer.value.direction == "SEND") "AWAITING_CODE_CONFIRMATION" else "AWAITING_APPROVAL"
            )
        }

        override fun onTransferStart(fileName: String, fileSize: Long, isText: Boolean) {
            _activeTransfer.value = _activeTransfer.value.copy(
                fileName = fileName,
                fileSize = fileSize,
                status = "TRANSFERRING",
                progress = 0f,
                bytesTransferred = 0
            )
        }

        override fun onProgress(bytesTransferred: Long, totalBytes: Long, speedMbps: Float, etaSeconds: Long) {
            val progress = if (totalBytes > 0) bytesTransferred.toFloat() / totalBytes else 0f
            _activeTransfer.value = _activeTransfer.value.copy(
                bytesTransferred = bytesTransferred,
                progress = progress,
                speedMbps = speedMbps,
                etaSeconds = etaSeconds,
                status = "TRANSFERRING"
            )
        }

        override fun onComplete(savedPath: String?) {
            val current = _activeTransfer.value
            val entity = TransferEntity(
                id = System.currentTimeMillis().toInt(),
                fileName = current.fileName,
                fileSize = current.fileSize,
                direction = current.direction,
                peerName = current.peerName,
                peerIp = current.peerIp,
                timestamp = System.currentTimeMillis(),
                status = "COMPLETED",
                localPath = savedPath
            )
            _transferHistory.value = listOf(entity) + _transferHistory.value
            _activeTransfer.value = current.copy(status = "COMPLETED", localSavedPath = savedPath, progress = 1f)
            loadFilesFromDisk()
        }

        override fun onError(error: String) {
            _activeTransfer.value = _activeTransfer.value.copy(
                status = "FAILED",
                errorMessage = error
            )
        }
    }

    private var pendingApprove: (() -> Unit)? = null
    private var pendingReject: (() -> Unit)? = null

    // Le serveur ne traite que des transferts entrants : on repart d'un état RECEIVE
    // avant de déléguer, sinon la direction par défaut ("SEND") masque Accepter/Refuser.
    private val incomingTransferCallback = object : DesktopTransferServer.TransferCallback by transferCallback {
        override fun onHandshakeComplete(
            peerName: String,
            peerIp: String,
            verificationCode: String,
            onApprove: () -> Unit,
            onReject: () -> Unit
        ) {
            _activeTransfer.value = ActiveTransferState(direction = "RECEIVE")
            transferCallback.onHandshakeComplete(peerName, peerIp, verificationCode, onApprove, onReject)
        }
    }

    private val server = DesktopTransferServer(rsaKeyPair, incomingTransferCallback)
    private var client: DesktopTransferClient? = null

    init {
        startReceiveServer()
        loadFilesFromDisk()
    }

    private fun loadFilesFromDisk() {
        scope.launch(Dispatchers.IO) {
            try {
                val downloadsDir = File(System.getProperty("user.home"), "Downloads/SeamlessShare")
                if (downloadsDir.exists()) {
                    val files = downloadsDir.listFiles()?.filter { it.isFile } ?: emptyList()
                    val entities = files.mapIndexed { idx, file ->
                        TransferEntity(
                            id = idx + 200000,
                            fileName = file.name,
                            fileSize = file.length(),
                            direction = "RECEIVE",
                            peerName = "Stockage local",
                            peerIp = "Direct",
                            timestamp = file.lastModified(),
                            status = "COMPLETED",
                            localPath = file.absolutePath
                        )
                    }
                    _transferHistory.value = entities
                }
            } catch (e: Exception) {
                println("[DesktopVM] Error loading files from disk: ${e.message}")
            }
        }
    }

    override fun startReceiveServer() {
        scope.launch {
            val port = server.start()
            if (port > 0) {
                _activeServerPort.value = port
                println("[DesktopVM] Server listening on port $port")
                discoveryManager.registerService(port)
            }
        }
    }

    override fun sendFile(targetIp: String, targetPort: Int, filePath: String) {
        scope.launch(Dispatchers.IO) {
            var finalFile = java.io.File(filePath)
            var isZipped = false
            
            if (finalFile.isDirectory) {
                // Zip the directory
                _activeTransfer.value = ActiveTransferState(
                    peerIp = targetIp,
                    status = "ZIPPING",
                    direction = "SEND"
                )
                
                try {
                    val tempZip = java.io.File.createTempFile(finalFile.name, ".zip")
                    tempZip.deleteOnExit()
                    zipDirectory(finalFile, tempZip)
                    finalFile = tempZip
                    isZipped = true
                } catch (e: Exception) {
                    println("[DesktopVM] Error zipping folder: ${e.message}")
                    _activeTransfer.value = ActiveTransferState(status = "FAILED", errorMessage = "Erreur de compression: ${e.message}")
                    return@launch
                }
            }

            _activeTransfer.value = ActiveTransferState(
                peerIp = targetIp,
                status = "CONNECTING",
                direction = "SEND"
            )
            
            client = DesktopTransferClient(rsaKeyPair, object : DesktopTransferServer.TransferCallback {
                // Delegate to the main transferCallback
                override fun onHandshakeComplete(p: String, ip: String, c: String, oA: () -> Unit, oR: () -> Unit) =
                    transferCallback.onHandshakeComplete(p, ip, c, oA, oR)
                override fun onTransferStart(n: String, s: Long, text: Boolean) =
                    transferCallback.onTransferStart(n, s, text)
                override fun onProgress(b: Long, t: Long, sp: Float, eta: Long) =
                    transferCallback.onProgress(b, t, sp, eta)
                override fun onComplete(p: String?) {
                    transferCallback.onComplete(p)
                    if (isZipped) {
                        try { finalFile.delete() } catch (_: Exception) {}
                    }
                }
                override fun onError(e: String) {
                    transferCallback.onError(e)
                    if (isZipped) {
                        try { finalFile.delete() } catch (_: Exception) {}
                    }
                }
            })
            
            client?.sendFile(targetIp, targetPort, finalFile.absolutePath)
        }
    }

    private fun zipDirectory(sourceDir: java.io.File, zipFile: java.io.File) {
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(zipFile)).use { zos ->
            sourceDir.walkTopDown().forEach { file ->
                if (file.isFile) {
                    val zipFileName = file.absolutePath.substring(sourceDir.absolutePath.length + 1).replace("\\", "/")
                    val entry = java.util.zip.ZipEntry(zipFileName)
                    zos.putNextEntry(entry)
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }

    override fun sendClipboardText(targetIp: String, targetPort: Int, text: String) {
        _activeTransfer.value = ActiveTransferState(
            peerIp = targetIp,
            status = "CONNECTING",
            direction = "SEND"
        )
        client = DesktopTransferClient(rsaKeyPair, transferCallback)
        scope.launch {
            client?.sendClipboardText(targetIp, targetPort, text)
        }
    }

    override fun setTheme(theme: String) { _currentTheme.value = theme }
    override fun toggleDiscovery() {
        if (isDiscovering.value) discoveryManager.stopDiscovery() else discoveryManager.startDiscovery()
    }
    override fun toggleWebPortal() { _isWebPortalActive.value = !_isWebPortalActive.value }
    override fun updateDirectIp(ip: String) { _directTargetIp.value = ip }
    override fun getWifiGatewayDevice(): DiscoveryDevice? = null

    override fun approveIncomingTransfer() {
        val approve = pendingApprove
        pendingApprove = null
        pendingReject = null
        // État mis à jour avant de débloquer le transfert, pour ne pas écraser sa progression.
        _activeTransfer.value = _activeTransfer.value.copy(status = "TRANSFERRING")
        approve?.invoke()
    }

    override fun confirmOutgoingCode() {
        val confirm = pendingApprove
        pendingApprove = null
        pendingReject = null
        _activeTransfer.value = _activeTransfer.value.copy(status = "AWAITING_REMOTE_APPROVAL")
        confirm?.invoke()
    }

    override fun cancelOutgoingTransfer() {
        pendingReject?.invoke()
        pendingApprove = null
        pendingReject = null
        _activeTransfer.value = ActiveTransferState()
    }

    override fun rejectIncomingTransfer() {
        pendingReject?.invoke()
        pendingApprove = null
        pendingReject = null
        _activeTransfer.value = ActiveTransferState()
    }

    override fun dismissActiveTransferState() { _activeTransfer.value = ActiveTransferState() }
    override fun dismissMultiTransfer() { _multiTransferState.value = MultiTransferState() }
    override fun clearAllHistory() { _transferHistory.value = emptyList() }
    override fun deleteHistoryItem(id: Int) {
        _transferHistory.value = _transferHistory.value.filter { it.id != id }
    }
}
