package com.aistudio.seamlessshare.viewmodel

import com.aistudio.seamlessshare.CryptoUtils
import com.aistudio.seamlessshare.DesktopTransferClient
import com.aistudio.seamlessshare.DesktopTransferServer
import com.aistudio.seamlessshare.data.LOCAL_STORAGE_PEER
import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.data.mergeHistory
import com.aistudio.seamlessshare.network.ConnectionLink
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.ui.SharedTransferViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.prefs.Preferences
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Nom affiché pour les fichiers reçus par le portail web. */
const val PORTAL_PEER = "Portail web"

class DesktopTransferViewModel : SharedTransferViewModel {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rsaKeyPair = CryptoUtils.generateRsaKeyPair()
    private val prefs: Preferences = Preferences.userRoot().node("com/aistudio/seamlessshare")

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

    // ---- Portail web : page ouverte dans le navigateur d'appareils sans l'application ----
    private val _isWebPortalActive = MutableStateFlow(false)
    override val isWebPortalActive: StateFlow<Boolean> = _isWebPortalActive.asStateFlow()

    private val _webPortalPort = MutableStateFlow(0)
    override val webPortalPort: StateFlow<Int> = _webPortalPort.asStateFlow()

    private val _webPortalPin = MutableStateFlow<String?>(null)
    override val webPortalPin: StateFlow<String?> = _webPortalPin.asStateFlow()

    private val _webPortalClients = MutableStateFlow<List<String>>(emptyList())
    override val webPortalClients: StateFlow<List<String>> = _webPortalClients.asStateFlow()

    private val _webPortalAccessPath = MutableStateFlow<String?>(null)
    override val webPortalAccessPath: StateFlow<String?> = _webPortalAccessPath.asStateFlow()

    private val _webPortalError = MutableStateFlow<String?>(null)
    /** Raison de l'échec du dernier démarrage du portail, ou null. */
    val webPortalError: StateFlow<String?> = _webPortalError.asStateFlow()

    private val _sharedFiles = MutableStateFlow<List<File>>(emptyList())
    /** Fichiers proposés au téléchargement sur le portail (un seul par nom). */
    val sharedFiles: StateFlow<List<File>> = _sharedFiles.asStateFlow()

    /** Fichier en cours de réception depuis un navigateur. */
    data class PortalUpload(val fileName: String, val bytes: Long, val total: Long)
    private val _portalUpload = MutableStateFlow<PortalUpload?>(null)
    val portalUpload: StateFlow<PortalUpload?> = _portalUpload.asStateFlow()

    private var webPortalServer: com.aistudio.seamlessshare.network.WebPortalServer? = null

    private val portalStorage = object : com.aistudio.seamlessshare.network.PortalStorage {
        // Seuls les fichiers que l'utilisateur a choisi de partager sont visibles.
        override fun listFiles(): List<File> = _sharedFiles.value.filter { it.isFile }
        override fun findFile(name: String): File? = _sharedFiles.value.firstOrNull { it.name == name && it.isFile }
        override fun outputDirFor(fileName: String): File = receiveDirectory.apply { mkdirs() }
    }

    private val portalCallback = object : com.aistudio.seamlessshare.network.WebPortalServer.PortalCallback {
        override fun onUploadStart(fileName: String, fileSize: Long) {
            _portalUpload.value = PortalUpload(fileName, 0, fileSize)
        }

        override fun onUploadProgress(bytesTransferred: Long, totalBytes: Long) {
            _portalUpload.value = _portalUpload.value?.copy(bytes = bytesTransferred, total = totalBytes)
        }

        override fun onUploadComplete(fileName: String, savedPath: String) {
            _portalUpload.value = null
            val entity = TransferEntity(
                id = System.currentTimeMillis().toInt(),
                fileName = fileName,
                fileSize = File(savedPath).length(),
                direction = "RECEIVE",
                peerName = PORTAL_PEER,
                peerIp = "Navigateur",
                timestamp = System.currentTimeMillis(),
                status = "COMPLETED",
                localPath = savedPath
            )
            _transferHistory.value = listOf(entity) + _transferHistory.value
            _lastPortalReception.value = entity
        }

        override fun onUploadError(error: String) {
            _portalUpload.value = null
        }

        override fun onClientsUpdated(clients: List<String>) {
            _webPortalClients.value = clients
        }
    }

    private val _lastPortalReception = MutableStateFlow<TransferEntity?>(null)
    /** Dernier fichier reçu par le portail (pour la notification). */
    val lastPortalReception: StateFlow<TransferEntity?> = _lastPortalReception.asStateFlow()

