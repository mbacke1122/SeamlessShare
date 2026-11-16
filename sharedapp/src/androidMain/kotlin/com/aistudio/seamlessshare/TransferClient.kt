package com.aistudio.seamlessshare

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyPair

class TransferClient(
    private val context: Context,
    private val rsaKeyPair: KeyPair,
    private val callback: TransferServer.TransferCallback
) {
    private val TAG = "TransferClient"
    private var activeSocket: Socket? = null

    fun cancel() {
        synchronized(this) {
            try {
                Log.d(TAG, "TransferClient cancel() closing active socket")
                activeSocket?.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error closing active socket: ${e.message}")
            }
            activeSocket = null
        }
    }

    suspend fun sendFile(
        receiverIp: String,
        receiverPort: Int,
        fileUri: Uri,
        fileName: String,
        fileSize: Long
    ) = withContext(Dispatchers.IO) {
        sendPayload(
            receiverIp = receiverIp,
            receiverPort = receiverPort,
            payload = TransferProtocol.Payload.FileMeta(fileName, fileSize),
            dataProvider = { context.contentResolver.openInputStream(fileUri)!! },
            totalSize = fileSize,
            displayName = fileName,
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
        dataProvider: () -> InputStream,
        totalSize: Long,
        displayName: String,
        isText: Boolean
    ) = withContext(Dispatchers.IO) {
        var socket: Socket? = null
        var fileIn: InputStream? = null

        try {
            if (isText && totalSize > TransferProtocol.MAX_TEXT_BYTES) {
                callback.onError("Texte trop volumineux pour le presse-papiers (1 Mo maximum).")
                return@withContext
            }

            Log.d(TAG, "Connecting to $receiverIp:$receiverPort")
            val conn = Socket()
            socket = conn
            synchronized(this@TransferClient) { activeSocket = socket }
            conn.connect(InetSocketAddress(receiverIp, receiverPort), 10000)
            conn.soTimeout = TransferProtocol.HANDSHAKE_TIMEOUT_MS

            val dataIn = DataInputStream(BufferedInputStream(conn.getInputStream()))
            val dataOut = DataOutputStream(BufferedOutputStream(conn.getOutputStream()))

            // 1. Poignée de main (engagement, code de vérification)
            val localDeviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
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

            Log.d(TAG, "Sent $bytesSent bytes successfully.")
            callback.onComplete(null)

        } catch (e: Exception) {
            Log.e(TAG, "Error in send: ${e.message}", e)
            callback.onError(TransferProtocol.describeError(e))
        } finally {
            synchronized(this@TransferClient) { activeSocket = null }
            try { fileIn?.close() } catch (e: Exception) {}
            try { socket?.close() } catch (e: Exception) {}
        }
    }
}
