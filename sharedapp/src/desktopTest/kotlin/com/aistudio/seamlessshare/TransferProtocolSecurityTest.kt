package com.aistudio.seamlessshare

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.ProtocolException
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.file.Files
import java.security.KeyPair
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Joue le rôle d'un émetteur hostile face au vrai serveur de réception desktop,
 * et vérifie les garanties du protocole (noms de fichiers, tailles, intégrité, signature).
 */
class TransferProtocolSecurityTest {

    companion object {
        // La génération RSA-3072 est lente : une paire par rôle pour toute la classe.
        private val receiverKeys: KeyPair by lazy { CryptoUtils.generateRsaKeyPair() }
        private val senderKeys: KeyPair by lazy { CryptoUtils.generateRsaKeyPair() }
        private val otherKeys: KeyPair by lazy { CryptoUtils.generateRsaKeyPair() }
    }

    private lateinit var originalHome: String
    private lateinit var fakeHome: File
    private lateinit var downloads: File
    private lateinit var server: DesktopTransferServer
    private var port = 0

    private val handshakes = CopyOnWriteArrayList<String>()
    private val errors = LinkedBlockingQueue<String>()
    private val completed = LinkedBlockingQueue<String>()

    @BeforeTest
    fun setUp() {
        originalHome = System.getProperty("user.home")
        fakeHome = Files.createTempDirectory("seamless_home").toFile()
        System.setProperty("user.home", fakeHome.absolutePath)
        downloads = File(fakeHome, "Downloads/SeamlessShare")

        server = DesktopTransferServer(receiverKeys, object : DesktopTransferServer.TransferCallback {
            override fun onHandshakeComplete(peerName: String, peerIp: String, verificationCode: String, onApprove: () -> Unit, onReject: () -> Unit) {
                handshakes.add(verificationCode)
                onApprove() // l'utilisateur accepte tout : on teste ce que le protocole bloque malgré cela
            }
            override fun onTransferStart(fileName: String, fileSize: Long, isText: Boolean) {}
            override fun onProgress(bytesTransferred: Long, totalBytes: Long, speedMbps: Float, etaSeconds: Long) {}
            override fun onComplete(savedPath: String?) { completed.add(savedPath ?: "") }
            override fun onError(error: String) { errors.add(error) }
        })
        port = server.start()
        assertTrue(port > 0)
    }

    @AfterTest
    fun tearDown() {
        server.stop()
        System.setProperty("user.home", originalHome)
        fakeHome.deleteRecursively()
    }

    private class Peer(val socket: Socket) {
        val dataIn = DataInputStream(socket.getInputStream())
        val dataOut = DataOutputStream(socket.getOutputStream())
    }

    private fun connect(): Peer = Peer(Socket("127.0.0.1", port).apply { soTimeout = 10_000 })

    private fun counterAad(counter: Long) = ByteBuffer.allocate(8).putLong(counter).array()

    /** Émetteur complet, avec des métadonnées brutes que le vrai client n'enverrait jamais. */
    private fun sendRaw(rawMeta: String, content: ByteArray) {
        val peer = connect()
        peer.socket.use {
            val session = TransferProtocol.handshakeAsSender(peer.dataIn, peer.dataOut, "attaquant", senderKeys)
            assertTrue(TransferProtocol.readApproval(peer.dataIn))
            val key = TransferProtocol.sendSessionKey(peer.dataOut, session, senderKeys)
            val meta = rawMeta.toByteArray()
            val frame = CryptoUtils.encryptChunk(meta, meta.size, key, counterAad(0))
            peer.dataOut.writeInt(frame.size)
            peer.dataOut.write(frame)
            TransferProtocol.sendData(peer.dataOut, key, ByteArrayInputStream(content), content.size.toLong()) { _, _, _ -> }
            // Attend que le serveur ait fini (il ferme la connexion).
            try { peer.dataIn.read() } catch (_: Exception) {}
        }
    }

    private fun serverClosesConnection(peer: Peer): Boolean = try {
        peer.dataIn.read() == -1
    } catch (_: java.net.SocketTimeoutException) {
        false
    } catch (_: Exception) {
        true
    }

