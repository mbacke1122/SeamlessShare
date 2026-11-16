package com.aistudio.seamlessshare

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyPair

class DesktopTransferClient(
    private val rsaKeyPair: KeyPair,
    private val callback: DesktopTransferServer.TransferCallback
) {
    private val TAG = "DesktopTransferClient"
    private var activeSocket: Socket? = null

    fun cancel() {
        synchronized(this) {
            try { activeSocket?.close() } catch (e: Exception) {
                println("[$TAG] Error closing socket: ${e.message}")
            }
            activeSocket = null
        }
    }

    suspend fun sendFile(
        receiverIp: String,
        receiverPort: Int,
        filePath: String
    ) = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) {
            callback.onError("File not found: $filePath")
            return@withContext
        }
        sendPayload(
            receiverIp = receiverIp,
            receiverPort = receiverPort,
            payload = TransferProtocol.Payload.FileMeta(file.name, file.length()),
            dataProvider = { FileInputStream(file) },
            totalSize = file.length(),
            displayName = file.name,
            isText = false
        )
    }

    suspend fun sendClipboardText(
        receiverIp: String,
        receiverPort: Int,
        text: String
    ) = withContext(Dispatchers.IO) {
        val textBytes = text.toByteArray(Charsets.UTF_8)
        sendPayload(
            receiverIp = receiverIp,
            receiverPort = receiverPort,
            payload = TransferProtocol.Payload.TextMeta(textBytes.size.toLong()),
            dataProvider = { textBytes.inputStream() },
            totalSize = textBytes.size.toLong(),
            displayName = "(presse-papiers)",
            isText = true
        )
    }

    private suspend fun sendPayload(
        receiverIp: String,
        receiverPort: Int,
        payload: TransferProtocol.Payload,
        dataProvider: () -> java.io.InputStream,
        totalSize: Long,
        displayName: String,
        isText: Boolean
    ) = withContext(Dispatchers.IO) {
        var socket: Socket? = null
        var fileIn: java.io.InputStream? = null

        try {
            if (isText && totalSize > TransferProtocol.MAX_TEXT_BYTES) {
                callback.onError("Texte trop volumineux pour le presse-papiers (1 Mo maximum).")
                return@withContext
            }

            println("[$TAG] Connecting to $receiverIp:$receiverPort")
            val conn = Socket()
            socket = conn
            synchronized(this@DesktopTransferClient) { activeSocket = socket }
            conn.connect(InetSocketAddress(receiverIp, receiverPort), 10000)
            conn.soTimeout = TransferProtocol.HANDSHAKE_TIMEOUT_MS

            val dataIn = DataInputStream(BufferedInputStream(conn.getInputStream()))
            val dataOut = DataOutputStream(BufferedOutputStream(conn.getOutputStream()))

            // 1. Poignée de main (engagement, code de vérification)
            val localDeviceName = System.getenv("COMPUTERNAME") ?: System.getenv("HOSTNAME") ?: "Windows PC"
            val session = TransferProtocol.handshakeAsSender(dataIn, dataOut, localDeviceName, rsaKeyPair)

            // L'utilisateur doit confirmer que le code est le même sur l'autre appareil : rien
            // n'est envoyé avant, même si « le destinataire » a déjà accepté.
            val codeConfirmation = TransferProtocol.ApprovalGate()
            callback.onHandshakeComplete(
                peerName = session.peerName,
                peerIp = receiverIp,
                verificationCode = session.verificationCode,
                onApprove = { codeConfirmation.approve() },
                onReject = { codeConfirmation.reject() }
            )

            // Pendant l'attente, on surveille la réponse du destinataire pour signaler tout de suite un refus.
            var remoteAnswer: Int? = null
            val confirmed = codeConfirmation.await(TransferProtocol.APPROVAL_TIMEOUT_MS) {
                if (remoteAnswer == null) remoteAnswer = TransferProtocol.pollByte(conn, dataIn)
                remoteAnswer == null || remoteAnswer == 1
            }
            if (remoteAnswer != null && remoteAnswer != 1) {
                callback.onError(
                    if (remoteAnswer == -1) "Le destinataire a fermé la connexion."
                    else "Transfert refusé par le destinataire."
                )
                return@withContext
            }
            when (confirmed) {
                true -> Unit
                false -> return@withContext // annulé par l'utilisateur : ce n'est pas une erreur
                null -> {
                    callback.onError("Code non confirmé à temps : envoi annulé.")
                    return@withContext
                }
            }

            if (remoteAnswer == null) {
                // Le receveur a un délai limité pour répondre : on attend un peu plus que lui.
                conn.soTimeout = (TransferProtocol.APPROVAL_TIMEOUT_MS + 10_000).toInt()
                if (!TransferProtocol.readApproval(dataIn)) {
                    callback.onError("Transfert refusé par le destinataire.")
                    return@withContext
                }
            }
            conn.soTimeout = TransferProtocol.TRANSFER_TIMEOUT_MS

            // 2. Clé de session chiffrée pour le receveur et signée par nous
            val sessionKey = TransferProtocol.sendSessionKey(dataOut, session, rsaKeyPair)

            // 3. Métadonnées chiffrées
            TransferProtocol.sendMeta(dataOut, sessionKey, payload)

            callback.onTransferStart(displayName, totalSize, isText)

            // 4. Données en blocs chiffrés numérotés
            fileIn = dataProvider()
            val bytesSent = TransferProtocol.sendData(dataOut, sessionKey, fileIn, totalSize) { bytes, speed, eta ->
                callback.onProgress(bytes, totalSize, speed, eta)
            }

            println("[$TAG] Sent $bytesSent bytes successfully.")
            callback.onComplete(null)

        } catch (e: Exception) {
            println("[$TAG] Error in send: ${e.message}")
            callback.onError(TransferProtocol.describeError(e))
        } finally {
            synchronized(this@DesktopTransferClient) { activeSocket = null }
            try { fileIn?.close() } catch (_: Exception) {}
            try { socket?.close() } catch (_: Exception) {}
        }
    }
}