    // Le desktop n'a pas de caméra : il affiche les QR codes, il ne les lit pas.
    private val _scannedTarget = MutableStateFlow<DiscoveryDevice?>(null)
    override val scannedTarget: StateFlow<DiscoveryDevice?> = _scannedTarget.asStateFlow()

    // Thème mémorisé entre deux lancements ; « System » suit le mode clair/sombre de Windows.
    private val _currentTheme = MutableStateFlow(prefs.get("theme", "System"))
    override val currentTheme: StateFlow<String> = _currentTheme.asStateFlow()

    override val localDeviceName: String = discoveryManager.localDeviceName

    /** Dossier où sont enregistrés les fichiers reçus. */
    val receiveDirectory: File
        get() = File(System.getProperty("user.home"), "Downloads/SeamlessShare")

    // Après une annulation, le transfert interrompu signale encore une erreur (socket fermé) :
    // elle ne doit pas réafficher l'état que l'utilisateur vient de fermer.
    @Volatile private var cancelRequested = false

    // ---- TCP Engine ----
    private val transferCallback = object : DesktopTransferServer.TransferCallback {
        override fun onHandshakeComplete(
            peerName: String,
            peerIp: String,
            verificationCode: String,
            onApprove: () -> Unit,
            onReject: () -> Unit
        ) {
            if (cancelRequested) return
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
            if (cancelRequested) return
            _activeTransfer.value = _activeTransfer.value.copy(
                fileName = fileName,
                fileSize = fileSize,
                status = "TRANSFERRING",
                progress = 0f,
                bytesTransferred = 0
            )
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
            loadFilesFromDisk()
        }

        override fun onError(error: String) {
            if (cancelRequested) { cancelRequested = false; return }
            _activeTransfer.value = _activeTransfer.value.copy(
                status = "FAILED",
                errorMessage = error
            )
        }
    }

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
            cancelRequested = false
            _activeTransfer.value = ActiveTransferState(direction = "RECEIVE")
            transferCallback.onHandshakeComplete(peerName, peerIp, verificationCode, onApprove, onReject)
        }
    }

    private var pendingApprove: (() -> Unit)? = null
    private var pendingReject: (() -> Unit)? = null

    private val server = DesktopTransferServer(rsaKeyPair, incomingTransferCallback)
    @Volatile private var client: DesktopTransferClient? = null

    init {
        startReceiveServer()
        loadFilesFromDisk()
    }

    private fun loadFilesFromDisk() {
        scope.launch {
            try {
                val files = receiveDirectory.listFiles()?.filter { it.isFile } ?: emptyList()
                val entities = files.mapIndexed { idx, file ->
                    TransferEntity(
                        id = idx + 200000,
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
                // La recherche tourne en continu : la liste des appareils est toujours à jour.
                discoveryManager.startDiscovery()
            }
        }
    }

    override fun sendFile(targetIp: String, targetPort: Int, filePath: String) {
        sendFiles(targetIp, targetPort, listOf(filePath))
    }

    /**
     * Envoie un ou plusieurs éléments. Un dossier, ou plusieurs éléments à la fois, partent dans
     * une seule archive .zip : le destinataire n'a ainsi qu'une demande à accepter.
     */
    fun sendFiles(targetIp: String, targetPort: Int, paths: List<String>) {
        if (paths.isEmpty()) return
        cancelRequested = false
        scope.launch {
            val sources = paths.map(::File).filter { it.exists() }
            if (sources.isEmpty()) {
                _activeTransfer.value = ActiveTransferState(status = "FAILED", direction = "SEND", errorMessage = "Fichier introuvable.")
                return@launch
            }

            var finalFile = sources.first()
            var tempZip: File? = null
            if (sources.size > 1 || finalFile.isDirectory) {
                _activeTransfer.value = ActiveTransferState(peerIp = targetIp, status = "ZIPPING", direction = "SEND")
                try {
                    val archiveName = if (sources.size == 1) finalFile.name else "${sources.size} éléments"
                    val dir = File(System.getProperty("java.io.tmpdir"), "seamlessshare-${System.nanoTime()}").apply { mkdirs() }
                    tempZip = File(dir, "$archiveName.zip")
                    zipSources(sources, tempZip)
                    finalFile = tempZip
                } catch (e: Exception) {
                    println("[DesktopVM] Error zipping: ${e.message}")
                    tempZip?.parentFile?.deleteRecursively()
                    _activeTransfer.value = ActiveTransferState(status = "FAILED", direction = "SEND", errorMessage = "Erreur de compression : ${e.message}")
                    return@launch
                }
                // Annulé pendant la compression : on n'ouvre même pas la connexion.
                if (cancelRequested) {
                    cancelRequested = false
                    tempZip.parentFile?.deleteRecursively()
                    return@launch
                }
            }

            _activeTransfer.value = ActiveTransferState(peerIp = targetIp, status = "CONNECTING", direction = "SEND")
            val newClient = DesktopTransferClient(rsaKeyPair, transferCallback)
            client = newClient
            try {
                // sendFile ne rend la main qu'une fois le transfert terminé ou en échec.
                newClient.sendFile(targetIp, targetPort, finalFile.absolutePath)
            } finally {
                tempZip?.parentFile?.deleteRecursively()
            }
        }
    }

    private fun zipSources(sources: List<File>, zipFile: File) {
        val usedNames = mutableSetOf<String>()
        fun uniqueName(name: String): String {
            if (usedNames.add(name)) return name
            var i = 1
            while (!usedNames.add("$name ($i)")) i++
            return "$name ($i)"
        }
        ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
            for (source in sources) {
                // Un dossier envoyé seul est mis à plat ; sinon chaque élément garde son nom.
                val rootName = if (sources.size == 1 && source.isDirectory) "" else uniqueName(source.name)
                source.walkTopDown().filter { it.isFile }.forEach { file ->
                    val relative = file.relativeTo(source).invariantSeparatorsPath
                    val entryName = when {
                        rootName.isEmpty() -> relative
                        source.isFile -> rootName
                        else -> "$rootName/$relative"
                    }
                    zos.putNextEntry(ZipEntry(entryName))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }

    override fun sendClipboardText(targetIp: String, targetPort: Int, text: String) {
        cancelRequested = false
        _activeTransfer.value = ActiveTransferState(
            peerIp = targetIp,
            status = "CONNECTING",
            direction = "SEND"
        )
        val newClient = DesktopTransferClient(rsaKeyPair, transferCallback)
        client = newClient
        scope.launch {
            newClient.sendClipboardText(targetIp, targetPort, text)
        }
    }

    override fun setTheme(theme: String) {
        _currentTheme.value = theme
        try { prefs.put("theme", theme) } catch (_: Exception) {}
    }

    override fun toggleDiscovery() {
        if (isDiscovering.value) discoveryManager.stopDiscovery() else discoveryManager.startDiscovery()
    }

    /** Vide la liste et relance la recherche des appareils. */
    fun refreshDiscovery() = discoveryManager.restartDiscovery()

    override fun toggleWebPortal() {
        if (_isWebPortalActive.value) stopWebPortal() else startWebPortal()
    }

    private fun startWebPortal() {
        val server = com.aistudio.seamlessshare.network.WebPortalServer(portalStorage, localDeviceName, portalCallback)
        val port = server.start(8080)
        if (port > 0) {
            webPortalServer = server
            _webPortalError.value = null
            _webPortalPort.value = port
            _webPortalPin.value = server.getPortalPin()
            _webPortalAccessPath.value = server.getAccessPath()
            _webPortalClients.value = emptyList()
            _isWebPortalActive.value = true
        } else {
            _webPortalError.value = "Impossible d'ouvrir le portail : aucun port disponible."
        }
    }

    private fun stopWebPortal() {
        webPortalServer?.stop()
        webPortalServer = null
        _isWebPortalActive.value = false
        _webPortalPin.value = null
        _webPortalAccessPath.value = null
        _webPortalClients.value = emptyList()
        _portalUpload.value = null
    }

    /**
     * Ajoute des fichiers au portail. Les dossiers sont ignorés (renvoie leur nombre) ; un
     * fichier portant le même nom qu'un fichier déjà partagé le remplace, pour que le lien de
     * téléchargement reste sans ambiguïté.
     */
    fun addSharedFiles(paths: List<String>): Int {
        val files = paths.map(::File)
        val (regular, ignored) = files.partition { it.isFile }
        val byName = LinkedHashMap<String, File>()
        (_sharedFiles.value + regular).forEach { byName[it.name] = it.absoluteFile }
        _sharedFiles.value = byName.values.toList()
        return ignored.size
    }

    fun removeSharedFile(file: File) {
        _sharedFiles.value = _sharedFiles.value.filter { it != file }
    }

    override fun openConnectionLink(text: String): Boolean {
        val target = ConnectionLink.parse(text) ?: return false
        _scannedTarget.value = target
        return true
    }

    override fun clearScannedTarget() { _scannedTarget.value = null }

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

    override fun cancelActiveTransfer() {
        cancelRequested = true
        client?.cancel()
        server.cancelActiveConnection()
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

    /** Arrête proprement le serveur et l'annonce sur le réseau (à la fermeture de l'application). */
    fun close() {
        stopWebPortal()
        try { client?.cancel() } catch (_: Exception) {}
        server.stop()
        discoveryManager.close()
        scope.cancel()
    }
}
