package com.aistudio.seamlessshare.ui

import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import com.aistudio.seamlessshare.viewmodel.MultiTransferState
import kotlinx.coroutines.flow.StateFlow

interface SharedTransferViewModel {
    val activeTransfer: StateFlow<ActiveTransferState>
    val multiTransferState: StateFlow<MultiTransferState>
    val discoveredDevices: StateFlow<List<DiscoveryDevice>>
    val isDiscovering: StateFlow<Boolean>
    val directTargetIp: StateFlow<String>
    val recentPeers: StateFlow<List<DiscoveryDevice>>
    val transferHistory: StateFlow<List<TransferEntity>>
    val activeServerPort: StateFlow<Int>
    val isWebPortalActive: StateFlow<Boolean>
    val webPortalPort: StateFlow<Int>
    val webPortalPin: StateFlow<String?>
    val webPortalClients: StateFlow<List<String>>
    /** Chemin du lien d'accès direct au portail (pour son QR code), null si le portail est arrêté. */
    val webPortalAccessPath: StateFlow<String?>
    /** Destinataire issu d'un QR code ou d'un lien de connexion, en attente du choix du fichier. */
    val scannedTarget: StateFlow<DiscoveryDevice?>
    val currentTheme: StateFlow<String>
    val localDeviceName: String

    fun setTheme(theme: String)
    fun toggleDiscovery()
    /** Recherche continue tant que le radar est visible (la recherche du desktop l'est toujours). */
    fun setContinuousDiscovery(enabled: Boolean) {}
    fun toggleWebPortal()
    fun updateDirectIp(ip: String)
    fun getWifiGatewayDevice(): DiscoveryDevice?
    fun approveIncomingTransfer()
    fun rejectIncomingTransfer()
    /** Côté émetteur : l'utilisateur confirme que le code affiché est le même sur l'autre appareil. */
    fun confirmOutgoingCode()
    /** Côté émetteur : l'utilisateur annule l'envoi avant qu'il ne parte. */
    fun cancelOutgoingTransfer()
    /** Interrompt le transfert en cours (envoi ou réception) ; le fichier partiel est supprimé. */
    fun cancelActiveTransfer()
    fun dismissActiveTransferState()
    fun dismissMultiTransfer()
    /** Ouvre un lien de connexion (QR code scanné) ; false s'il n'est pas valide. */
    fun openConnectionLink(text: String): Boolean
    fun clearScannedTarget()
    fun clearAllHistory()
    fun deleteHistoryItem(id: Int)

    // Network actions (implemented on each platform)
    fun sendFile(targetIp: String, targetPort: Int, filePath: String) {}
    fun sendClipboardText(targetIp: String, targetPort: Int, text: String) {}
    fun startReceiveServer() {}
}
