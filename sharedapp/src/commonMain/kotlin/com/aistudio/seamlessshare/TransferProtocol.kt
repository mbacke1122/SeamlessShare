package com.aistudio.seamlessshare

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.ProtocolException
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.MessageDigest
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKey

/**
 * Protocole de transfert P2P (version 2), commun à Android et au desktop.
 *
 * Tout ce qui est lu sur le réseau est considéré comme hostile : chaque taille est bornée
 * avant allocation, et le nom de fichier annoncé est réduit à un nom simple.
 *
 * Déroulé (E = émetteur, R = receveur) :
 *  1. E → R : nom, engagement = SHA-256(clé publique de E, aléa de E)
 *  2. R → E : nom, clé publique de R, aléa de R
 *  3. E → R : clé publique de E, aléa de E (R vérifie l'engagement)
 *  4. Les deux calculent le même code à 6 chiffres à partir des clés et des aléas.
 *     L'engagement empêche un intermédiaire de choisir ses clés après coup pour faire
 *     coïncider les codes : il n'a qu'une chance sur un million par tentative.
 *  5. Chaque utilisateur compare le code : R accepte ou refuse (R → E), et E confirme de son
 *     côté. E n'envoie rien tant que les deux n'ont pas validé : sans cela, un appareil se
 *     faisant passer pour R recevrait le fichier en « acceptant » lui-même.
 *  6. E → R : clé AES chiffrée pour R, signée par E (R sait que la suite vient bien de E).
 *  7. E → R : métadonnées puis blocs AES-GCM numérotés (ordre et intégrité garantis).
 */
object TransferProtocol {
    private const val MAGIC = 0x53533032 // "SS02"
    const val CHUNK_SIZE = 64 * 1024
    private const val GCM_OVERHEAD = 12 + 16 // IV + tag
    private const val NONCE_BYTES = 32
    private const val MAX_PUBLIC_KEY_BYTES = 1024 // une clé RSA-3072 encodée fait ~420 octets
    private const val MAX_RSA_BLOB_BYTES = 1024 // chiffré ou signature RSA-3072 : 384 octets
    private const val MAX_META_BYTES = 4096
    private const val MIN_RSA_BITS = 2048
    private const val MAX_NAME_CHARS = 64
    private const val MAX_FILE_NAME_CHARS = 200

    /** Taille maximale d'un texte de presse-papiers. */
    const val MAX_TEXT_BYTES = 1024 * 1024L
    const val HANDSHAKE_TIMEOUT_MS = 15_000
    const val APPROVAL_TIMEOUT_MS = 120_000L
    const val TRANSFER_TIMEOUT_MS = 30_000

    private val secureRandom = SecureRandom()

    class Session internal constructor(
        val peerName: String,
        val verificationCode: String,
        internal val senderPublicKey: PublicKey,
        internal val receiverPublicKey: PublicKey,
        internal val transcript: ByteArray
    )

    sealed class Payload {
        /** `name` est toujours un nom simple et sûr côté receveur (jamais un chemin). */
        data class FileMeta(val name: String, val size: Long) : Payload()
        data class TextMeta(val size: Long) : Payload()
    }

    /** Décision de l'utilisateur, attendue par le fil du serveur. */
    class ApprovalGate {
        private val latch = CountDownLatch(1)
        @Volatile private var approved = false

        fun approve() { approved = true; latch.countDown() }
        fun reject() { approved = false; latch.countDown() }

        /** true = accepté, false = refusé, null = pas de réponse (délai dépassé ou arrêt). */
        fun await(timeoutMs: Long, keepWaiting: () -> Boolean): Boolean? {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (keepWaiting() && System.currentTimeMillis() < deadline) {
                if (latch.await(100, TimeUnit.MILLISECONDS)) return approved
            }
            return null
        }
    }

    // ---------------------------------------------------------------- Poignée de main

