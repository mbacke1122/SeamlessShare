package com.aistudio.seamlessshare

import android.content.Context
import android.util.Log
import com.aistudio.seamlessshare.data.StorageUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyPair
import javax.crypto.SecretKey

class TransferServer(
    private val context: Context,
    private val rsaKeyPair: KeyPair,
    private val callback: TransferCallback,
    private val trustProvider: (String, String) -> Boolean = { _, _ -> false }
) {
    private val TAG = "TransferServer"
    private var serverSocket: ServerSocket? = null
    private var isRunning = false
    private var activeClientSocket: Socket? = null

    fun cancelActiveConnection() {
        synchronized(this) {
            try {
                Log.d(TAG, "TransferServer closing active client connection socket")
                activeClientSocket?.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error closing active client socket: ${e.message}")
            }
            activeClientSocket = null
        }
    }

    interface TransferCallback {
        fun onHandshakeComplete(
            peerName: String,
            peerIp: String,
            verificationCode: String,
            onApprove: () -> Unit,
            onReject: () -> Unit
        )
        fun onTransferStart(fileName: String, fileSize: Long, isText: Boolean = false)
        fun onProgress(bytesTransferred: Long, totalBytes: Long, speedMbps: Float, etaSeconds: Long)
        fun onComplete(savedPath: String?)
        fun onError(error: String)
    }

    // Start server in background thread, returns the selected port
    suspend fun start(): Int = withContext(Dispatchers.IO) {
        try {
            val sSocket = ServerSocket(0) // Port 0 allocates any available port
            serverSocket = sSocket
            isRunning = true
            val boundPort = sSocket.localPort

            // Start listening loop
            CoroutineScope(Dispatchers.IO).launch {
                runServerLoop(sSocket)
            }

            Log.d(TAG, "Server listening successfully on port $boundPort")
            return@withContext boundPort
        } catch (e: Exception) {
            Log.e(TAG, "Server socket creation failed", e)
            callback.onError("Failed to start listening server: ${e.message}")
            return@withContext -1
        }
    }

    fun stop() {
        Log.d(TAG, "Stopping TransferServer")
        isRunning = false
        try {
            serverSocket?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing ServerSocket: ${e.message}")
        }
        serverSocket = null
    }

    private fun runServerLoop(sSocket: ServerSocket) {
        while (isRunning) {
            var clientSocket: Socket? = null
            try {
                Log.d(TAG, "Waiting for incoming connection...")
                clientSocket = sSocket.accept()

                synchronized(this@TransferServer) {
                    activeClientSocket = clientSocket
                }

                Log.d(TAG, "Connection accepted from: ${clientSocket.inetAddress.hostAddress}")

                // Block thread for this transfer (sequential single-client model)
                handleIncomingTransfer(clientSocket)

            } catch (e: Exception) {
                if (isRunning) {
                    Log.e(TAG, "Exception during accept/handle", e)
                    callback.onError("Server loop error: ${e.message}")
                }
            } finally {
                synchronized(this@TransferServer) {
                    activeClientSocket = null
                }
                try {
                    clientSocket?.close()
                } catch (e: Exception) { }
            }
        }
    }

    private fun handleIncomingTransfer(socket: Socket) {
        val remoteIp = socket.inetAddress.hostAddress ?: "Unknown"
        var fileOut: FileOutputStream? = null
        var targetFile: File? = null
        var fileCompleted = false
        // Avant la fin de la poignée de main, le pair est un inconnu : une connexion parasite
        // (scan de ports, appareil incompatible) ne doit pas afficher d'erreur à l'utilisateur.
        var handshakeDone = false

        try {
            socket.soTimeout = TransferProtocol.HANDSHAKE_TIMEOUT_MS
            val dataIn = DataInputStream(BufferedInputStream(socket.getInputStream()))
            val dataOut = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))

            // 1. Poignée de main (tailles bornées, engagement, code de vérification)
            val localDeviceName = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
            val session = TransferProtocol.handshakeAsReceiver(dataIn, dataOut, localDeviceName, rsaKeyPair)
            handshakeDone = true

            // 2. Décision de l'utilisateur, avec délai maximal
            val gate = TransferProtocol.ApprovalGate()
            if (trustProvider(remoteIp, session.verificationCode)) {
                gate.approve()
            } else {
                callback.onHandshakeComplete(
                    peerName = session.peerName,
                    peerIp = remoteIp,
                    verificationCode = session.verificationCode,
                    onApprove = { gate.approve() },
                    onReject = { gate.reject() }
                )
            }

            // L'émetteur n'envoie rien pendant cette attente : tout octet reçu signifie qu'il a
            // annulé (connexion fermée) ou qu'il ne respecte pas le protocole.
            var senderGone = false
            val decision = gate.await(TransferProtocol.APPROVAL_TIMEOUT_MS) {
                if (isRunning && TransferProtocol.pollByte(socket, dataIn) != null) senderGone = true
                isRunning && !senderGone
            }
            if (senderGone) {
                callback.onError("L'émetteur a annulé le transfert.")
                return
            }
            if (decision != true) {
                TransferProtocol.sendApproval(dataOut, false)
                // Un refus explicite n'est pas une erreur : l'utilisateur vient de le choisir.
                if (decision == null) callback.onError("Demande de transfert expirée sans réponse.")
                return
            }
            TransferProtocol.sendApproval(dataOut, true)

            // 3. Clé de session signée par l'émetteur, puis métadonnées chiffrées.
            // L'émetteur peut encore être en train de confirmer le code de son côté.
            socket.soTimeout = (TransferProtocol.APPROVAL_TIMEOUT_MS + 10_000).toInt()
            val sessionKey: SecretKey = TransferProtocol.receiveSessionKey(dataIn, session, rsaKeyPair)
            socket.soTimeout = TransferProtocol.TRANSFER_TIMEOUT_MS

            when (val payload = TransferProtocol.receiveMeta(dataIn, sessionKey)) {
                is TransferProtocol.Payload.TextMeta -> {
                    callback.onTransferStart("(texte)", payload.size, isText = true)
                    val text = TransferProtocol.receiveText(dataIn, sessionKey, payload.size, { isRunning }) { bytes, speed, eta ->
                        callback.onProgress(bytes, payload.size, speed, eta)
                    }
                    if (text != null) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = android.content.ClipData.newPlainText("SeamlessShare Text", text)
                        clipboard.setPrimaryClip(clip)
                        Log.d(TAG, "Clipboard text received and copied.")
                        callback.onComplete(null)
                    } else {
                        callback.onError("Transfert interrompu. Texte incomplet.")
                    }
                }

                is TransferProtocol.Payload.FileMeta -> {
                    // payload.name est déjà réduit à un nom simple par le protocole.
                    Log.d(TAG, "Receiving file: ${payload.name}, Size: ${payload.size} bytes")
                    callback.onTransferStart(payload.name, payload.size, isText = false)

                    val outputDir = StorageUtils.getPublicOutputDir(payload.name)
                    val file = TransferProtocol.uniqueTargetFile(outputDir, payload.name)
                    targetFile = file
                    val stream = FileOutputStream(file)
                    fileOut = stream

                    val received = TransferProtocol.receiveData(dataIn, sessionKey, payload.size, stream, { isRunning }) { bytes, speed, eta ->
                        callback.onProgress(bytes, payload.size, speed, eta)
                    }
                    stream.flush()
                    stream.close()
                    fileOut = null

                    if (received >= payload.size) {
                        fileCompleted = true
                        Log.d(TAG, "File Transfer Completed: ${file.absolutePath}")
                        StorageUtils.scanSavedFile(context, file)
                        callback.onComplete(file.absolutePath)
                    } else {
                        Log.w(TAG, "Transfer stopped before full payload. received=$received, total=${payload.size}")
                        callback.onError("Transfert interrompu. Données incomplètes.")
                    }
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error handling transfer from $remoteIp: ${e.message}", e)
            if (handshakeDone) callback.onError(TransferProtocol.describeError(e))
        } finally {
            try { fileOut?.close() } catch (e: Exception) {}
            // Un fichier partiel ou altéré ne doit pas rester sur le disque.
            if (!fileCompleted) targetFile?.delete()
        }
    }
}
