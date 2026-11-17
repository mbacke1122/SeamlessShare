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

    companion object {
        private const val CHANNEL_ID = "SEAMLESS_SHARE_CHANNEL"
        private const val ACTION_CANCEL = "com.aistudio.seamlessshare.CANCEL_TRANSFER"
    }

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

    /**
     * Notification du service. Pendant un transfert : barre de progression, bouton « Annuler »
     * et, sur Android 16 et plus, le style de progression du système (barre verte, mise en avant).
     */
    fun updateNotification(title: String, text: String, progress: Int? = null) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val inProgress = progress != null && progress < 100
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && progress != null) {
            buildProgressStyleNotification(title, text, progress, inProgress)
        } else {
            buildNotification(title, text).apply {
                if (progress != null) setProgress(100, progress, false) else setProgress(0, 0, false)
                setOngoing(inProgress)
                if (inProgress) addAction(0, "Annuler", cancelIntent())
            }.build()
        }
        notificationManager.notify(1, notification)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun buildProgressStyleNotification(title: String, text: String, progress: Int, inProgress: Boolean): android.app.Notification {
        val green = 0xFF34E39A.toInt()
        val style = android.app.Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgressSegments(listOf(android.app.Notification.ProgressStyle.Segment(100).setColor(green)))
            .setProgress(progress.coerceIn(0, 100))
        return android.app.Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(style)
            .setOngoing(inProgress)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .apply {
                if (inProgress) addAction(android.app.Notification.Action.Builder(null, "Annuler", cancelIntent()).build())
            }
            .build()
    }

    private fun buildNotification(title: String, text: String): NotificationCompat.Builder {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
    }

    private fun openAppIntent(): android.app.PendingIntent = android.app.PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun cancelIntent(): android.app.PendingIntent = android.app.PendingIntent.getService(
        this, 1,
        Intent(this, TransferService::class.java).setAction(ACTION_CANCEL),
        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
    )

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) cancelActiveTransfers()
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Transfert Seamless Share",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }
}