    // ------------------------------------------------------------ Noms de fichiers

    @Test
    fun fileNamesFromThePeerAreReducedToPlainNames() {
        assertEquals("evil.txt", TransferProtocol.sanitizeFileName("../../evil.txt"))
        assertEquals("evil.txt", TransferProtocol.sanitizeFileName("..\\..\\evil.txt"))
        assertEquals("passwd", TransferProtocol.sanitizeFileName("/etc/passwd"))
        assertEquals("evil.exe", TransferProtocol.sanitizeFileName("C:\\Windows\\System32\\evil.exe"))
        assertEquals("fichier_recu", TransferProtocol.sanitizeFileName(".."))
        assertEquals("fichier_recu", TransferProtocol.sanitizeFileName(""))
        assertEquals("a_b_.txt", TransferProtocol.sanitizeFileName("a|b?.txt"))
        assertEquals("ab.txt", TransferProtocol.sanitizeFileName("a\u0000b\n.txt"))
        assertEquals("_NUL.txt", TransferProtocol.sanitizeFileName("NUL.txt"))
        assertEquals("photo.jpg", TransferProtocol.sanitizeFileName("photo.jpg"))
        assertTrue(TransferProtocol.sanitizeFileName("x".repeat(500) + ".bin").length <= 200)
    }

    @Test
    fun maliciousFileNameCannotEscapeDownloadFolder() {
        sendRaw("FILE|4|../../escape.txt", "data".toByteArray())

        val saved = completed.poll(10, TimeUnit.SECONDS)
        assertNotNull(saved, "le transfert doit aboutir, mais dans le bon dossier")
        assertEquals(File(downloads, "escape.txt").canonicalPath, File(saved).canonicalPath)
        assertFalse(File(fakeHome, "escape.txt").exists())
        assertFalse(File(fakeHome, "Downloads/escape.txt").exists())
    }

    @Test
    fun existingFileIsNeverOverwritten() {
        sendRaw("FILE|5|notes.txt", "first".toByteArray())
        assertNotNull(completed.poll(10, TimeUnit.SECONDS))
        sendRaw("FILE|6|notes.txt", "second".toByteArray())
        val second = completed.poll(10, TimeUnit.SECONDS)
        assertNotNull(second)

        assertEquals("first", File(downloads, "notes.txt").readText())
        assertEquals("notes (1).txt", File(second).name)
        assertEquals("second", File(second).readText())
    }

    // ------------------------------------------------------------ Pair hostile avant approbation

    @Test
    fun garbageConnectionIsDroppedSilentlyAndServerKeepsWorking() {
        val peer = connect()
        peer.dataOut.write("GET / HTTP/1.1\r\n\r\n".toByteArray())
        peer.dataOut.flush()
        assertTrue(serverClosesConnection(peer), "le serveur doit couper la connexion")
        peer.socket.close()

        assertTrue(handshakes.isEmpty())
        assertNull(errors.poll(500, TimeUnit.MILLISECONDS), "aucune erreur ne doit s'afficher pour un inconnu")

        sendRaw("FILE|2|ok.txt", "ok".toByteArray())
        assertNotNull(completed.poll(10, TimeUnit.SECONDS), "le serveur doit encore accepter un transfert normal")
    }

    @Test
    fun hugeAnnouncedSizeIsRefusedBeforeAllocating() {
        val peer = connect()
        peer.dataOut.writeInt(0x53533032)
        peer.dataOut.writeUTF("attaquant")
        peer.dataOut.write(ByteArray(32))
        peer.dataOut.flush()
        // Réponse du serveur : magic, nom, clé publique, aléa
        peer.dataIn.readInt()
        peer.dataIn.readUTF()
        peer.dataIn.readFully(ByteArray(peer.dataIn.readInt()))
        peer.dataIn.readFully(ByteArray(32))
        // « Ma clé publique fait 2 Go » : l'ancien code allouait cette taille sans vérifier.
        peer.dataOut.writeInt(Int.MAX_VALUE)
        peer.dataOut.flush()

        assertTrue(serverClosesConnection(peer), "le serveur doit couper la connexion")
        peer.socket.close()
        assertTrue(handshakes.isEmpty(), "aucune demande ne doit être présentée à l'utilisateur")
    }

