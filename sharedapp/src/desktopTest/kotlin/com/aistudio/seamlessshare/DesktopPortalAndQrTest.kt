package com.aistudio.seamlessshare

import com.aistudio.seamlessshare.network.ConnectionLink
import com.aistudio.seamlessshare.viewmodel.DesktopTransferViewModel
import com.aistudio.seamlessshare.viewmodel.PORTAL_PEER
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class DesktopPortalAndQrTest {

    // ------------------------------------------------------------------ Lien de connexion (QR)

    @Test
    fun connectionLinkRoundTrips() {
        val link = ConnectionLink.build("192.168.1.20", 53817, "PC de Marie & Co")
        assertTrue(link.startsWith("seamlessshare://connect?"))
        val device = ConnectionLink.parse(link)
        assertNotNull(device)
        assertEquals("192.168.1.20", device.ip)
        assertEquals(53817, device.port)
        assertEquals("PC de Marie & Co", device.name)
    }

    @Test
    fun invalidConnectionLinksAreRejected() {
        assertNull(ConnectionLink.parse("https://example.com/?host=1.2.3.4&port=80"))
        assertNull(ConnectionLink.parse("seamlessshare://connect?host=999.1.1.1&port=80"))
        assertNull(ConnectionLink.parse("seamlessshare://connect?host=192.168.1.2&port=70000"))
        assertNull(ConnectionLink.parse("seamlessshare://connect?host=evil.example.com&port=80"))
        assertNull(ConnectionLink.parse("n'importe quoi"))
        // Nom absent : on affiche l'adresse.
        assertEquals("10.0.0.5", ConnectionLink.parse("seamlessshare://connect?host=10.0.0.5&port=4000")?.name)
    }

    // ------------------------------------------------------------------ Portail web desktop

    private lateinit var originalHome: String
    private lateinit var home: File
    private lateinit var vm: DesktopTransferViewModel
    private var port = 0

    @BeforeTest
    fun setUp() {
        originalHome = System.getProperty("user.home")
        home = Files.createTempDirectory("portal_home").toFile()
        System.setProperty("user.home", home.absolutePath)
        vm = DesktopTransferViewModel()
    }

    @AfterTest
    fun tearDown() {
        vm.close()
        System.setProperty("user.home", originalHome)
        home.deleteRecursively()
    }

    private class Response(val code: Int, val headers: Map<String?, List<String>>, val body: String) {
        fun header(name: String) = headers.entries.firstOrNull { it.key.equals(name, true) }?.value?.firstOrNull()
    }

    private fun request(method: String, path: String, cookie: String? = null, body: ByteArray? = null): Response {
        val conn = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        if (cookie != null) conn.setRequestProperty("Cookie", cookie)
        if (body != null) {
            conn.doOutput = true
            conn.outputStream.use { it.write(body) }
        }
        val code = conn.responseCode
        val text = (if (code >= 400) conn.errorStream else conn.inputStream)?.use { it.readBytes().decodeToString() } ?: ""
        return Response(code, conn.headerFields, text)
    }

    private fun openPortal(): String {
        vm.toggleWebPortal()
        assertTrue(vm.isWebPortalActive.value, "le portail doit s'ouvrir")
        port = vm.webPortalPort.value
        val path = vm.webPortalAccessPath.value ?: fail("lien d'accès absent")
        val response = request("GET", path)
        assertEquals(303, response.code, "le lien du QR code doit ouvrir une session")
        return response.header("Set-Cookie")!!.substringBefore(";")
    }

    @Test
    fun onlyExplicitlySharedFilesAreDownloadable() {
        val shared = File(home, "presentation.pdf").apply { writeText("contenu partagé") }
        val receiveDir = vm.receiveDirectory.apply { mkdirs() }
        File(receiveDir, "prive.txt").writeText("ne doit pas sortir")
        assertEquals(0, vm.addSharedFiles(listOf(shared.absolutePath)))

        val session = openPortal()
        val files = request("GET", "/api/files", cookie = session).body
        assertTrue(files.contains("presentation.pdf"))
        assertFalse(files.contains("prive.txt"), "le dossier de réception n'est pas exposé")

        assertEquals("contenu partagé", request("GET", "/download?file=presentation.pdf", cookie = session).body)
        assertEquals(404, request("GET", "/download?file=prive.txt", cookie = session).code)
        assertEquals(404, request("GET", "/download?file=" + URLEncoder.encode(shared.absolutePath, "UTF-8"), cookie = session).code)

        vm.removeSharedFile(vm.sharedFiles.value.single())
        assertEquals(404, request("GET", "/download?file=presentation.pdf", cookie = session).code)
    }

    @Test
    fun foldersAreNotShared() {
        val folder = File(home, "dossier").apply { mkdirs() }
        assertEquals(1, vm.addSharedFiles(listOf(folder.absolutePath)))
        assertTrue(vm.sharedFiles.value.isEmpty())
    }

    @Test
    fun browserUploadLandsInReceiveFolderAndHistory() {
        val session = openPortal()
        val response = request("POST", "/upload?filename=photo.jpg", cookie = session, body = "image".toByteArray())
        assertEquals(200, response.code)

        val saved = File(vm.receiveDirectory, "photo.jpg")
        assertEquals("image", saved.readText())
        val entry = vm.transferHistory.value.firstOrNull { it.fileName == "photo.jpg" && it.peerName == PORTAL_PEER }
        assertNotNull(entry, "l'envoi du navigateur doit apparaître dans l'historique")
        assertEquals(saved.absolutePath, entry.localPath)
    }

    @Test
    fun closingThePortalInvalidatesTheQrLink() {
        openPortal()
        val oldPath = vm.webPortalAccessPath.value!!
        vm.toggleWebPortal()
        assertFalse(vm.isWebPortalActive.value)
        assertNull(vm.webPortalAccessPath.value)

        vm.toggleWebPortal()
        port = vm.webPortalPort.value
        val reused = request("GET", oldPath)
        assertNull(reused.header("Set-Cookie"), "un ancien QR code ne doit plus donner accès")
    }
}
