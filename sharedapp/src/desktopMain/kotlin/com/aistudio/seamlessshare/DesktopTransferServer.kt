package com.aistudio.seamlessshare

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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

class DesktopTransferServer(
    private val rsaKeyPair: KeyPair,
    private val callback: TransferCallback
) {
    private val TAG = "DesktopTransferServer"
    private var serverSocket: ServerSocket? = null
    private var isRunning = false
    private var activeClientSocket: Socket? = null
    private val scope = CoroutineScope(Dispatchers.IO)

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

    fun cancelActiveConnection() {
        synchronized(this) {
            try {
                activeClientSocket?.close()
            } catch (e: Exception) {
                println("[$TAG] Error closing active client socket: ${e.message}")
            }
            activeClientSocket = null
        }
    }

    // Returns the bound port, -1 on failure
    fun start(): Int {
        return try {
            val sSocket = ServerSocket(0)
            serverSocket = sSocket
            isRunning = true
            val boundPort = sSocket.localPort

            scope.launch {
                runServerLoop(sSocket)
            }

            println("[$TAG] Server started on port $boundPort")
            boundPort
        } catch (e: Exception) {
            println("[$TAG] Failed to start server: ${e.message}")
            callback.onError("Server Init Error: ${e.message}")
            -1
        }
    }

    fun stop() {
        isRunning = false
        try {
            serverSocket?.close()
        } catch (e: Exception) {
            println("[$TAG] Error closing server: ${e.message}")
        }
        serverSocket = null
    }

    private fun runServerLoop(sSocket: ServerSocket) {
        while (isRunning) {
            var clientSocket: Socket? = null
            try {
                println("[$TAG] Waiting for connection...")
                clientSocket = sSocket.accept()
                synchronized(this@DesktopTransferServer) {
                    activeClientSocket = clientSocket
                }
                println("[$TAG] Incoming transfer from: ${clientSocket.inetAddress.hostAddress}")
                handleIncomingTransfer(clientSocket)
            } catch (e: Exception) {
                if (isRunning) {
                    println("[$TAG] Exception in server loop: ${e.message}")
                    callback.onError("Server loop error: ${e.message}")
                }
            } finally {
                synchronized(this@DesktopTransferServer) { activeClientSocket = null }
                try { clientSocket?.close() } catch (_: Exception) {}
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
            val localDeviceName = System.getenv("COMPUTERNAME") ?: System.getenv("HOSTNAME") ?: "Windows PC"
            val session = TransferProtocol.handshakeAsReceiver(dataIn, dataOut, localDeviceName, rsaKeyPair)
            handshakeDone = true

            // 2. Décision de l'utilisateur, avec délai maximal
            val gate = TransferProtocol.ApprovalGate()
            callback.onHandshakeComplete(
                peerName = session.peerName,
                peerIp = remoteIp,
                verificationCode = session.verificationCode,
                onApprove = { gate.approve() },
                onReject = { gate.reject() }
            )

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
                        // Copy to system clipboard
                        val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
                        clipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
                        callback.onComplete(null)
                        println("[$TAG] Clipboard text received and copied.")
                    } else {
                        callback.onError("Transfert interrompu. Texte incomplet.")
                    }
                }

                is TransferProtocol.Payload.FileMeta -> {
                    // payload.name est déjà réduit à un nom simple par le protocole.
                    callback.onTransferStart(payload.name, payload.size, isText = false)

                    val downloadsDir = File(System.getProperty("user.home"), "Downloads/SeamlessShare")
                    downloadsDir.mkdirs()
                    val file = TransferProtocol.uniqueTargetFile(downloadsDir, payload.name)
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
                        println("[$TAG] File saved at: ${file.absolutePath}")
                        callback.onComplete(file.absolutePath)
                    } else {
                        callback.onError("Transfert interrompu. Données incomplètes.")
                    }
                }
            }

        } catch (e: Exception) {
            println("[$TAG] Error handling transfer: ${e.message}")
            if (handshakeDone) callback.onError(TransferProtocol.describeError(e))
        } finally {
            try { fileOut?.close() } catch (_: Exception) {}
            // Un fichier partiel ou altéré ne doit pas rester sur le disque.
            if (!fileCompleted) targetFile?.delete()
        }
    }
}
