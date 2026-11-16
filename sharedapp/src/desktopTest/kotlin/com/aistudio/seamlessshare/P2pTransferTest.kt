package com.aistudio.seamlessshare

import com.aistudio.seamlessshare.viewmodel.DesktopTransferViewModel
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Transfert P2P réel entre deux ViewModels desktop sur 127.0.0.1 :
 * handshake, validation du code des deux côtés, chiffrement, écriture du fichier.
 */
class P2pTransferTest {

    private lateinit var originalHome: String
    private lateinit var fakeHome: File
    private lateinit var downloads: File
    private lateinit var source: File
    private lateinit var payload: ByteArray

    @BeforeTest
    fun setUp() {
        // Le serveur écrit dans <user.home>/Downloads/SeamlessShare : on redirige vers un dossier temporaire.
        originalHome = System.getProperty("user.home")
        fakeHome = Files.createTempDirectory("seamless_home").toFile()
        System.setProperty("user.home", fakeHome.absolutePath)
        downloads = File(fakeHome, "Downloads/SeamlessShare")

        payload = Random.nextBytes(300_000)
        source = File(Files.createTempDirectory("seamless_src").toFile(), "p2p-test.bin")
        source.writeBytes(payload)
    }

    @AfterTest
    fun tearDown() {
        System.setProperty("user.home", originalHome)
    }

