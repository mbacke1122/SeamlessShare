package com.aistudio.seamlessshare.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.IBinder
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.seamlessshare.TransferClient
import com.aistudio.seamlessshare.TransferServer
import com.aistudio.seamlessshare.TransferService
import com.aistudio.seamlessshare.data.StorageUtils
import com.aistudio.seamlessshare.data.AndroidPortalStorage
import com.aistudio.seamlessshare.data.LOCAL_STORAGE_PEER
import com.aistudio.seamlessshare.network.ConnectionLink
import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.data.mergeHistory
import com.aistudio.seamlessshare.ui.formatSpeed
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.network.WebPortalServer
import com.aistudio.seamlessshare.ui.SharedTransferViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class TransferViewModel(private val app: Application) : AndroidViewModel(app), SharedTransferViewModel {
    private val _activeTransfer = MutableStateFlow(ActiveTransferState())
    override val activeTransfer: StateFlow<ActiveTransferState> = _activeTransfer.asStateFlow()

    private val _multiTransferState = MutableStateFlow(MultiTransferState())
    override val multiTransferState: StateFlow<MultiTransferState> = _multiTransferState.asStateFlow()

    private val discoveryManager = com.aistudio.seamlessshare.network.DiscoveryManager(app)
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

    private val _webPortalAccessPath = MutableStateFlow<String?>(null)
    override val webPortalAccessPath: StateFlow<String?> = _webPortalAccessPath.asStateFlow()

    private val _scannedTarget = MutableStateFlow<DiscoveryDevice?>(null)
    override val scannedTarget: StateFlow<DiscoveryDevice?> = _scannedTarget.asStateFlow()

    // Thème mémorisé entre deux lancements ; « System » suit le mode clair/sombre d'Android.
    private val themePrefs = app.getSharedPreferences("seamless_share", Context.MODE_PRIVATE)
    private val _currentTheme = MutableStateFlow(themePrefs.getString("theme", "System") ?: "System")
    override val currentTheme: StateFlow<String> = _currentTheme.asStateFlow()

    override val localDeviceName: String = discoveryManager.localDeviceName

    private var transferService: TransferService? = null
    private var pendingApprove: (() -> Unit)? = null
    private var pendingReject: (() -> Unit)? = null

    // Après une annulation, le transfert interrompu signale encore une erreur (socket fermé) :
    // elle ne doit pas réafficher la fenêtre que l'utilisateur vient de fermer.
    @Volatile private var cancelRequested = false

    private val transferCallback = object : TransferServer.TransferCallback {
        override fun onHandshakeComplete(
            peerName: String,
            peerIp: String,
            verificationCode: String,
            onApprove: () -> Unit,
            onReject: () -> Unit
        ) {
            if (cancelRequested) return
            val isSending = _activeTransfer.value.direction == "SEND"
            // Les deux côtés doivent valider le code : l'émetteur le confirme, le receveur accepte.
            pendingApprove = onApprove
            pendingReject = onReject
            _activeTransfer.value = _activeTransfer.value.copy(
                peerName = peerName,
                peerIp = peerIp,
                verificationCode = verificationCode,
                status = if (isSending) "AWAITING_CODE_CONFIRMATION" else "AWAITING_APPROVAL"
            )
            if (isSending) {
                transferService?.updateNotification("Confirmation requise", "Vérifiez le code avec $peerName")
            } else {
                transferService?.updateNotification("Approbation requise", "Transfert entrant de $peerName")
            }
        }

        override fun onTransferStart(fileName: String, fileSize: Long, isText: Boolean) {
            if (cancelRequested) return
            _activeTransfer.value = _activeTransfer.value.copy(
                fileName = fileName,
                fileSize = fileSize,
                status = "TRANSFERRING",
                progress = 0f,
                bytesTransferred = 0
            )
            transferService?.updateNotification("Transfert en cours", fileName, 0)
        }

        override fun onProgress(bytesTransferred: Long, totalBytes: Long, speedMbps: Float, etaSeconds: Long) {
            if (cancelRequested) return
            val progress = if (totalBytes > 0) bytesTransferred.toFloat() / totalBytes else 0f
            _activeTransfer.value = _activeTransfer.value.copy(
                bytesTransferred = bytesTransferred,
                progress = progress,
                speedMbps = speedMbps,
                etaSeconds = etaSeconds,
                status = "TRANSFERRING"
            )
            transferService?.updateNotification("Transfert en cours", "${(progress * 100).toInt()} % · ${formatSpeed(speedMbps)}", (progress * 100).toInt())
        }

        override fun onComplete(savedPath: String?) {
            if (cancelRequested) { cancelRequested = false; return }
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
            transferService?.updateNotification("Transfert terminé", current.fileName, 100)
            loadFilesFromDisk()
        }

        override fun onError(error: String) {
            if (cancelRequested) { cancelRequested = false; return }
            _activeTransfer.value = _activeTransfer.value.copy(
                status = "FAILED",
                errorMessage = error
            )
            transferService?.updateNotification("Échec du transfert", error)
        }
    }

    // Le serveur ne traite que des transferts entrants : on repart d'un état RECEIVE
    // avant de déléguer, sinon la direction par défaut ("SEND") masque Accepter/Refuser.
    private val incomingTransferCallback = object : TransferServer.TransferCallback by transferCallback {
        override fun onHandshakeComplete(
            peerName: String,
            peerIp: String,
            verificationCode: String,
            onApprove: () -> Unit,
            onReject: () -> Unit
        ) {
            cancelRequested = false
            _activeTransfer.value = ActiveTransferState(direction = "RECEIVE")
            transferCallback.onHandshakeComplete(peerName, peerIp, verificationCode, onApprove, onReject)
        }
    }

    private var webPortalServer: WebPortalServer? = null

    private val portalCallback = object : WebPortalServer.PortalCallback {
        override fun onUploadStart(fileName: String, fileSize: Long) {
            _activeTransfer.value = ActiveTransferState(
                fileName = fileName,
                fileSize = fileSize,
                status = "TRANSFERRING",
                direction = "RECEIVE",
                peerName = "Portail Web"
            )
        }

        override fun onUploadProgress(bytesTransferred: Long, totalBytes: Long) {
            val progress = if (totalBytes > 0) bytesTransferred.toFloat() / totalBytes else 0f
            _activeTransfer.value = _activeTransfer.value.copy(
                bytesTransferred = bytesTransferred,
                progress = progress,
                status = "TRANSFERRING"
            )
        }

        override fun onUploadComplete(fileName: String, savedPath: String) {
            val entity = TransferEntity(
                id = System.currentTimeMillis().toInt(),
                fileName = fileName,
                fileSize = _activeTransfer.value.fileSize,
                direction = "RECEIVE",
                peerName = "Portail Web",
                peerIp = "Browser",
                timestamp = System.currentTimeMillis(),
                status = "COMPLETED",
                localPath = savedPath
            )
            _transferHistory.value = listOf(entity) + _transferHistory.value
            _activeTransfer.value = _activeTransfer.value.copy(status = "COMPLETED", localSavedPath = savedPath, progress = 1f)
            loadFilesFromDisk()
        }

        override fun onUploadError(error: String) {
            _activeTransfer.value = _activeTransfer.value.copy(
                status = "FAILED",
                errorMessage = error
            )
        }

        override fun onClientsUpdated(clients: List<String>) {
            _webPortalClients.value = clients
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as TransferService.LocalBinder
            transferService = binder.getService()
            
            // Start server if not already started
            viewModelScope.launch {
                val port = transferService?.startServer(incomingTransferCallback) ?: -1
                if (port > 0) {
                    _activeServerPort.value = port
                    discoveryManager.registerService(port)
                }
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            transferService = null
        }
    }

    init {
        val intent = Intent(app, TransferService::class.java)
        app.startService(intent)
        app.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        loadFilesFromDisk()
    }

    private fun loadFilesFromDisk() {
        viewModelScope.launch {
            try {
                val files = StorageUtils.getAllPublicFiles()
                val entities = files.mapIndexed { idx, file ->
                    TransferEntity(
                        id = idx + 100000,
                        fileName = file.name,
                        fileSize = file.length(),
                        direction = "RECEIVE",
                        peerName = LOCAL_STORAGE_PEER,
                        peerIp = "Direct",
                        timestamp = file.lastModified(),
                        status = "COMPLETED",
                        localPath = file.absolutePath
                    )
                }
                _transferHistory.value = mergeHistory(_transferHistory.value, entities)
            } catch (e: Exception) {
                Log.e("TransferViewModel", "Error loading files from disk: ${e.message}")
            }
        }
    }

    override fun startReceiveServer() {
        // Automatically handled by Service binding
    }

    override fun sendFile(targetIp: String, targetPort: Int, filePath: String) {
        cancelRequested = false
        _activeTransfer.value = ActiveTransferState(
            peerIp = targetIp,
            status = "CONNECTING",
            direction = "SEND"
        )
        // Note: For Android, filePath from UI is typically a String representing a Content Uri.
        // We parse it back to Uri.
        transferService?.sendFile(targetIp, targetPort, filePath, transferCallback)
    }

    override fun sendClipboardText(targetIp: String, targetPort: Int, text: String) {
        cancelRequested = false
        _activeTransfer.value = ActiveTransferState(
            peerIp = targetIp,
            status = "CONNECTING",
            direction = "SEND"
        )
        transferService?.sendClipboardText(targetIp, targetPort, text, transferCallback)
    }

    override fun setTheme(theme: String) {
        _currentTheme.value = theme
        themePrefs.edit().putString("theme", theme).apply()
    }

    private var discoveryTimeout: kotlinx.coroutines.Job? = null

    override fun toggleDiscovery() {
        discoveryTimeout?.cancel()
        if (isDiscovering.value) {
            discoveryManager.stopDiscovery()
        } else {
            discoveryManager.startDiscovery()
            discoveryTimeout = viewModelScope.launch {
                delay(30000)
                if (isDiscovering.value) {
                    discoveryManager.stopDiscovery()
                }
            }
        }
    }

    /** Recherche sans limite de durée tant que l'écran Envoyer est affiché (le radar). */
    override fun setContinuousDiscovery(enabled: Boolean) {
        discoveryTimeout?.cancel()
        if (enabled) {
            if (!isDiscovering.value) discoveryManager.startDiscovery()
        } else if (isDiscovering.value) {
            discoveryManager.stopDiscovery()
        }
    }

    override fun toggleWebPortal() {
        if (_isWebPortalActive.value) {
            webPortalServer?.stop()
            webPortalServer = null
            _webPortalPin.value = null
            _webPortalAccessPath.value = null
            _webPortalClients.value = emptyList()
            _isWebPortalActive.value = false
        } else {
            val server = WebPortalServer(AndroidPortalStorage(app), localDeviceName, portalCallback)
            val port = server.start(8080)
            if (port > 0) {
                webPortalServer = server
                _webPortalPort.value = port
                _webPortalPin.value = server.getPortalPin()
                _webPortalAccessPath.value = server.getAccessPath()
                _isWebPortalActive.value = true
            } else {
                _isWebPortalActive.value = false
            }
        }
    }
    override fun updateDirectIp(ip: String) { _directTargetIp.value = ip }

    override fun openConnectionLink(text: String): Boolean {
        val target = ConnectionLink.parse(text) ?: return false
        _scannedTarget.value = target
        return true
    }

    override fun clearScannedTarget() { _scannedTarget.value = null }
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

    override fun cancelActiveTransfer() {
        cancelRequested = true
        transferService?.cancelActiveTransfers()
        pendingApprove = null
        pendingReject = null
        _activeTransfer.value = ActiveTransferState()
        transferService?.updateNotification("Transfert annulé", "Seamless Share est prêt")
    }

    override fun dismissActiveTransferState() { _activeTransfer.value = ActiveTransferState() }
    override fun dismissMultiTransfer() { _multiTransferState.value = MultiTransferState() }
    override fun clearAllHistory() { _transferHistory.value = emptyList() }
    override fun deleteHistoryItem(id: Int) {
        _transferHistory.value = _transferHistory.value.filter { it.id != id }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            webPortalServer?.stop()
        } catch (_: Exception) {}
        discoveryManager.stopDiscovery()
        discoveryManager.unregisterService()
        try {
            app.unbindService(serviceConnection)
        } catch (_: Exception) {}
    }
}
