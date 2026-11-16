package com.aistudio.seamlessshare.ui

import java.util.Locale

// Formats d'affichage partagés par Android et le desktop : une seule source pour les unités,
// les statuts et le code de vérification, afin que les deux applications disent la même chose.

private val french = Locale.FRANCE

/** Taille en unités françaises : « 812 Mo », « 4,6 Mo », « 2,3 Ko ». */
fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes o"
    val units = arrayOf("Ko", "Mo", "Go", "To")
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    val pattern = if (value >= 100) "%.0f %s" else "%.1f %s"
    return String.format(french, pattern, value, units[unit])
}

/** « 300 Mo sur 812 Mo » */
fun formatProgressBytes(done: Long, total: Long): String =
    "${formatFileSize(done)} sur ${formatFileSize(total)}"

/**
 * Le protocole mesure la vitesse en mégabits par seconde ; l'utilisateur raisonne en
 * mégaoctets (comme les tailles de fichiers affichées), d'où la conversion.
 */
fun formatSpeed(megabitsPerSecond: Float): String {
    val megabytes = megabitsPerSecond / 8f
    return if (megabytes >= 10) String.format(french, "%.0f Mo/s", megabytes)
    else String.format(french, "%.1f Mo/s", megabytes)
}

/** « ~42 s », « ~3 min 10 s », « ~1 h 05 » ; vide si inconnu. */
fun formatEta(seconds: Long): String = when {
    seconds <= 0 -> ""
    seconds < 60 -> "~$seconds s"
    seconds < 3600 -> {
        val s = seconds % 60
        if (s == 0L) "~${seconds / 60} min" else "~${seconds / 60} min $s s"
    }
    else -> String.format(french, "~%d h %02d", seconds / 3600, (seconds % 3600) / 60)
}

/** Code de vérification groupé par trois chiffres, plus facile à comparer : « 482 915 ». */
fun formatVerificationCode(code: String?): String {
    if (code.isNullOrBlank()) return "--- ---"
    return if (code.length == 6) "${code.substring(0, 3)} ${code.substring(3)}" else code
}

/** Libellé français d'un statut d'historique (le modèle stocke des codes en anglais). */
fun historyStatusLabel(status: String): String = when (status) {
    "COMPLETED" -> "Terminé"
    "FAILED" -> "Échec"
    "CANCELLED" -> "Annulé"
    else -> status
}

/** Libellé d'un transfert en cours. */
fun transferStatusLabel(status: String, direction: String): String = when (status) {
    "CONNECTING" -> "Connexion…"
    "ZIPPING" -> "Compression du dossier…"
    "AWAITING_APPROVAL" -> "Demande de transfert"
    "AWAITING_CODE_CONFIRMATION" -> "Vérifiez le code"
    "AWAITING_REMOTE_APPROVAL" -> "En attente d'acceptation"
    "TRANSFERRING" -> if (direction == "RECEIVE") "Réception en cours" else "Envoi en cours"
    "COMPLETED" -> if (direction == "RECEIVE") "Fichier reçu" else "Envoi terminé"
    "FAILED" -> "Échec du transfert"
    else -> status
}

/** Date relative courte : « à l'instant », « il y a 5 min », « hier », « 12/11 ». */
fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val delta = (now - timestamp).coerceAtLeast(0)
    val minutes = delta / 60_000
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 1 -> "à l'instant"
        minutes < 60 -> "il y a $minutes min"
        hours < 24 -> "il y a $hours h"
        days < 2 -> "hier"
        days < 7 -> "il y a $days jours"
        else -> java.text.SimpleDateFormat("dd/MM/yyyy", french).format(java.util.Date(timestamp))
    }
}

/** Type d'appareil annoncé sur le réseau (champ « platform » de la découverte). */
fun platformLabel(platform: String?): String = when (platform) {
    "android" -> "Téléphone Android"
    "desktop" -> "Ordinateur"
    else -> "Appareil"
}
