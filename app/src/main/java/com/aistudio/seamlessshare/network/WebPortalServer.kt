package com.aistudio.seamlessshare.network

import android.content.Context
import android.net.Uri
import android.util.Log
import com.aistudio.seamlessshare.network.DiscoveryDevice
import java.io.*
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors

class WebPortalServer(
    private val context: Context,
    private val callback: PortalCallback
) {
    private val tag = "WebPortalServer"
    private var serverSocket: ServerSocket? = null
    private var isRunning = false
    private val executor = Executors.newFixedThreadPool(4)
    private var portalPin: String? = null

    private val connectedClients = mutableSetOf<String>()

    // --- Authentification ---
    // Le PIN ne sert qu'à ouvrir une session : le navigateur reçoit ensuite un jeton aléatoire
    // en cookie, et le PIN ne circule plus (ni dans l'URL, ni dans le cookie).
    private val secureRandom = SecureRandom()
    private val sessions = mutableSetOf<String>()
    private class LoginAttempts(var failures: Int = 0, var lockedUntil: Long = 0L)
    private val failedLogins = mutableMapOf<String, LoginAttempts>()
    private var globalFailures = 0
    private var globalLockedUntil = 0L

    companion object {
        const val SESSION_COOKIE = "portal_session"
        const val MAX_FAILURES_PER_IP = 5
        // Plafond global : une limite par IP seule se contourne en changeant d'adresse.
        const val MAX_FAILURES_GLOBAL = 30
        const val LOCK_DURATION_MS = 5 * 60 * 1000L
        private const val MAX_LINE_LENGTH = 8192
        private const val MAX_HEADERS = 100
        private const val MAX_LOGIN_BODY = 256L
        private const val SOCKET_TIMEOUT_MS = 30_000
    }

    interface PortalCallback {
        fun onUploadStart(fileName: String, fileSize: Long)
        fun onUploadProgress(bytesTransferred: Long, totalBytes: Long)
        fun onUploadComplete(fileName: String, savedPath: String)
        fun onUploadError(error: String)
        fun getDiscoveredDevices(): List<DiscoveryDevice>
        fun onDeviceRename(oldName: String, newName: String)
        fun onClientsUpdated(clients: List<String>)
    }

    fun start(port: Int = 8080): Int {
        portalPin = secureRandom.nextInt(1_000_000).toString().padStart(6, '0')
        synchronized(sessions) { sessions.clear() }
        synchronized(failedLogins) {
            failedLogins.clear()
            globalFailures = 0
            globalLockedUntil = 0L
        }
        try {
            var currentPort = port
            var boundSuccess = false
            repeat(11) {
                try {
                    serverSocket = ServerSocket(currentPort)
                    boundSuccess = true
                    return@repeat
                } catch (_: Exception) {
                    Log.d(tag, "Port $currentPort already in use, trying next...")
                    currentPort++
                }
            }
            if (!boundSuccess) {
                serverSocket = ServerSocket(0) // Bind to any free port
            }
            val boundPort = serverSocket?.localPort ?: -1
            isRunning = true

            Thread {
                while (isRunning) {
                    try {
                        val socket = serverSocket?.accept() ?: break
                        executor.execute {
                            handleConnection(socket)
                        }
                    } catch (e: Exception) {
                        if (isRunning) {
                            Log.e(tag, "Error accepting socket: ${e.message}")
                        }
                    }
                }
            }.start()

            Log.d(tag, "Web Portal Server started on port $boundPort")
            return boundPort
        } catch (e: Throwable) {
            Log.e(tag, "Failed to start Web Portal server: ${e.message}", e)
            callback.onUploadError("Failed to start server: ${e.message}")
        }
        return -1
    }

    fun stop() {
        isRunning = false
        portalPin = null
        synchronized(sessions) { sessions.clear() }
        try {
            serverSocket?.close()
            Log.d(tag, "Web Portal Server stopped.")
        } catch (e: Exception) {
            Log.e(tag, "Error stopping server: ${e.message}")
        }
        serverSocket = null
    }

    fun getPortalPin(): String? = portalPin

    private fun handleConnection(socket: Socket) {
        try {
            val clientIp = socket.inetAddress.hostAddress ?: "Unknown"
            // Sans délai de lecture, 4 connexions muettes suffisent à bloquer le portail.
            socket.soTimeout = SOCKET_TIMEOUT_MS

            val ins = socket.getInputStream()
            val out = socket.getOutputStream()

            val requestLine = readLine(ins)
            if (requestLine == null) {
                socket.close()
                return
            }

            val parts = requestLine.split(" ")
            if (parts.size < 2) {
                sendTextResponse(out, "400 Bad Request", "text/plain", "Bad Request")
                socket.close()
                return
            }

            val method = parts[0].uppercase()
            val fullUri = parts[1]

            // Parse headers
            val headers = mutableMapOf<String, String>()
            var contentLength = 0L
            var headerCount = 0
            while (true) {
                val line = readLine(ins) ?: break
                if (line.isEmpty()) break
                if (++headerCount > MAX_HEADERS) throw IOException("Too many headers")
                val idx = line.indexOf(':')
                if (idx != -1) {
                    val key = line.substring(0, idx).trim().lowercase()
                    val value = line.substring(idx + 1).trim()
                    headers[key] = value
                    if (key == "content-length") {
                        contentLength = value.toLongOrNull() ?: 0L
                    }
                }
            }

            // Pas de CORS : la page du portail est servie par ce même serveur, et aucun
            // autre site ne doit pouvoir lire ses réponses.

            val (path, query) = if (fullUri.contains("?")) {
                val split = fullUri.split("?", limit = 2)
                Pair(split[0], split[1])
            } else {
                Pair(fullUri, "")
            }

            val queryParams = mutableMapOf<String, String>()
            if (query.isNotEmpty()) {
                query.split("&").forEach { param ->
                    val kv = param.split("=", limit = 2)
                    if (kv.size == 2) {
                        queryParams[kv[0]] = URLDecoder.decode(kv[1], "UTF-8")
                    } else if (kv.size == 1) {
                        queryParams[kv[0]] = ""
                    }
                }
            }

            // Contrôle de session : seul le jeton remis après un PIN correct donne accès.
            val sessionToken = headers["cookie"]?.split(";")
                ?.map { it.trim() }
                ?.find { it.startsWith("$SESSION_COOKIE=") }
                ?.substringAfter("=")
            val isAuthorized = sessionToken != null && synchronized(sessions) { sessionToken in sessions }
            val phoneModel = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()

            if (!isAuthorized) {
                when {
                    method == "POST" && path == "/login" ->
                        handleLogin(ins, out, clientIp, contentLength, phoneModel)
                    method == "GET" && (path == "/" || path == "/index.html") ->
                        sendTextResponse(out, "200 OK", "text/html; charset=utf-8", getLoginPage(phoneModel))
                    else ->
                        sendTextResponse(out, "401 Unauthorized", "text/plain", "Unauthorized")
                }
                socket.close()
                return
            }

            synchronized(connectedClients) {
                if (connectedClients.add(clientIp)) {
                    callback.onClientsUpdated(connectedClients.toList())
                }
            }

            when (method) {
                "GET" -> {
                    when (path) {
                        "/", "/index.html" -> {
                            val html = getHtmlTemplate(phoneModel)
                            sendTextResponse(out, "200 OK", "text/html; charset=utf-8", html)
                        }

                        "/api/files" -> {
                            val files = com.aistudio.seamlessshare.data.StorageUtils.getAllPublicFiles()

                            val jsonBuilder = StringBuilder("[")
                            files.forEachIndexed { index, file ->
                                jsonBuilder.append("{")
                                jsonBuilder.append("\"name\":\"${escapeJson(file.name)}\",")
                                jsonBuilder.append("\"size\":${file.length()}")
                                jsonBuilder.append("}")
                                if (index < files.size - 1) {
                                    jsonBuilder.append(",")
                                }
                            }
                            jsonBuilder.append("]")
                            sendTextResponse(out, "200 OK", "application/json; charset=utf-8", jsonBuilder.toString())
                        }

                        "/api/devices" -> {
                            val devices = callback.getDiscoveredDevices()
                            val connected = synchronized(connectedClients) { connectedClients.toList() }
                            val clientIp = socket.inetAddress.hostAddress ?: ""

                            val jsonBuilder = StringBuilder("{")
                            jsonBuilder.append("\"your_ip\":\"${escapeJson(clientIp)}\",")
                            jsonBuilder.append("\"discovered\":[")
                            devices.forEachIndexed { index, device ->
                                jsonBuilder.append("{")
                                jsonBuilder.append("\"name\":\"${escapeJson(device.name)}\",")
                                jsonBuilder.append("\"ip\":\"${escapeJson(device.ip)}\"")
                                jsonBuilder.append("}")
                                if (index < devices.size - 1) jsonBuilder.append(",")
                            }
                            jsonBuilder.append("],")
                            jsonBuilder.append("\"connected_browsers\":[")
                            connected.forEachIndexed { index, ip ->
                                jsonBuilder.append("\"${escapeJson(ip)}\"")
                                if (index < connected.size - 1) jsonBuilder.append(",")
                            }
                            jsonBuilder.append("]")
                            jsonBuilder.append("}")
                            sendTextResponse(out, "200 OK", "application/json; charset=utf-8", jsonBuilder.toString())
                        }

                        "/download" -> {
                            val requestedFile = queryParams["file"] ?: ""
                            if (requestedFile.isEmpty()) {
                                sendTextResponse(out, "400 Bad Request", "text/plain", "Missing file parameter")
                            } else {
                                val file = com.aistudio.seamlessshare.data.StorageUtils.findPublicFile(requestedFile)
                                if (file != null && file.exists()) {
                                    val mode = queryParams["mode"]
                                    sendFileResponse(out, file, mode)
                                } else {
                                    sendTextResponse(out, "404 Not Found", "text/plain", "File Not Found")
                                }
                            }
                        }

                        else -> sendTextResponse(out, "404 Not Found", "text/plain", "Not Found")
                    }
                }

                "POST" -> {
                    when (path) {
                        // Déjà connecté (formulaire renvoyé) : retour à l'accueil.
                        "/login" -> sendTextResponse(out, "303 See Other", "text/plain", "", "Location: /\r\n")

                        "/api/rename_device" -> {
                            val oldName = queryParams["old"] ?: ""
                            val newName = queryParams["new"] ?: ""
                            if (oldName.isNotEmpty() && newName.isNotEmpty()) {
                                callback.onDeviceRename(oldName, newName)
                                sendTextResponse(out, "200 OK", "text/plain", "OK")
                            } else {
                                sendTextResponse(out, "400 Bad Request", "text/plain", "Missing params")
                            }
                        }

                        "/upload" -> {
                            val rawFilename = queryParams["filename"] ?: "web_upload_${System.currentTimeMillis()}"
                            val cleanFilename = File(rawFilename).name
                            if (cleanFilename.isBlank() || cleanFilename == "." || cleanFilename == "..") {
                                sendTextResponse(out, "400 Bad Request", "text/plain", "Invalid filename")
                                return
                            }

                            callback.onUploadStart(cleanFilename, contentLength)

                            val outputDir = com.aistudio.seamlessshare.data.StorageUtils.getPublicOutputDir(cleanFilename)
                            val targetFile = File(outputDir, cleanFilename)

                            var fileOut: FileOutputStream? = null
                            try {
                                fileOut = FileOutputStream(targetFile)
                                val buffer = ByteArray(65536)
                                var totalBytesReceived = 0L
                                while (totalBytesReceived < contentLength) {
                                    val toRead = minOf(buffer.size.toLong(), contentLength - totalBytesReceived).toInt()
                                    val r = ins.read(buffer, 0, toRead)
                                    if (r == -1) break
                                    fileOut.write(buffer, 0, r)
                                    totalBytesReceived += r
                                    callback.onUploadProgress(totalBytesReceived, contentLength)
                                }
                                fileOut.flush()
                                fileOut.close()
                                fileOut = null

                                com.aistudio.seamlessshare.data.StorageUtils.scanSavedFile(context, targetFile)
                                callback.onUploadComplete(cleanFilename, targetFile.absolutePath)
                                sendTextResponse(out, "200 OK", "text/plain", "Upload Successful")
                            } catch (e: Exception) {
                                fileOut?.close()
                                Log.e(tag, "Error writing uploaded file: ${e.message}")
                                callback.onUploadError(e.message ?: "Upload write failure")
                                sendTextResponse(out, "500 Internal Server Error", "text/plain", "Upload Failed: ${e.message}")
                            }
                        }

                        else -> sendTextResponse(out, "404 Not Found", "text/plain", "Not Found")
                    }
                }

                else -> {
                    sendTextResponse(out, "404 Not Found", "text/plain", "Not Found")
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "Connection handler error: ${e.message}")
        } finally {
            try {
                socket.close()
            } catch (_: Exception) {}
        }
    }

    private fun readLine(ins: InputStream): String? {
        val bos = ByteArrayOutputStream()
        while (true) {
            val b = ins.read()
            if (b == -1) {
                if (bos.size() == 0) return null
                break
            }
            if (b == '\n'.code) {
                break
            }
            if (b != '\r'.code) {
                if (bos.size() >= MAX_LINE_LENGTH) throw IOException("Header line too long")
                bos.write(b)
            }
        }
        return bos.toString("UTF-8")
    }

    private fun isLoginLocked(clientIp: String, now: Long): Boolean = synchronized(failedLogins) {
        now < globalLockedUntil || now < (failedLogins[clientIp]?.lockedUntil ?: 0L)
    }

    private fun recordLoginFailure(clientIp: String, now: Long) = synchronized(failedLogins) {
        if (failedLogins.size > 500) {
            failedLogins.entries.removeAll { it.value.lockedUntil < now }
        }
        val attempts = failedLogins.getOrPut(clientIp) { LoginAttempts() }
        attempts.failures++
        if (attempts.failures >= MAX_FAILURES_PER_IP) {
            attempts.failures = 0
            attempts.lockedUntil = now + LOCK_DURATION_MS
        }
        globalFailures++
        if (globalFailures >= MAX_FAILURES_GLOBAL) {
            globalFailures = 0
            globalLockedUntil = now + LOCK_DURATION_MS
        }
    }

    private fun handleLogin(ins: InputStream, out: OutputStream, clientIp: String, contentLength: Long, phoneModel: String) {
        val now = System.currentTimeMillis()
        // Vérifié avant de lire le PIN : une IP bloquée ne peut plus rien tester, même le bon code.
        if (isLoginLocked(clientIp, now)) {
            sendTextResponse(
                out, "429 Too Many Requests", "text/html; charset=utf-8",
                getLoginPage(phoneModel, "Too many attempts. Try again in a few minutes.")
            )
            return
        }
        if (contentLength !in 1..MAX_LOGIN_BODY) {
            sendTextResponse(out, "400 Bad Request", "text/plain", "Bad Request")
            return
        }

        val bodyBytes = ByteArray(contentLength.toInt())
        var read = 0
        while (read < bodyBytes.size) {
            val r = ins.read(bodyBytes, read, bodyBytes.size - read)
            if (r == -1) break
            read += r
        }
        val submittedPin = String(bodyBytes, 0, read, Charsets.UTF_8)
            .split("&")
            .map { it.split("=", limit = 2) }
            .find { it[0] == "pin" }
            ?.getOrNull(1)
            ?.let { URLDecoder.decode(it, "UTF-8").trim() }
            ?: ""

        val expectedPin = portalPin
        val pinMatches = expectedPin != null && MessageDigest.isEqual(
            submittedPin.toByteArray(Charsets.UTF_8),
            expectedPin.toByteArray(Charsets.UTF_8)
        )

        if (!pinMatches) {
            recordLoginFailure(clientIp, now)
            sendTextResponse(out, "401 Unauthorized", "text/html; charset=utf-8", getLoginPage(phoneModel, "Incorrect PIN."))
            return
        }

        synchronized(failedLogins) { failedLogins.remove(clientIp) }
        val tokenBytes = ByteArray(32)
        secureRandom.nextBytes(tokenBytes)
        val token = tokenBytes.joinToString("") { "%02x".format(it) }
        synchronized(sessions) { sessions.add(token) }

        // SameSite=Strict : un autre site ne peut pas faire agir le navigateur à la place de l'utilisateur.
        sendTextResponse(
            out, "303 See Other", "text/plain", "",
            "Location: /\r\nSet-Cookie: $SESSION_COOKIE=$token; Path=/; HttpOnly; SameSite=Strict\r\n"
        )
    }

    private fun sendTextResponse(out: OutputStream, status: String, contentType: String, content: String, extraHeaders: String = "") {
        try {
            val bytes = content.toByteArray(Charsets.UTF_8)
            val header = "HTTP/1.1 $status\r\n" +
                    "Content-Type: $contentType\r\n" +
                    "Content-Length: ${bytes.size}\r\n" +
                    "X-Content-Type-Options: nosniff\r\n" +
                    "X-Frame-Options: DENY\r\n" +
                    "Cache-Control: no-store\r\n" +
                    extraHeaders +
                    "Connection: close\r\n\r\n"
            out.write(header.toByteArray(Charsets.UTF_8))
            out.write(bytes)
            out.flush()
        } catch (e: Exception) {
            Log.e(tag, "Error writing text response: ${e.message}")
        }
    }

    private fun sendFileResponse(out: OutputStream, file: File, mode: String? = null) {
        var fis: FileInputStream? = null
        try {
            val ext = file.name.substringAfterLast('.', "").lowercase()
            val contentType = if (mode == "view") {
                when (ext) {
                    "png" -> "image/png"
                    "jpg", "jpeg" -> "image/jpeg"
                    "gif" -> "image/gif"
                    "webp" -> "image/webp"
                    "mp4" -> "video/mp4"
                    "webm" -> "video/webm"
                    "txt" -> "text/plain; charset=utf-8"
                    "html" -> "text/html; charset=utf-8"
                    "pdf" -> "application/pdf"
                    else -> "application/octet-stream"
                }
            } else {
                "application/octet-stream"
            }

            // Un nom de fichier ne doit pas pouvoir casser l'en-tête (guillemet, retour à la ligne).
            val headerSafeName = file.name.replace(Regex("[\"\\\\\\r\\n]"), "_")
            val disposition = if (mode == "view") "inline" else "attachment; filename=\"$headerSafeName\""
            // Un fichier HTML reçu d'un tiers s'afficherait sinon avec les droits du portail :
            // « sandbox » l'affiche sans exécuter ses scripts.
            val sandboxHeader = if (mode == "view" && ext == "html") "Content-Security-Policy: sandbox\r\n" else ""

            val header = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: $contentType\r\n" +
                    "Content-Disposition: $disposition\r\n" +
                    "Content-Length: ${file.length()}\r\n" +
                    "X-Content-Type-Options: nosniff\r\n" +
                    sandboxHeader +
                    "Connection: close\r\n\r\n"
            out.write(header.toByteArray(Charsets.UTF_8))

            fis = file.inputStream()
            val buffer = ByteArray(65536)
            var read: Int
            while (fis.read(buffer).also { read = it } != -1) {
                out.write(buffer, 0, read)
            }
            out.flush()
        } catch (e: Exception) {
            Log.e(tag, "Error sending file: ${e.message}")
        } finally {
            fis?.close()
        }
    }

    private fun escapeJson(str: String): String {
        val sb = StringBuilder(str.length + 8)
        for (c in str) {
            when {
                c == '\\' -> sb.append("\\\\")
                c == '"' -> sb.append("\\\"")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                // Tout autre caractère de contrôle rendrait le JSON invalide.
                c < ' ' -> sb.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun escapeHtml(str: String): String =
        str.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun getLoginPage(phoneName: String, errorMessage: String? = null): String {
        val errorHtml = if (errorMessage != null) "<p class=\"error\">${escapeHtml(errorMessage)}</p>" else ""
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>SeamlessShare - Login Required</title>
                <style>
                    body { background-color: #0F172A; color: white; font-family: sans-serif; display: flex; align-items: center; justify-content: center; height: 100vh; margin: 0; }
                    .login-card { background: #1E293B; padding: 40px; border-radius: 16px; text-align: center; box-shadow: 0 4px 20px rgba(0,0,0,0.3); width: 100%; max-width: 400px; }
                    h1 { color: #10B981; margin-bottom: 10px; }
                    p { color: #94A3B8; margin-bottom: 25px; }
                    input { background: #0F172A; border: 1px solid #334155; color: white; padding: 12px; border-radius: 8px; width: 100%; box-sizing: border-box; font-size: 1.2rem; text-align: center; letter-spacing: 4px; margin-bottom: 20px; }
                    button { background: #10B981; color: white; border: none; padding: 12px; border-radius: 8px; width: 100%; font-weight: bold; cursor: pointer; font-size: 1rem; }
                    button:hover { background: #059669; }
                    .error { color: #F87171; margin-bottom: 20px; }
                </style>
            </head>
            <body>
                <div class="login-card">
                    <h1>Seamless Share</h1>
                    <p>Security code required for <b>${escapeHtml(phoneName)}</b></p>
                    $errorHtml
                    <form action="/login" method="POST">
                        <input type="text" name="pin" placeholder="ENTER PIN" maxlength="6" inputmode="numeric" autocomplete="off" required autofocus>
                        <button type="submit">Access Portal</button>
                    </form>
                </div>
            </body>
            </html>
            """.trimIndent()
    }

    private fun getHtmlTemplate(phoneName: String): String {
        return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>SeamlessShare Desktop Portal</title>
            <style>
                :root {
                    --bg-primary: #0F172A;
                    --bg-secondary: #1E293B;
                    --brand-color: #10B981;
                    --text-primary: #F8FAFC;
                    --text-secondary: #94A3B8;
                    --accent-glow: rgba(16, 185, 129, 0.2);
                }
                * {
                    margin: 0;
                    padding: 0;
                    box-sizing: border-box;
                    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
                }
                body {
                    background-color: var(--bg-primary);
                    color: var(--text-primary);
                    min-height: 100vh;
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                    padding: 40px 20px;
                }
                header {
                    text-align: center;
                    margin-bottom: 40px;
                }
                h1 {
                    font-size: 2.5rem;
                    font-weight: 800;
                    letter-spacing: -0.05em;
                    margin-bottom: 10px;
                    background: linear-gradient(to right, #10B981, #34D399);
                    -webkit-background-clip: text;
                    -webkit-text-fill-color: transparent;
                }
                .tagline {
                    color: var(--text-secondary);
                    font-size: 1.1rem;
                }
                .device-badge {
                    display: inline-flex;
                    align-items: center;
                    background: var(--bg-secondary);
                    border: 1px solid rgba(255, 255, 255, 0.05);
                    padding: 6px 16px;
                    border-radius: 9999px;
                    margin-top: 15px;
                    font-size: 0.9rem;
                    color: #34D399;
                    font-weight: 600;
                }
                .device-badge::before {
                    content: '';
                    display: inline-block;
                    width: 8px;
                    height: 8px;
                    background-color: var(--brand-color);
                    border-radius: 50%;
                    margin-right: 8px;
                    box-shadow: 0 0 10px var(--brand-color);
                }
                .container {
                    width: 100%;
                    max-width: 800px;
                    display: grid;
                    grid-template-columns: 1fr;
                    gap: 30px;
                }
                .card {
                    background-color: var(--bg-secondary);
                    border: 1px solid rgba(255, 255, 255, 0.05);
                    border-radius: 16px;
                    padding: 30px;
                    box-shadow: 0 4px 20px rgba(0, 0, 0, 0.25);
                }
                h2 {
                    font-size: 1.4rem;
                    font-weight: 700;
                    margin-bottom: 20px;
                    display: flex;
                    align-items: center;
                    gap: 10px;
                }
                .dropzone {
                    border: 2px dashed rgba(16, 185, 129, 0.3);
                    background-color: rgba(16, 185, 129, 0.02);
                    border-radius: 12px;
                    padding: 40px;
                    text-align: center;
                    cursor: pointer;
                    transition: all 0.2s ease;
                }
                .dropzone:hover, .dropzone.dragover {
                    border-color: var(--brand-color);
                    background-color: rgba(16, 185, 129, 0.05);
                    box-shadow: 0 0 15px var(--accent-glow);
                }
                .dropzone-icon {
                    font-size: 3rem;
                    margin-bottom: 15px;
                }
                .dropzone-label {
                    font-size: 1.1rem;
                    font-weight: 600;
                    color: var(--text-primary);
                    margin-bottom: 5px;
                }
                .dropzone-sub {
                    font-size: 0.85rem;
                    color: var(--text-secondary);
                }
                input[type="file"] {
                    display: none;
                }
                
                /* Progress Bar */
                .progress-container {
                    margin-top: 25px;
                    display: none;
                }
                .progress-header {
                    display: flex;
                    justify-content: space-between;
                    font-size: 0.9rem;
                    color: var(--text-secondary);
                    margin-bottom: 8px;
                }
                .progress-bar-wrapper {
                    height: 10px;
                    background-color: rgba(255, 255, 255, 0.05);
                    border-radius: 9999px;
                    overflow: hidden;
                    position: relative;
                }
                .progress-bar {
                    height: 10px;
                    width: 0%;
                    background: linear-gradient(to right, #10B981, #059669);
                    border-radius: 9999px;
                    transition: width 0.1s ease;
                    box-shadow: 0 0 10px var(--accent-glow);
                }
                
                /* File List Table */
                .file-list {
                    margin-top: 20px;
                }
                .empty-files {
                    color: var(--text-secondary);
                    text-align: center;
                    padding: 20px;
                    font-style: italic;
                    font-size: 0.95rem;
                }
                .file-row {
                    display: flex;
                    align-items: center;
                    justify-content: space-between;
                    padding: 12px 16px;
                    background: rgba(255, 255, 255, 0.02);
                    border: 1px solid rgba(255, 255, 255, 0.03);
                    border-radius: 8px;
                    margin-bottom: 10px;
                    transition: background 0.2s ease;
                }
                .file-row:hover {
                    background: rgba(255, 255, 255, 0.04);
                }
                .file-details {
                    display: flex;
                    flex-direction: column;
                    gap: 4px;
                    max-width: 75%;
                }
                .file-name {
                    font-weight: 600;
                    font-size: 0.95rem;
                    white-space: nowrap;
                    overflow: hidden;
                    text-overflow: ellipsis;
                }
                .file-size {
                    font-size: 0.8rem;
                    color: var(--text-secondary);
                }
                .btn-download {
                    background-color: var(--brand-color);
                    color: white;
                    border: none;
                    padding: 8px 16px;
                    border-radius: 6px;
                    cursor: pointer;
                    font-size: 0.85rem;
                    font-weight: 600;
                    text-decoration: none;
                    transition: background-color 0.2s ease;
                }
                .btn-download:hover {
                    background-color: #059669;
                }
                footer {
                    margin-top: 60px;
                    color: var(--text-secondary);
                    font-size: 0.85rem;
                }
            </style>
        </head>
        <body>
            <header>
                <h1>SeamlessShare Web Portal</h1>
                <p class="tagline">Direct local network file exchange without using mobile data or the Internet</p>
                <div class="device-badge">Connected with ${escapeHtml(phoneName)}</div>
            </header>

            <main class="container">
                <!-- Transmitter uploading files from PC browser to Phone -->
                <section class="card">
                    <h2>📤 Upload Files to Phone</h2>
                    <div class="dropzone" id="dropzone" onclick="document.getElementById('file-input').click()">
                        <div class="dropzone-icon">☁️</div>
                        <p class="dropzone-label">Drag & Drop Files here or Click to Browse</p>
                        <p class="dropzone-sub">Files are uploaded directly to the device directory</p>
                    </div>
                    <input type="file" id="file-input" multiple onchange="handleFileSelect(event)">
                    
                    <div class="progress-container" id="progress-container">
                        <div class="progress-header">
                            <span id="progress-status">Uploading...</span>
                            <span id="progress-percent">0%</span>
                        </div>
                        <div class="progress-bar-wrapper">
                            <div class="progress-bar" id="progress-bar"></div>
                        </div>
                    </div>
                </section>

                <!-- Receiver downloading files from Phone to PC -->
                <section class="card">
                    <h2>📥 Shared Files on Phone</h2>
                    <div class="file-list" id="file-list">
                        <div class="empty-files">Fetching active directory...</div>
                    </div>
                </section>

                <!-- Connected Devices -->
                <section class="card">
                    <h2>📱 Nearby Devices</h2>
                    <div id="device-list">
                        <div class="empty-files">Scanning for nearby devices...</div>
                    </div>
                </section>
            </main>

            <footer>
                Powered by E2EE local-socket storage technology.
            </footer>

            <script>
                const dropzone = document.getElementById('dropzone');
                const progressContainer = document.getElementById('progress-container');
                const progressStatus = document.getElementById('progress-status');
                const progressPercent = document.getElementById('progress-percent');
                const progressBar = document.getElementById('progress-bar');
                const fileListContainer = document.getElementById('file-list');
                const deviceListContainer = document.getElementById('device-list');

                // Prevent default drag/drop behaviors
                ['dragenter', 'dragover', 'dragleave', 'drop'].forEach(eventName => {
                    dropzone.addEventListener(eventName, preventDefaults, false);
                });

                function preventDefaults(e) {
                    e.preventDefault();
                    e.stopPropagation();
                }

                // Add background highlighting on drag over
                ['dragenter', 'dragover'].forEach(eventName => {
                    dropzone.addEventListener(eventName, () => dropzone.classList.add('dragover'), false);
                });

                ['dragleave', 'drop'].forEach(eventName => {
                    dropzone.addEventListener(eventName, () => dropzone.classList.remove('dragover'), false);
                });

                dropzone.addEventListener('drop', handleDrop, false);

                function handleDrop(e) {
                    const dt = e.dataTransfer;
                    const files = dt.files;
                    if (files.length > 0) {
                        uploadFiles(files);
                    }
                }

                function handleFileSelect(e) {
                    const files = e.target.files;
                    if (files.length > 0) {
                        uploadFiles(files);
                    }
                }

                async function uploadFiles(files) {
                    progressContainer.style.display = 'block';
                    for (let i = 0; i < files.length; i++) {
                        const file = files[i];
                        try {
                            progressBar.style.width = '0%';
                            progressPercent.innerText = '0%';
                            progressStatus.innerText = 'Uploading: ' + file.name + ' (' + formatBytes(file.size) + ')';
                            
                            await uploadSingleFile(file);
                        } catch (err) {
                            alert('Upload of ' + file.name + ' failed: ' + err);
                        }
                    }
                    progressStatus.innerText = 'All uploads completed!';
                    progressBar.style.width = '100%';
                    progressPercent.innerText = '100%';
                    setTimeout(() => {
                        progressContainer.style.display = 'none';
                    }, 3000);
                    
                    // Refresh file list
                    fetchFiles();
                }

                function uploadSingleFile(file) {
                    return new Promise((resolve, reject) => {
                        const xhr = new XMLHttpRequest();
                        xhr.open('POST', '/upload?filename=' + encodeURIComponent(file.name), true);
                        xhr.upload.onprogress = function(e) {
                            if (e.lengthComputable) {
                                const percent = Math.round((e.loaded / e.total) * 100);
                                progressBar.style.width = percent + '%';
                                progressPercent.innerText = percent + '%';
                            }
                        };
                        xhr.onload = function() {
                            if (xhr.status === 200) {
                                resolve();
                            } else {
                                reject(xhr.statusText);
                            }
                        };
                        xhr.onerror = function() {
                            reject('Network error');
                        };
                        xhr.send(file);
                    });
                }

                function formatBytes(bytes) {
                    if (bytes === 0) return '0 B';
                    const k = 1024;
                    const sizes = ['B', 'KB', 'MB', 'GB'];
                    const i = Math.floor(Math.log(bytes) / Math.log(k));
                    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
                }

                // Fetch files currently on phone
                async function fetchFiles() {
                    try {
                        const response = await fetch('/api/files');
                        if (response.ok) {
                            const files = await response.json();
                            displayFiles(files);
                        } else {
                            fileListContainer.innerHTML = '<div class="empty-files">Failed to fetch file directory.</div>';
                        }
                    } catch (err) {
                        fileListContainer.innerHTML = '<div class="empty-files">Error connecting to device.</div>';
                    }
                }

                function displayFiles(files) {
                    if (files.length === 0) {
                        fileListContainer.innerHTML = '<div class="empty-files">No files shared yet. Upload some files or transfer them to local device to list them here.</div>';
                        return;
                    }

                    fileListContainer.innerHTML = '';
                    files.forEach(file => {
                        const row = document.createElement('div');
                        row.className = 'file-row';
                        
                        const details = document.createElement('div');
                        details.className = 'file-details';
                        
                        const name = document.createElement('div');
                        name.className = 'file-name';
                        name.title = file.name;
                        name.innerText = file.name;
                        
                        const size = document.createElement('div');
                        size.className = 'file-size';
                        size.innerText = formatBytes(file.size);
                        
                        details.appendChild(name);
                        details.appendChild(size);

                        const actions = document.createElement('div');
                        actions.style.display = 'flex';
                        actions.style.gap = '8px';

                        const ext = file.name.substring(file.name.lastIndexOf('.') + 1).toLowerCase();
                        const isVisualizable = ['png', 'jpg', 'jpeg', 'gif', 'webp', 'mp4', 'webm', 'txt', 'html', 'pdf'].includes(ext);

                        if (isVisualizable) {
                            const viewBtn = document.createElement('a');
                            viewBtn.className = 'btn-download';
                            viewBtn.style.backgroundColor = '#3B82F6';
                            viewBtn.innerText = 'View';
                            viewBtn.href = '/download?file=' + encodeURIComponent(file.name) + '&mode=view';
                            viewBtn.target = '_blank';
                            actions.appendChild(viewBtn);
                        }

                        const downloadBtn = document.createElement('a');
                        downloadBtn.className = 'btn-download';
                        downloadBtn.innerText = 'Download';
                        downloadBtn.href = '/download?file=' + encodeURIComponent(file.name);
                        actions.appendChild(downloadBtn);

                        row.appendChild(details);
                        row.appendChild(actions);
                        fileListContainer.appendChild(row);
                    });
                }

                async function fetchDevices() {
                    try {
                        const response = await fetch('/api/devices');
                        if (response.ok) {
                            const data = await response.json();
                            displayDevices(data);
                        }
                    } catch (err) {}
                }

                function displayDevices(data) {
                    deviceListContainer.innerHTML = '';
                    
                    if (data.discovered.length === 0 && data.connected_browsers.length === 0) {
                        deviceListContainer.innerHTML = '<div class="empty-files">No devices found.</div>';
                        return;
                    }

                    data.discovered.forEach(dev => {
                        const row = document.createElement('div');
                        row.className = 'file-row';
                        // Device names come from the network (mDNS): never inject them as HTML.
                        const details = document.createElement('div');
                        details.className = 'file-details';
                        const name = document.createElement('div');
                        name.className = 'file-name';
                        name.textContent = dev.name;
                        const info = document.createElement('div');
                        info.className = 'file-size';
                        info.textContent = 'IP: ' + dev.ip + ' (Peer)';
                        details.appendChild(name);
                        details.appendChild(info);

                        const renameBtn = document.createElement('button');
                        renameBtn.className = 'btn-download';
                        renameBtn.textContent = 'Rename';
                        renameBtn.addEventListener('click', () => renameDevice(dev.name));

                        row.appendChild(details);
                        row.appendChild(renameBtn);
                        deviceListContainer.appendChild(row);
                    });

                    data.connected_browsers.forEach(ip => {
                        const isYou = ip === data.your_ip;
                        const row = document.createElement('div');
                        row.className = 'file-row';
                        if (isYou) row.style.border = '1px solid var(--brand-color)';
                        
                        const details = document.createElement('div');
                        details.className = 'file-details';
                        const name = document.createElement('div');
                        name.className = 'file-name';
                        name.textContent = 'Web Browser';
                        if (isYou) {
                            const you = document.createElement('span');
                            you.style.cssText = 'color:var(--brand-color); font-size:0.7rem; margin-left:8px;';
                            you.textContent = '(YOU)';
                            name.appendChild(you);
                        }
                        const info = document.createElement('div');
                        info.className = 'file-size';
                        info.textContent = 'IP: ' + ip + ' • ';
                        const online = document.createElement('span');
                        online.style.color = '#34D399';
                        online.textContent = 'Online';
                        info.appendChild(online);
                        details.appendChild(name);
                        details.appendChild(info);
                        row.appendChild(details);
                        deviceListContainer.appendChild(row);
                    });
                }

                async function renameDevice(oldName) {
                    const newName = prompt('Enter new name for ' + oldName + ':', oldName);
                    if (newName && newName !== oldName) {
                        await fetch('/api/rename_device?old=' + encodeURIComponent(oldName) + '&new=' + encodeURIComponent(newName), { method: 'POST' });
                        fetchDevices();
                    }
                }

                // Fetch files on load + poll every 5s
                fetchFiles();
                fetchDevices();
                setInterval(fetchFiles, 5000);
                setInterval(fetchDevices, 5000);
            </script>
        </body>
        </html>
        """.trimIndent()
    }
}