    @Test
    fun keyThatDoesNotMatchCommitmentIsRejected() {
        val peer = connect()
        peer.dataOut.writeInt(0x53533032)
        peer.dataOut.writeUTF("attaquant")
        peer.dataOut.write(Random.nextBytes(32)) // engagement sans rapport avec la clé envoyée ensuite
        peer.dataOut.flush()
        peer.dataIn.readInt()
        peer.dataIn.readUTF()
        peer.dataIn.readFully(ByteArray(peer.dataIn.readInt()))
        peer.dataIn.readFully(ByteArray(32))
        val publicKey = senderKeys.public.encoded
        peer.dataOut.writeInt(publicKey.size)
        peer.dataOut.write(publicKey)
        peer.dataOut.write(Random.nextBytes(32))
        peer.dataOut.flush()

        assertTrue(serverClosesConnection(peer))
        peer.socket.close()
        assertTrue(handshakes.isEmpty(), "aucun code ne doit être affiché pour une poignée de main truquée")
    }

    // ------------------------------------------------------------ Après approbation

    @Test
    fun sessionKeySignedByAnotherKeyIsRejected() {
        val peer = connect()
        peer.socket.use {
            val session = TransferProtocol.handshakeAsSender(peer.dataIn, peer.dataOut, "attaquant", senderKeys)
            assertTrue(TransferProtocol.readApproval(peer.dataIn))
            // Un intermédiaire qui prend le relais après l'approbation ne possède pas la clé privée de l'émetteur.
            val key = TransferProtocol.sendSessionKey(peer.dataOut, session, otherKeys)
            // Le serveur coupe dès qu'il voit la mauvaise signature : la suite peut échouer côté émetteur.
            try {
                TransferProtocol.sendMeta(peer.dataOut, key, TransferProtocol.Payload.FileMeta("injecte.txt", 4))
                TransferProtocol.sendData(peer.dataOut, key, ByteArrayInputStream("data".toByteArray()), 4) { _, _, _ -> }
                peer.dataIn.read()
            } catch (_: java.io.IOException) {}
        }

        val error = errors.poll(10, TimeUnit.SECONDS)
        assertNotNull(error)
        assertTrue(error.contains("Signature"), "erreur reçue : $error")
        assertNull(completed.poll(300, TimeUnit.MILLISECONDS))
        assertFalse(File(downloads, "injecte.txt").exists())
    }

    @Test
    fun tamperedTransferLeavesNoFileBehind() {
        val peer = connect()
        peer.socket.use {
            val session = TransferProtocol.handshakeAsSender(peer.dataIn, peer.dataOut, "attaquant", senderKeys)
            assertTrue(TransferProtocol.readApproval(peer.dataIn))
            val key = TransferProtocol.sendSessionKey(peer.dataOut, session, senderKeys)
            TransferProtocol.sendMeta(peer.dataOut, key, TransferProtocol.Payload.FileMeta("altere.bin", 8))
            // Bloc chiffré avec le mauvais numéro : équivaut à un bloc déplacé ou rejoué.
            val frame = CryptoUtils.encryptChunk("12345678".toByteArray(), 8, key, counterAad(7))
            peer.dataOut.writeInt(frame.size)
            peer.dataOut.write(frame)
            peer.dataOut.flush()
            try { peer.dataIn.read() } catch (_: Exception) {}
        }

        assertNotNull(errors.poll(10, TimeUnit.SECONDS))
        assertNull(completed.poll(300, TimeUnit.MILLISECONDS))
        assertFalse(File(downloads, "altere.bin").exists(), "un fichier partiel ne doit pas rester sur le disque")
    }

    // ------------------------------------------------------------ Flux chiffré (en mémoire)

    private fun encryptedStream(key: javax.crypto.SecretKey, content: ByteArray): List<ByteArray> {
        val out = ByteArrayOutputStream()
        TransferProtocol.sendData(DataOutputStream(out), key, ByteArrayInputStream(content), content.size.toLong()) { _, _, _ -> }
        val frames = mutableListOf<ByteArray>()
        val input = DataInputStream(ByteArrayInputStream(out.toByteArray()))
        while (true) {
            val length = input.readInt()
            if (length == -1) break
            frames.add(ByteArray(length).also { input.readFully(it) })
        }
        return frames
    }