    fun handshakeAsSender(dataIn: DataInputStream, dataOut: DataOutputStream, localName: String, keyPair: KeyPair): Session {
        val publicKeyBytes = keyPair.public.encoded
        val nonce = ByteArray(NONCE_BYTES).also { secureRandom.nextBytes(it) }

        dataOut.writeInt(MAGIC)
        dataOut.writeUTF(localName.take(MAX_NAME_CHARS))
        dataOut.write(commitment(publicKeyBytes, nonce))
        dataOut.flush()

        expectMagic(dataIn)
        val peerName = sanitizePeerName(dataIn.readUTF())
        val peerKeyBytes = readFrame(dataIn, MAX_PUBLIC_KEY_BYTES)
        val peerNonce = ByteArray(NONCE_BYTES).also { dataIn.readFully(it) }
        val peerKey = parsePublicKey(peerKeyBytes)

        writeFrame(dataOut, publicKeyBytes)
        dataOut.write(nonce)
        dataOut.flush()

        val transcript = transcript(publicKeyBytes, peerKeyBytes, nonce, peerNonce)
        return Session(peerName, verificationCode(transcript), keyPair.public, peerKey, transcript)
    }

    fun handshakeAsReceiver(dataIn: DataInputStream, dataOut: DataOutputStream, localName: String, keyPair: KeyPair): Session {
        expectMagic(dataIn)
        val peerName = sanitizePeerName(dataIn.readUTF())
        val peerCommitment = ByteArray(32).also { dataIn.readFully(it) }

        val publicKeyBytes = keyPair.public.encoded
        val nonce = ByteArray(NONCE_BYTES).also { secureRandom.nextBytes(it) }
        dataOut.writeInt(MAGIC)
        dataOut.writeUTF(localName.take(MAX_NAME_CHARS))
        writeFrame(dataOut, publicKeyBytes)
        dataOut.write(nonce)
        dataOut.flush()

        val peerKeyBytes = readFrame(dataIn, MAX_PUBLIC_KEY_BYTES)
        val peerNonce = ByteArray(NONCE_BYTES).also { dataIn.readFully(it) }
        if (!MessageDigest.isEqual(peerCommitment, commitment(peerKeyBytes, peerNonce))) {
            throw SecurityException("Poignée de main invalide : la clé de l'émetteur ne correspond pas à son engagement.")
        }
        val peerKey = parsePublicKey(peerKeyBytes)

        val transcript = transcript(peerKeyBytes, publicKeyBytes, peerNonce, nonce)
        return Session(peerName, verificationCode(transcript), peerKey, keyPair.public, transcript)
    }

    fun sendApproval(dataOut: DataOutputStream, approved: Boolean) {
        dataOut.writeByte(if (approved) 1 else 0)
        dataOut.flush()
    }

    fun readApproval(dataIn: DataInputStream): Boolean = dataIn.readByte().toInt() == 1

    /**
     * Regarde, sans bloquer, si le pair a envoyé quelque chose pendant qu'on attend l'utilisateur.
     * null = rien reçu ; -1 = le pair a fermé la connexion ; sinon l'octet lu.
     */
    fun pollByte(socket: Socket, dataIn: DataInputStream): Int? {
        val previousTimeout = socket.soTimeout
        socket.soTimeout = 1
        return try {
            dataIn.read()
        } catch (e: SocketTimeoutException) {
            null
        } catch (e: IOException) {
            -1
        } finally {
            try { socket.soTimeout = previousTimeout } catch (_: IOException) {}
        }
    }

    /** Message lisible pour une erreur de transfert (une coupure réseau n'a pas de message propre). */
    fun describeError(e: Exception): String = when (e) {
        is EOFException -> "La connexion a été fermée par l'autre appareil."
        is SocketTimeoutException -> "L'autre appareil ne répond plus."
        else -> e.message ?: "Erreur de transfert inconnue"
    }

