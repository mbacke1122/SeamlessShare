package com.aistudio.seamlessshare

import com.aistudio.seamlessshare.data.LOCAL_STORAGE_PEER
import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.data.mergeHistory
import com.aistudio.seamlessshare.ui.*
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattingAndHistoryTest {

    @Test
    fun sizesUseFrenchUnits() {
        assertEquals("512 o", formatFileSize(512))
        assertEquals("2,3 Ko", formatFileSize(2_400))
        assertEquals("4,6 Mo", formatFileSize(4_812_000))
        assertEquals("774 Mo", formatFileSize(812_000_000))
        assertEquals("300 Mo sur 774 Mo", formatProgressBytes(314_572_800, 812_000_000))
    }

    @Test
    fun speedIsShownInMegabytesPerSecond() {
        // Le protocole mesure en mégabits : 184 Mbit/s = 23 Mo/s.
        assertEquals("23 Mo/s", formatSpeed(184.3f))
        assertEquals("1,5 Mo/s", formatSpeed(12f))
    }

    @Test
    fun etaAndCodeAreReadable() {
        assertEquals("", formatEta(0))
        assertEquals("~42 s", formatEta(42))
        assertEquals("~3 min 10 s", formatEta(190))
        assertEquals("~2 min", formatEta(120))
        assertEquals("~1 h 05", formatEta(3_900))
        assertEquals("482 915", formatVerificationCode("482915"))
        assertEquals("--- ---", formatVerificationCode(null))
    }

    @Test
    fun statusesAreTranslated() {
        assertEquals("Terminé", historyStatusLabel("COMPLETED"))
        assertEquals("Échec", historyStatusLabel("FAILED"))
        assertEquals("Compression du dossier…", transferStatusLabel("ZIPPING", "SEND"))
        assertEquals("Fichier reçu", transferStatusLabel("COMPLETED", "RECEIVE"))
    }

    private fun entry(id: Int, name: String, peer: String, direction: String, path: String?, time: Long) =
        TransferEntity(id, name, 10, direction, peer, "ip", time, "COMPLETED", localPath = path)

    @Test
    fun rereadingTheDiskKeepsSessionTransfers() {
        val sent = entry(1, "envoi.pdf", "Pixel", "SEND", null, 300)
        val received = entry(2, "photo.jpg", "Pixel", "RECEIVE", "/dl/photo.jpg", 200)
        val oldDiskEntry = entry(3, "ancien.txt", LOCAL_STORAGE_PEER, "RECEIVE", "/dl/ancien.txt", 100)

        val disk = listOf(
            entry(10, "photo.jpg", LOCAL_STORAGE_PEER, "RECEIVE", "/dl/photo.jpg", 200),
            entry(11, "ancien.txt", LOCAL_STORAGE_PEER, "RECEIVE", "/dl/ancien.txt", 100)
        )
        val merged = mergeHistory(listOf(sent, received, oldDiskEntry), disk)

        // L'envoi reste, la photo garde le nom de l'expéditeur et n'apparaît qu'une fois.
        assertEquals(listOf("envoi.pdf", "photo.jpg", "ancien.txt"), merged.map { it.fileName })
        assertEquals("Pixel", merged[1].peerName)
    }
}
