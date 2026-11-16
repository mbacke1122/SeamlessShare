package com.aistudio.seamlessshare

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.aistudio.seamlessshare.shared.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TransferService : Service() {

    private val binder = LocalBinder()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private var wakeLock: PowerManager.WakeLock? = null
    
    private val rsaKeyPair = CryptoUtils.generateRsaKeyPair()
    var server: TransferServer? = null
        private set
    var client: TransferClient? = null
        private set

    inner class LocalBinder : Binder() {
        fun getService(): TransferService = this@TransferService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1, buildNotification("Transfert en attente", "Seamless Share est prêt").build())
        
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SeamlessShare::TransferWakeLock")
        wakeLock?.acquire(24 * 60 * 60 * 1000L) // Acquired up to 24h
    }

    override fun onDestroy() {
        super.onDestroy()
        server?.stop()
        client?.cancel()
        scope.cancel()
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
    }

    suspend fun startServer(callback: TransferServer.TransferCallback): Int {
        // Le service survit à l'Activity : à la réouverture, un nouveau ViewModel se lie
        // avec un nouveau callback. On remplace donc le serveur au lieu de renvoyer -1,
        // sinon la réception reste branchée sur l'ancien ViewModel.
        server?.stop()
        val newServer = TransferServer(this, rsaKeyPair, callback)
        server = newServer
        return newServer.start()
    }

    @Volatile private var sendCancelled = false

    /** Interrompt l'envoi et la réception en cours ; les deux côtés gèrent la fermeture du socket. */
    fun cancelActiveTransfers() {
        sendCancelled = true
        client?.cancel()
        server?.cancelActiveConnection()
    }

    fun sendFile(targetIp: String, targetPort: Int, fileUriStr: String, callback: TransferServer.TransferCallback) {
        sendCancelled = false
        client = TransferClient(this, rsaKeyPair, callback)
        scope.launch {
            var tempZipFile: java.io.File? = null
            try {
                val uri = android.net.Uri.parse(fileUriStr)
                var fileName = "unknown_file"
                var fileSize = 0L
                var finalUri = uri

                // fromTreeUri lève une exception sur une URI de fichier simple :
                // on ne l'appelle que pour une vraie URI de dossier.
                val treeFile = if (android.provider.DocumentsContract.isTreeUri(uri)) {
                    androidx.documentfile.provider.DocumentFile.fromTreeUri(this@TransferService, uri)
                } else null

                if (treeFile != null && treeFile.isDirectory) {
                    fileName = (treeFile.name ?: "dossier") + ".zip"
                    // Update status for zipping (using callback internally)
                    tempZipFile = java.io.File.createTempFile("seamless_zip_", ".zip", cacheDir)
                    zipDocumentTree(treeFile, tempZipFile)
                    finalUri = androidx.core.content.FileProvider.getUriForFile(this@TransferService, "com.aistudio.seamlessshare.fileprovider", tempZipFile)
                    fileSize = tempZipFile.length()
                } else {
                    val cursor = contentResolver.query(uri, null, null, null, null)
                    cursor?.use {
                        if (it.moveToFirst()) {
                            val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            val sizeIndex = it.getColumnIndex(android.provider.OpenableColumns.SIZE)
                            if (nameIndex != -1) fileName = it.getString(nameIndex) ?: fileName
                            if (sizeIndex != -1) fileSize = it.getLong(sizeIndex)
                        }
                    }
                }

                // Annulé pendant la compression d'un dossier : on n'ouvre même pas la connexion.
                if (sendCancelled) return@launch
                // sendFile ne rend la main qu'une fois le transfert terminé (ou en échec)
                client?.sendFile(targetIp, targetPort, finalUri, fileName, fileSize)
            } catch (e: Exception) {
                callback.onError("Erreur lecture/compression: ${e.message}")
            } finally {
                tempZipFile?.delete()
            }
        }
    }

    private fun zipDocumentTree(sourceTree: androidx.documentfile.provider.DocumentFile, zipFile: java.io.File) {
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(zipFile)).use { zos ->
            fun walk(dir: androidx.documentfile.provider.DocumentFile, pathPrefix: String) {
                for (file in dir.listFiles()) {
                    if (file.isDirectory) {
                        walk(file, pathPrefix + file.name + "/")
                    } else if (file.isFile) {
                        val entry = java.util.zip.ZipEntry(pathPrefix + file.name)
                        zos.putNextEntry(entry)
                        contentResolver.openInputStream(file.uri)?.use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
            walk(sourceTree, "")
        }
    }

    fun sendClipboardText(targetIp: String, targetPort: Int, text: String, callback: TransferServer.TransferCallback) {
        sendCancelled = false
        // Android client for clipboard
        client = TransferClient(this, rsaKeyPair, callback)
        scope.launch {
            client?.sendClipboardText(targetIp, targetPort, text)
        }
    }

    fun updateNotification(title: String, text: String, progress: Int? = null) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val builder = buildNotification(title, text)
        if (progress != null) {
            builder.setProgress(100, progress, false)
        } else {
            builder.setProgress(0, 0, false)
        }
        notificationManager.notify(1, builder.build())
    }

    private fun buildNotification(title: String, text: String): NotificationCompat.Builder {
        return NotificationCompat.Builder(this, "SEAMLESS_SHARE_CHANNEL")
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setPriority(NotificationCompat.PRIORITY_LOW)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                "SEAMLESS_SHARE_CHANNEL",
                "Transfert Seamless Share",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }
}
