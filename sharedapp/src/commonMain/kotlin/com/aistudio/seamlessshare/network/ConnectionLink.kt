package com.aistudio.seamlessshare.network

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Lien de connexion directe, affiché en QR code par l'appareil qui reçoit :
 * `seamlessshare://connect?host=192.168.1.20&port=53817&name=THYRION`
 *
 * Le scanner avec Seamless Share sélectionne cet appareil comme destinataire, sans passer par
 * la recherche sur le réseau. Le code de vérification reste demandé à chaque transfert.
 */
object ConnectionLink {
    const val SCHEME = "seamlessshare"
    const val HOST = "connect"

    fun build(ip: String, port: Int, name: String): String =
        "$SCHEME://$HOST?host=$ip&port=$port&name=${URLEncoder.encode(name, "UTF-8")}"

    /** Appareil décrit par le lien, ou null si ce n'est pas un lien Seamless Share valide. */
    fun parse(text: String): DiscoveryDevice? {
        val uri = try { URI(text.trim()) } catch (_: Exception) { return null }
        if (!uri.scheme.equals(SCHEME, ignoreCase = true) || !uri.host.equals(HOST, ignoreCase = true)) return null
        val params = (uri.rawQuery ?: return null).split("&").mapNotNull { pair ->
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2) parts[0] to URLDecoder.decode(parts[1], "UTF-8") else null
        }.toMap()

        val ip = params["host"]?.takeIf { isIpv4(it) } ?: return null
        val port = params["port"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        val name = params["name"]?.filter { it >= ' ' }?.trim()?.take(64)?.ifEmpty { null } ?: ip
        return DiscoveryDevice(name = name, ip = ip, port = port)
    }

    private fun isIpv4(text: String): Boolean {
        val parts = text.split(".")
        return parts.size == 4 && parts.all { part -> part.toIntOrNull()?.let { it in 0..255 } == true && part.length <= 3 }
    }
}