    private fun waitFor(what: String, timeoutMs: Long = 30_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) fail("Délai dépassé : $what")
            Thread.sleep(50)
        }
    }

    private fun receivedFiles(): List<File> = downloads.listFiles()?.toList() ?: emptyList()

    /** Lance l'envoi et attend que les deux côtés affichent le code. */
    private fun startTransfer(): Pair<DesktopTransferViewModel, DesktopTransferViewModel> {
        val receiver = DesktopTransferViewModel()
        val sender = DesktopTransferViewModel()
        waitFor("démarrage du serveur du receveur") { receiver.activeServerPort.value > 0 }

        sender.sendFile("127.0.0.1", receiver.activeServerPort.value, source.absolutePath)

        waitFor("demande reçue par le receveur") { receiver.activeTransfer.value.verificationCode != null }
        waitFor("code affiché chez l'émetteur") { sender.activeTransfer.value.status == "AWAITING_CODE_CONFIRMATION" }
        return sender to receiver
    }

    @Test
    fun fileArrivesIntactOnceBothSidesValidateTheCode() {
        val (sender, receiver) = startTransfer()

        val incoming = receiver.activeTransfer.value
        assertEquals("RECEIVE", incoming.direction)
        assertEquals("AWAITING_APPROVAL", incoming.status, "le receveur doit voir Accepter/Refuser")
        assertEquals(incoming.verificationCode, sender.activeTransfer.value.verificationCode)

        // Le receveur accepte en premier : rien ne doit partir tant que l'émetteur n'a pas confirmé.
        receiver.approveIncomingTransfer()
        Thread.sleep(1000)
        assertTrue(receivedFiles().all { it.length() == 0L }, "aucune donnée ne doit arriver avant la confirmation de l'émetteur")
        assertFalse(receiver.activeTransfer.value.status == "COMPLETED")

        sender.confirmOutgoingCode()

        waitFor("fin du transfert côté receveur") { receiver.activeTransfer.value.status == "COMPLETED" }
        val saved = File(receiver.activeTransfer.value.localSavedPath ?: fail("chemin de sauvegarde absent"))
        assertTrue(saved.startsWith(fakeHome), "le fichier doit être écrit dans le dossier de test")
        assertContentEquals(payload, saved.readBytes())
        waitFor("fin du transfert côté émetteur") { sender.activeTransfer.value.status == "COMPLETED" }
    }

    @Test
    fun fileArrivesWhenSenderConfirmsBeforeReceiverAccepts() {
        val (sender, receiver) = startTransfer()

        sender.confirmOutgoingCode()
        assertEquals("AWAITING_REMOTE_APPROVAL", sender.activeTransfer.value.status)
        Thread.sleep(500)
        assertTrue(receivedFiles().isEmpty(), "rien ne doit arriver avant l'accord du receveur")

        receiver.approveIncomingTransfer()

        waitFor("fin du transfert côté receveur") { receiver.activeTransfer.value.status == "COMPLETED" }
        assertContentEquals(payload, File(receiver.activeTransfer.value.localSavedPath!!).readBytes())
    }

    @Test
    fun senderCancelClosesTheRequestOnTheReceiver() {
        val (sender, receiver) = startTransfer()

        sender.cancelOutgoingTransfer()

        assertEquals("IDLE", sender.activeTransfer.value.status)
        waitFor("le receveur est prévenu de l'annulation", 10_000) { receiver.activeTransfer.value.status == "FAILED" }
        assertTrue(receiver.activeTransfer.value.errorMessage!!.contains("annulé"))
        assertTrue(receivedFiles().isEmpty())
    }

    @Test
    fun receiverRefusalIsReportedToSenderWithoutWaitingForConfirmation() {
        val (sender, receiver) = startTransfer()

        receiver.rejectIncomingTransfer()

        waitFor("l'émetteur apprend le refus", 10_000) { sender.activeTransfer.value.status == "FAILED" }
        assertTrue(sender.activeTransfer.value.errorMessage!!.contains("refusé"))
        // Un refus n'est pas une erreur pour celui qui refuse.
        Thread.sleep(300)
        assertEquals("IDLE", receiver.activeTransfer.value.status)
        assertTrue(receivedFiles().isEmpty())
    }

    @Test
    fun cancellingMidTransferStopsBothSidesAndLeavesNoPartialFile() {
        // Fichier assez gros pour être annulé en cours de route (créé sans écrire ses octets).
        val big = File(source.parentFile, "gros-fichier.bin")
        java.io.RandomAccessFile(big, "rw").use { it.setLength(600L * 1024 * 1024) }
        try {
            val receiver = DesktopTransferViewModel()
            val sender = DesktopTransferViewModel()
            waitFor("démarrage du serveur du receveur") { receiver.activeServerPort.value > 0 }
            sender.sendFile("127.0.0.1", receiver.activeServerPort.value, big.absolutePath)
            waitFor("demande reçue") { receiver.activeTransfer.value.status == "AWAITING_APPROVAL" }
            waitFor("code affiché chez l'émetteur") { sender.activeTransfer.value.status == "AWAITING_CODE_CONFIRMATION" }
            receiver.approveIncomingTransfer()
            sender.confirmOutgoingCode()

            waitFor("des données commencent à arriver") { receiver.activeTransfer.value.bytesTransferred > 0 }
            sender.cancelActiveTransfer()

            assertEquals("IDLE", sender.activeTransfer.value.status)
            waitFor("le receveur voit l'interruption", 10_000) { receiver.activeTransfer.value.status == "FAILED" }
            Thread.sleep(500)
            assertEquals("IDLE", sender.activeTransfer.value.status, "l'erreur due à l'annulation ne doit pas réapparaître")
            assertTrue(receivedFiles().isEmpty(), "le fichier partiel doit être supprimé")
        } finally {
            big.delete()
        }
    }

    @Test
    fun severalFilesArriveAsOneArchive() {
        val dir = source.parentFile
        val first = File(dir, "a.txt").apply { writeText("premier") }
        val second = File(dir, "b.txt").apply { writeText("second") }
        val receiver = DesktopTransferViewModel()
        val sender = DesktopTransferViewModel()
        waitFor("démarrage du serveur du receveur") { receiver.activeServerPort.value > 0 }

        sender.sendFiles("127.0.0.1", receiver.activeServerPort.value, listOf(first.absolutePath, second.absolutePath))
        waitFor("demande reçue") { receiver.activeTransfer.value.status == "AWAITING_APPROVAL" }
        waitFor("code affiché chez l'émetteur") { sender.activeTransfer.value.status == "AWAITING_CODE_CONFIRMATION" }
        receiver.approveIncomingTransfer()
        sender.confirmOutgoingCode()
        waitFor("fin du transfert") { receiver.activeTransfer.value.status == "COMPLETED" }

        val archive = File(receiver.activeTransfer.value.localSavedPath!!)
        assertEquals("2 éléments.zip", archive.name)
        java.util.zip.ZipFile(archive).use { zip ->
            assertEquals(setOf("a.txt", "b.txt"), zip.entries().toList().map { it.name }.toSet())
            assertEquals("premier", zip.getInputStream(zip.getEntry("a.txt")).readBytes().decodeToString())
        }
    }

    @Test
    fun impostorThatAcceptsByItselfGetsNothingUntilSenderConfirms() {
        // Un appareil qui se fait passer pour le destinataire et « accepte » tout seul.
        val impostorKeys = CryptoUtils.generateRsaKeyPair()
        val impostor = ServerSocket(0)
        val sender = DesktopTransferViewModel()
        try {
            sender.sendFile("127.0.0.1", impostor.localPort, source.absolutePath)

            impostor.accept().use { socket ->
                socket.soTimeout = 10_000
                val dataIn = DataInputStream(socket.getInputStream())
                val dataOut = DataOutputStream(socket.getOutputStream())
                TransferProtocol.handshakeAsReceiver(dataIn, dataOut, "Faux destinataire", impostorKeys)
                TransferProtocol.sendApproval(dataOut, true)

                waitFor("code affiché chez l'émetteur") { sender.activeTransfer.value.status == "AWAITING_CODE_CONFIRMATION" }

                // L'émetteur n'a pas confirmé : l'imposteur ne doit rien recevoir.
                socket.soTimeout = 1500
                assertFailsWith<SocketTimeoutException>("l'émetteur ne doit rien envoyer") { dataIn.read() }

                // L'utilisateur voit que le code ne correspond pas et annule : la connexion est fermée, sans données.
                sender.cancelOutgoingTransfer()
                socket.soTimeout = 5000
                assertEquals(-1, dataIn.read())
            }
        } finally {
            impostor.close()
        }
    }
}
