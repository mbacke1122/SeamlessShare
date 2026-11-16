package com.aistudio.seamlessshare.data

/** Nom affiché pour les fichiers retrouvés dans le dossier de réception au démarrage. */
const val LOCAL_STORAGE_PEER = "Stockage local"

/**
 * Fusionne les transferts de la session avec les fichiers trouvés sur le disque.
 *
 * Avant, la relecture du disque remplaçait toute la liste : un envoi disparaissait de
 * l'historique dès qu'il se terminait, et un fichier reçu perdait le nom de l'expéditeur.
 * Ici, les transferts de la session sont conservés, et un fichier du disque n'est ajouté
 * que s'il ne correspond à aucun d'eux.
 */
fun mergeHistory(current: List<TransferEntity>, diskFiles: List<TransferEntity>): List<TransferEntity> {
    val sessionEntries = current.filter { it.peerName != LOCAL_STORAGE_PEER }
    val knownPaths = sessionEntries.mapNotNull { it.localPath }.toSet()
    val diskOnly = diskFiles.filter { it.localPath !in knownPaths }
    return (sessionEntries + diskOnly).sortedByDescending { it.timestamp }
}