    // ---------------------------------------------------------------- Clé de session

    /** Côté émetteur : crée la clé AES, la chiffre pour le receveur et signe l'envoi. */
    fun sendSessionKey(dataOut: DataOutputStream, session: Session, keyPair: KeyPair): SecretKey {
        val key = CryptoUtils.generateAesKey()
        val encryptedKey = CryptoUtils.encryptAesKeyWithRsa(key, session.receiverPublicKey)
        val signature = Signature.getInstance("SHA256withRSA").run {
            initSign(keyPair.private)
            update(keyBinding(session.transcript, encryptedKey))
            sign()
        }
        writeFrame(dataOut, encryptedKey)
        writeFrame(dataOut, signature)
        dataOut.flush()
        return key
    }

    /** Côté receveur : vérifie que la clé vient bien de l'émetteur dont le code a été comparé. */
    fun receiveSessionKey(dataIn: DataInputStream, session: Session, keyPair: KeyPair): SecretKey {
        val encryptedKey = readFrame(dataIn, MAX_RSA_BLOB_BYTES)
        val signature = readFrame(dataIn, MAX_RSA_BLOB_BYTES)
        val valid = try {
            Signature.getInstance("SHA256withRSA").run {
                initVerify(session.senderPublicKey)
                update(keyBinding(session.transcript, encryptedKey))
                verify(signature)
            }
        } catch (e: GeneralSecurityException) {
            false
        }
        if (!valid) throw SecurityException("Signature de l'émetteur invalide : transfert refusé.")
        return try {
            CryptoUtils.decryptAesKeyWithRsa(encryptedKey, keyPair.private)
        } catch (e: GeneralSecurityException) {
            throw SecurityException("Clé de session illisible : transfert refusé.")
        }
    }

    // ---------------------------------------------------------------- Métadonnées et données

    fun sendMeta(dataOut: DataOutputStream, key: SecretKey, payload: Payload) {
        val text = when (payload) {
            is Payload.FileMeta -> "FILE|${payload.size}|${sanitizeFileName(payload.name)}"
            is Payload.TextMeta -> "TEXT|${payload.size}"
        }
        val bytes = text.toByteArray(Charsets.UTF_8)
        writeFrame(dataOut, CryptoUtils.encryptChunk(bytes, bytes.size, key, counterAad(0)))
        dataOut.flush()
    }

    fun receiveMeta(dataIn: DataInputStream, key: SecretKey): Payload {
        val frame = readFrame(dataIn, MAX_META_BYTES)
        if (frame.size < GCM_OVERHEAD) throw ProtocolException("Métadonnées invalides.")
        val parts = String(decrypt(frame, key, 0), Charsets.UTF_8).split("|", limit = 3)
        val size = parts.getOrNull(1)?.toLongOrNull()
        if (size == null || size < 0) throw ProtocolException("Métadonnées invalides.")
        return when (parts[0]) {
            "FILE" -> Payload.FileMeta(sanitizeFileName(parts.getOrNull(2) ?: ""), size)
            "TEXT" -> {
                if (size > MAX_TEXT_BYTES) throw ProtocolException("Texte trop volumineux.")
                Payload.TextMeta(size)
            }
            else -> throw ProtocolException("Métadonnées invalides.")
        }
    }