    private fun receive(key: javax.crypto.SecretKey, frames: List<ByteArray>, expectedSize: Long): Pair<Long, ByteArray> {
        val wire = ByteArrayOutputStream()
        DataOutputStream(wire).apply {
            frames.forEach { writeInt(it.size); write(it) }
            writeInt(-1)
        }
        val result = ByteArrayOutputStream()
        val received = TransferProtocol.receiveData(
            DataInputStream(ByteArrayInputStream(wire.toByteArray())), key, expectedSize, result, { true }
        ) { _, _, _ -> }
        return received to result.toByteArray()
    }

    @Test
    fun intactStreamRoundTrips() {
        val key = CryptoUtils.generateAesKey()
        val content = Random.nextBytes(TransferProtocol.CHUNK_SIZE * 2 + 123)
        val frames = encryptedStream(key, content)
        assertEquals(3, frames.size)
        val (received, bytes) = receive(key, frames, content.size.toLong())
        assertEquals(content.size.toLong(), received)
        assertContentEquals(content, bytes)
    }

    @Test
    fun reorderedBlocksAreRejected() {
        val key = CryptoUtils.generateAesKey()
        val content = Random.nextBytes(TransferProtocol.CHUNK_SIZE * 3)
        val frames = encryptedStream(key, content)
        val swapped = listOf(frames[1], frames[0], frames[2])
        assertFailsWith<SecurityException> { receive(key, swapped, content.size.toLong()) }
    }

    @Test
    fun droppedBlockIsDetected() {
        val key = CryptoUtils.generateAesKey()
        val content = Random.nextBytes(TransferProtocol.CHUNK_SIZE * 3)
        val frames = encryptedStream(key, content)
        // Bloc du milieu supprimé : le suivant n'a plus le bon numéro.
        assertFailsWith<SecurityException> { receive(key, listOf(frames[0], frames[2]), content.size.toLong()) }
        // Fin tronquée : le receveur voit qu'il manque des données.
        val (received, _) = receive(key, frames.dropLast(1), content.size.toLong())
        assertTrue(received < content.size)
    }

    @Test
    fun senderCannotSendMoreThanAnnounced() {
        val key = CryptoUtils.generateAesKey()
        val frames = encryptedStream(key, Random.nextBytes(1000))
        assertFailsWith<ProtocolException> { receive(key, frames, 10) }
    }

    @Test
    fun oversizedBlockLengthIsRefused() {
        val key = CryptoUtils.generateAesKey()
        val wire = ByteArrayOutputStream()
        DataOutputStream(wire).writeInt(Int.MAX_VALUE)
        assertFailsWith<ProtocolException> {
            TransferProtocol.receiveData(
                DataInputStream(ByteArrayInputStream(wire.toByteArray())), key, 1_000_000, ByteArrayOutputStream(), { true }
            ) { _, _, _ -> }
        }
    }

    @Test
    fun oversizedClipboardTextIsRefused() {
        val key = CryptoUtils.generateAesKey()
        val meta = "TEXT|${TransferProtocol.MAX_TEXT_BYTES + 1}".toByteArray()
        val frame = CryptoUtils.encryptChunk(meta, meta.size, key, counterAad(0))
        val wire = ByteArrayOutputStream()
        DataOutputStream(wire).apply { writeInt(frame.size); write(frame) }
        assertFailsWith<ProtocolException> {
            TransferProtocol.receiveMeta(DataInputStream(ByteArrayInputStream(wire.toByteArray())), key)
        }
    }

    @Test
    fun unansweredRequestExpires() {
        val gate = TransferProtocol.ApprovalGate()
        assertNull(gate.await(300) { true })
        val approved = TransferProtocol.ApprovalGate().apply { approve() }
        assertEquals(true, approved.await(300) { true })
        val rejected = TransferProtocol.ApprovalGate().apply { reject() }
        assertEquals(false, rejected.await(300) { true })
    }
}
