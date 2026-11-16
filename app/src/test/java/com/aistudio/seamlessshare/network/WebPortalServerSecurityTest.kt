package com.aistudio.seamlessshare.network

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.seamlessshare.data.StorageUtils
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Attaque le portail web par de vraies requêtes HTTP, comme un navigateur du réseau local.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebPortalServerSecurityTest {

    private val evilDeviceName = "<img src=x onerror=alert(1)>'\"\u0001"

    private lateinit var server: WebPortalServer
    private lateinit var pin: String
    private lateinit var sharedDir: File
    private lateinit var secretFile: File
    private var port = 0

    private class Response(val code: Int, val headers: Map<String?, List<String>>, val body: String) {
        fun header(name: String): String? =
            headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.joinToString("; ")
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        server = WebPortalServer(context, object : WebPortalServer.PortalCallback {
            override fun onUploadStart(fileName: String, fileSize: Long) {}
            override fun onUploadProgress(bytesTransferred: Long, totalBytes: Long) {}
            override fun onUploadComplete(fileName: String, savedPath: String) {}
            override fun onUploadError(error: String) {}
            override fun getDiscoveredDevices() = listOf(DiscoveryDevice(evilDeviceName, "192.168.1.50", 4242))
            override fun onDeviceRename(oldName: String, newName: String) {}
            override fun onClientsUpdated(clients: List<String>) {}
        })
        port = server.start(0)
        assertTrue("le portail doit démarrer", port > 0)
        pin = server.getPortalPin()!!

        sharedDir = StorageUtils.getPublicOutputDir("hello.txt")
        File(sharedDir, "hello.txt").writeText("hello")
        File(sharedDir, "evil.html").writeText("<script>alert(1)</script>")
        // Fichier hors du dossier partagé : ne doit jamais sortir par le portail.
        secretFile = File(sharedDir.parentFile, "secret.txt").apply { writeText("TOP-SECRET") }
    }

    @After
    fun tearDown() {
        server.stop()
        sharedDir.deleteRecursively()
        secretFile.delete()
    }

    private fun request(method: String, path: String, cookie: String? = null, body: String? = null): Response {
        val conn = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        if (cookie != null) conn.setRequestProperty("Cookie", cookie)
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = conn.responseCode
        val stream = if (code >= 400) conn.errorStream else conn.inputStream
        val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
        return Response(code, conn.headerFields, text)
    }

    /** Se connecte avec le bon PIN et renvoie le cookie de session. */
    private fun login(): String {
        val response = request("POST", "/login", body = "pin=$pin")
        assertEquals(303, response.code)
        val setCookie = response.header("Set-Cookie")
        assertNotNull("un cookie de session doit être remis", setCookie)
        return setCookie!!.substringBefore(";")
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    @Test
    fun pinHasSixDigits() {
        assertTrue(pin.matches(Regex("\\d{6}")))
    }

    @Test
    fun everythingIsRefusedWithoutSession() {
        assertEquals(401, request("GET", "/api/files").code)
        assertEquals(401, request("GET", "/api/devices").code)
        assertEquals(401, request("GET", "/download?file=hello.txt").code)
        assertEquals(401, request("POST", "/upload?filename=x.txt", body = "data").code)
        assertFalse(File(sharedDir, "x.txt").exists())
    }

    @Test
    fun pinInUrlNoLongerGrantsAccess() {
        assertEquals(401, request("GET", "/api/files?pin=$pin").code)
        val home = request("GET", "/?pin=$pin")
        assertNull(home.header("Set-Cookie"))
        assertFalse("la page du portail ne doit pas s'afficher", home.body.contains("Upload Files to Phone"))
    }

    @Test
    fun correctPinOpensSessionWithoutExposingPin() {
        val response = request("POST", "/login", body = "pin=$pin")
        assertEquals(303, response.code)
        val setCookie = response.header("Set-Cookie")!!
        assertTrue(setCookie.contains("${WebPortalServer.SESSION_COOKIE}="))
        assertTrue(setCookie.contains("HttpOnly"))
        assertTrue(setCookie.contains("SameSite=Strict"))
        assertFalse("le PIN ne doit pas être stocké dans le cookie", setCookie.contains(pin))

        val files = request("GET", "/api/files", cookie = setCookie.substringBefore(";"))
        assertEquals(200, files.code)
        assertTrue(files.body.contains("hello.txt"))
    }

    @Test
    fun forgedSessionCookieIsRefused() {
        assertEquals(401, request("GET", "/api/files", cookie = "${WebPortalServer.SESSION_COOKIE}=deadbeef").code)
        assertEquals(401, request("GET", "/api/files", cookie = "portal_pin=$pin").code)
    }

    @Test
    fun downloadCannotEscapeSharedFolder() {
        val session = login()

        val legit = request("GET", "/download?file=hello.txt", cookie = session)
        assertEquals(200, legit.code)
        assertEquals("hello", legit.body)

        val attempts = listOf(
            "../secret.txt",
            "..\\secret.txt",
            "subdir/../../secret.txt",
            secretFile.absolutePath
        )
        for (attempt in attempts) {
            val response = request("GET", "/download?file=${enc(attempt)}", cookie = session)
            assertEquals("tentative « $attempt »", 404, response.code)
            assertFalse("tentative « $attempt »", response.body.contains("TOP-SECRET"))
        }
    }

    @Test
    fun uploadCannotEscapeSharedFolder() {
        val session = login()
        val response = request("POST", "/upload?filename=${enc("../escaped.txt")}", cookie = session, body = "data")
        assertEquals(200, response.code)
        assertFalse(File(sharedDir.parentFile, "escaped.txt").exists())
        assertTrue(File(sharedDir, "escaped.txt").exists())

        assertEquals(400, request("POST", "/upload?filename=..", cookie = session, body = "data").code)
    }

    @Test
    fun repeatedWrongPinsLockLoginEvenForCorrectPin() {
        val wrongPin = if (pin == "000000") "111111" else "000000"
        repeat(WebPortalServer.MAX_FAILURES_PER_IP) {
            assertEquals(401, request("POST", "/login", body = "pin=$wrongPin").code)
        }
        val locked = request("POST", "/login", body = "pin=$pin")
        assertEquals(429, locked.code)
        assertNull(locked.header("Set-Cookie"))
    }

    @Test
    fun noCorsHeaderIsSent() {
        val session = login()
        assertNull(request("GET", "/api/files", cookie = session).header("Access-Control-Allow-Origin"))
        assertNull(request("GET", "/download?file=hello.txt", cookie = session).header("Access-Control-Allow-Origin"))
        assertNull(request("OPTIONS", "/api/files").header("Access-Control-Allow-Origin"))
        assertNull(request("GET", "/").header("Access-Control-Allow-Origin"))
    }

    @Test
    fun hostileDeviceNameStaysData() {
        val session = login()

        val devices = request("GET", "/api/devices", cookie = session)
        assertEquals(200, devices.code)
        val name = JSONObject(devices.body).getJSONArray("discovered").getJSONObject(0).getString("name")
        assertEquals(evilDeviceName, name)

        val page = request("GET", "/", cookie = session).body
        assertTrue(page.contains("Upload Files to Phone"))
        assertFalse("le nom ne doit plus être injecté dans un onclick", page.contains("onclick=\"renameDevice("))
        assertFalse(page.contains("{dev.name}"))
    }

    @Test
    fun sharedHtmlFileIsViewedSandboxed() {
        val session = login()
        val response = request("GET", "/download?file=evil.html&mode=view", cookie = session)
        assertEquals(200, response.code)
        assertEquals("sandbox", response.header("Content-Security-Policy"))
        assertEquals("nosniff", response.header("X-Content-Type-Options"))
    }
}
