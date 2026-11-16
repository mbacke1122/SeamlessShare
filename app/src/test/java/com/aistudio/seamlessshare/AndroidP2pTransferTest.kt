package com.aistudio.seamlessshare

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.aistudio.seamlessshare.data.StorageUtils
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.Socket
import java.nio.ByteBuffer
import java.security.KeyPair
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Transferts P2P réels sur 127.0.0.1 avec les classes Android (TransferServer / TransferClient).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidP2pTransferTest {

    companion object {
        private val receiverKeys: KeyPair by lazy { CryptoUtils.generateRsaKeyPair() }
        private val senderKeys: KeyPair by lazy { CryptoUtils.generateRsaKeyPair() }
    }

    private class Recorder(private val decision: Boolean?) : TransferServer.TransferCallback {
        val codes = CopyOnWriteArrayList<String>()
        val completed = LinkedBlockingQueue<String>()
        val errors = LinkedBlockingQueue<String>()
        override fun onHandshakeComplete(peerName: String, peerIp: String, verificationCode: String, onApprove: () -> Unit, onReject: () -> Unit) {
            codes.add(verificationCode)
            when (decision) {
                true -> onApprove()
                false -> onReject()
                null -> Unit
            }
        }
        override fun onTransferStart(fileName: String, fileSize: Long, isText: Boolean) {}
        override fun onProgress(bytesTransferred: Long, totalBytes: Long, speedMbps: Float, etaSeconds: Long) {}
        override fun onComplete(savedPath: String?) { completed.add(savedPath ?: "") }
        override fun onError(error: String) { errors.add(error) }
    }

    private lateinit var context: Context
    private lateinit var server: TransferServer
    private val receiver = Recorder(decision = true)
    private val sender = Recorder(decision = true)
    private var port = 0

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        server = TransferServer(context, receiverKeys, receiver)
        port = runBlocking { server.start() }
        assertTrue(port > 0)
    }

    @After
    fun tearDown() {
        server.stop()
    }

    @Test
    fun fileSentByAndroidClientArrivesIntact() {
        val payload = Random.nextBytes(200_000)
        val source = File(context.cacheDir, "source.bin").apply { writeBytes(payload) }
        val uri = Uri.fromFile(source)
        Shadows.shadowOf(context.contentResolver).registerInputStream(uri, source.inputStream())

        val client = TransferClient(context, senderKeys, sender)
        runBlocking { client.sendFile("127.0.0.1", port, uri, "rapport.bin", payload.size.toLong()) }

        val saved = receiver.completed.poll(10, TimeUnit.SECONDS)
        assertNotNull("le receveur doit terminer le transfert", saved)
        assertArrayEquals(payload, File(saved!!).readBytes())
        assertEquals("les deux appareils doivent afficher le même code", receiver.codes.single(), sender.codes.single())
        assertTrue(sender.codes.single().matches(Regex("\\d{6}")))
        assertNotNull(sender.completed.poll(5, TimeUnit.SECONDS))
        assertTrue(sender.errors.isEmpty())
    }

    @Test
    fun clipboardTextSentByAndroidClientReachesClipboard() {
        val text = "Bonjour — texte accentué é à ü 你好"
        val client = TransferClient(context, senderKeys, sender)
        runBlocking { client.sendClipboardText("127.0.0.1", port, text) }

        assertNotNull(receiver.completed.poll(10, TimeUnit.SECONDS))
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(text, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    fun nothingIsSentWhenSenderDoesNotConfirmTheCode() {
        val payload = Random.nextBytes(50_000)
        val source = File(context.cacheDir, "secret.bin").apply { writeBytes(payload) }
        val uri = Uri.fromFile(source)
        Shadows.shadowOf(context.contentResolver).registerInputStream(uri, source.inputStream())

        // L'utilisateur voit un code différent et annule, alors que le receveur a déjà accepté.
        val cancellingSender = Recorder(decision = false)
        val client = TransferClient(context, senderKeys, cancellingSender)
        runBlocking { client.sendFile("127.0.0.1", port, uri, "secret.bin", payload.size.toLong()) }

        assertNotNull("le receveur doit être prévenu", receiver.errors.poll(10, TimeUnit.SECONDS))
        assertTrue(receiver.completed.isEmpty())
        assertFalse(File(StorageUtils.getPublicOutputDir("secret.bin"), "secret.bin").exists())
        assertTrue("annuler n'est pas une erreur pour l'émetteur", cancellingSender.errors.isEmpty())
        assertTrue(cancellingSender.completed.isEmpty())
    }

    @Test
    fun maliciousFileNameStaysInsideSharedFolder() {
        val socket = Socket("127.0.0.1", port).apply { soTimeout = 10_000 }
        socket.use {
            val dataIn = DataInputStream(socket.getInputStream())
            val dataOut = DataOutputStream(socket.getOutputStream())
            val session = TransferProtocol.handshakeAsSender(dataIn, dataOut, "attaquant", senderKeys)
            assertTrue(TransferProtocol.readApproval(dataIn))
            val key = TransferProtocol.sendSessionKey(dataOut, session, senderKeys)
            // Métadonnées brutes, que le vrai client n'enverrait jamais.
            val meta = "FILE|4|../../../escape.txt".toByteArray()
            val frame = CryptoUtils.encryptChunk(meta, meta.size, key, ByteBuffer.allocate(8).putLong(0).array())
            dataOut.writeInt(frame.size)
            dataOut.write(frame)
            TransferProtocol.sendData(dataOut, key, ByteArrayInputStream("data".toByteArray()), 4) { _, _, _ -> }
            try { dataIn.read() } catch (_: Exception) {}
        }

        val saved = receiver.completed.poll(10, TimeUnit.SECONDS)
        assertNotNull(saved)
        val sharedDir = StorageUtils.getPublicOutputDir("escape.txt")
        assertEquals(File(sharedDir, "escape.txt").canonicalPath, File(saved!!).canonicalPath)
        assertFalse(File(sharedDir.parentFile, "escape.txt").exists())
        assertFalse(File(sharedDir.parentFile!!.parentFile, "escape.txt").exists())
    }
}