    /** Envoie le flux par blocs chiffrés numérotés. Renvoie le nombre d'octets envoyés. */
    fun sendData(
        dataOut: DataOutputStream,
        key: SecretKey,
        input: InputStream,
        totalSize: Long,
        onProgress: (bytes: Long, speedMbps: Float, etaSeconds: Long) -> Unit
    ): Long {
        val buffer = ByteArray(CHUNK_SIZE)
        var counter = 1L
        var sent = 0L
        val startTime = System.currentTimeMillis()
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            if (read == 0) continue
            writeFrame(dataOut, CryptoUtils.encryptChunk(buffer, read, key, counterAad(counter++)))
            dataOut.flush()
            sent += read
            report(sent, totalSize, startTime, onProgress)
        }
        dataOut.writeInt(-1)
        dataOut.flush()
        return sent
    }

    /**
     * Reçoit au plus `expectedSize` octets. Renvoie le nombre d'octets reçus : s'il est inférieur
     * à `expectedSize`, le transfert a été interrompu.
     */
    fun receiveData(
        dataIn: DataInputStream,
        key: SecretKey,
        expectedSize: Long,
        output: OutputStream,
        keepGoing: () -> Boolean,
        onProgress: (bytes: Long, speedMbps: Float, etaSeconds: Long) -> Unit
    ): Long {
        var counter = 1L
        var received = 0L
        val startTime = System.currentTimeMillis()
        while (received < expectedSize && keepGoing()) {
            val length = dataIn.readInt()
            if (length == -1) break
            if (length < GCM_OVERHEAD || length > CHUNK_SIZE + GCM_OVERHEAD) {
                throw ProtocolException("Taille de bloc invalide.")
            }
            val frame = ByteArray(length)
            dataIn.readFully(frame)
            val chunk = decrypt(frame, key, counter++)
            if (chunk.size > expectedSize - received) {
                throw ProtocolException("L'émetteur envoie plus de données qu'annoncé.")
            }
            output.write(chunk)
            received += chunk.size
            report(received, expectedSize, startTime, onProgress)
        }
        return received
    }

    /** Reçoit un texte complet, ou null si le transfert a été interrompu. */
    fun receiveText(
        dataIn: DataInputStream,
        key: SecretKey,
        expectedSize: Long,
        keepGoing: () -> Boolean,
        onProgress: (bytes: Long, speedMbps: Float, etaSeconds: Long) -> Unit
    ): String? {
        val buffer = ByteArrayOutputStream()
        val received = receiveData(dataIn, key, expectedSize, buffer, keepGoing, onProgress)
        // Décodé en une fois : un caractère UTF-8 peut être à cheval sur deux blocs.
        return if (received >= expectedSize) String(buffer.toByteArray(), Charsets.UTF_8) else null
    }

    // ---------------------------------------------------------------- Noms venus du réseau

    private val reservedWindowsNames = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    )

    /** Réduit un nom annoncé par le pair à un nom de fichier simple : aucun dossier, aucun « .. ». */
    fun sanitizeFileName(raw: String): String {
        var name = raw.substringAfterLast('/').substringAfterLast('\\')
        name = buildString {
            for (c in name) {
                when {
                    c < ' ' || c == '\u007f' -> Unit
                    c in "<>:\"|?*" -> append('_')
                    else -> append(c)
                }
            }
        }
        name = name.trim().trimEnd('.', ' ')
        if (name.isEmpty()) name = "fichier_recu"
        if (name.substringBefore('.').uppercase() in reservedWindowsNames) name = "_$name"
        if (name.length > MAX_FILE_NAME_CHARS) {
            val ext = name.substringAfterLast('.', "").take(20)
            name = if (ext.isEmpty()) name.take(MAX_FILE_NAME_CHARS)
            else name.take(MAX_FILE_NAME_CHARS - ext.length - 1) + "." + ext
        }
        return name
    }

    /**
     * Fichier de destination dans `dir` pour un nom annoncé par le pair. Ne sort jamais de `dir`
     * et n'écrase jamais un fichier existant (« photo.jpg » devient « photo (1).jpg »).
     */
    fun uniqueTargetFile(dir: File, fileName: String): File {
        val safeName = sanitizeFileName(fileName)
        val dot = safeName.lastIndexOf('.')
        val stem = if (dot > 0) safeName.substring(0, dot) else safeName
        val ext = if (dot > 0) safeName.substring(dot) else ""
        var candidate = File(dir, safeName)
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($index)$ext")
            index++
        }
        if (candidate.canonicalFile.parentFile != dir.canonicalFile) {
            throw SecurityException("Chemin de destination invalide.")
        }
        return candidate
    }

    private fun sanitizePeerName(raw: String): String {
        val cleaned = raw.filter { it >= ' ' && it != '\u007f' }.trim().take(MAX_NAME_CHARS)
        return cleaned.ifEmpty { "Appareil inconnu" }
    }

    // ---------------------------------------------------------------- Détails internes

    private fun expectMagic(dataIn: DataInputStream) {
        if (dataIn.readInt() != MAGIC) {
            throw ProtocolException("Appareil incompatible : mettez Seamless Share à jour des deux côtés.")
        }
    }

    private fun writeFrame(dataOut: DataOutputStream, bytes: ByteArray) {
        dataOut.writeInt(bytes.size)
        dataOut.write(bytes)
    }

    /** Lit un bloc préfixé par sa taille, en refusant toute taille hors limite avant d'allouer. */
    private fun readFrame(dataIn: DataInputStream, maxBytes: Int): ByteArray {
        val length = dataIn.readInt()
        if (length <= 0 || length > maxBytes) throw ProtocolException("Message de taille invalide.")
        return ByteArray(length).also { dataIn.readFully(it) }
    }

    private fun parsePublicKey(bytes: ByteArray): PublicKey {
        val key = try {
            CryptoUtils.getRsaPublicKeyFromBytes(bytes)
        } catch (e: GeneralSecurityException) {
            throw SecurityException("Clé publique du pair invalide.")
        }
        if (key !is RSAPublicKey || key.modulus.bitLength() < MIN_RSA_BITS) {
            throw SecurityException("Clé publique du pair trop faible.")
        }
        return key
    }

    private fun decrypt(frame: ByteArray, key: SecretKey, counter: Long): ByteArray = try {
        CryptoUtils.decryptChunk(frame, key, counterAad(counter))
    } catch (e: GeneralSecurityException) {
        throw SecurityException("Données altérées pendant le transfert.")
    }

    private fun counterAad(counter: Long): ByteArray = ByteBuffer.allocate(8).putLong(counter).array()

    private fun sha256(label: String, vararg parts: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(label.toByteArray(Charsets.UTF_8))
        for (part in parts) {
            // Préfixe de longueur : deux découpages différents ne donnent jamais le même haché.
            digest.update(ByteBuffer.allocate(4).putInt(part.size).array())
            digest.update(part)
        }
        return digest.digest()
    }

    private fun commitment(publicKey: ByteArray, nonce: ByteArray) =
        sha256("SeamlessShare/v2/commit", publicKey, nonce)

    private fun transcript(senderKey: ByteArray, receiverKey: ByteArray, senderNonce: ByteArray, receiverNonce: ByteArray) =
        sha256("SeamlessShare/v2/transcript", senderKey, receiverKey, senderNonce, receiverNonce)

    private fun keyBinding(transcript: ByteArray, encryptedKey: ByteArray) =
        sha256("SeamlessShare/v2/key", transcript, encryptedKey)

    private fun verificationCode(transcript: ByteArray): String {
        val hash = sha256("SeamlessShare/v2/code", transcript)
        return BigInteger(1, hash.copyOf(8)).mod(BigInteger.valueOf(1_000_000)).toString().padStart(6, '0')
    }

    private fun report(bytes: Long, total: Long, startTime: Long, onProgress: (Long, Float, Long) -> Unit) {
        val seconds = (System.currentTimeMillis() - startTime) / 1000.0
        val speedMbps = if (seconds > 0) (bytes * 8.0 / (1024 * 1024)) / seconds else 0.0
        val etaSeconds = if (speedMbps > 0) (((total - bytes) * 8.0 / (1024 * 1024)) / speedMbps).toLong() else 0L
        onProgress(bytes, speedMbps.toFloat(), etaSeconds)
    }
}
