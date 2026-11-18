package com.aistudio.seamlessshare

import java.security.*
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import java.security.spec.MGF1ParameterSpec

object CryptoUtils {

    // Generate a 3072-bit RSA key pair for ephemeral key exchange
    fun generateRsaKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(3072)
        return kpg.generateKeyPair()
    }

    // Convert raw public key bytes back to a PublicKey object
    fun getRsaPublicKeyFromBytes(bytes: ByteArray): PublicKey {
        val keySpec = X509EncodedKeySpec(bytes)
        val kf = KeyFactory.getInstance("RSA")
        return kf.generatePublic(keySpec)
    }

    // Le code de vérification à 6 chiffres est désormais calculé par TransferProtocol,
    // à partir d'une poignée de main avec engagement (voir TransferProtocol.kt).

    // Generate an ephemeral 256-bit AES symmetric key
    fun generateAesKey(): SecretKey {
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        return keyGen.generateKey()
    }

    // Encrypt the AES session key using the receiver's RSA public key
    fun encryptAesKeyWithRsa(aesKey: SecretKey, rsaPublicKey: PublicKey): ByteArray {
        val cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")
        val oaepSpec = OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA256,
            PSource.PSpecified.DEFAULT
        )
        cipher.init(Cipher.ENCRYPT_MODE, rsaPublicKey, oaepSpec)
        return cipher.doFinal(aesKey.encoded)
    }

    // Decrypt the AES session key using the local RSA private key
    fun decryptAesKeyWithRsa(encryptedAesKeyBytes: ByteArray, rsaPrivateKey: PrivateKey): SecretKey {
        val cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")
        val oaepSpec = OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA256,
            PSource.PSpecified.DEFAULT
        )
        cipher.init(Cipher.DECRYPT_MODE, rsaPrivateKey, oaepSpec)
        val decryptedBytes = cipher.doFinal(encryptedAesKeyBytes)
        return SecretKeySpec(decryptedBytes, "AES")
    }

    // Encrypt a single block/chunk of bytes with AES-GCM.
    // `aad` (données authentifiées, non chiffrées) lie le bloc à son contexte : le protocole y met
    // le numéro du bloc, pour qu'un bloc déplacé, rejoué ou supprimé soit rejeté au déchiffrement.
    fun encryptChunk(data: ByteArray, length: Int, aesKey: SecretKey, aad: ByteArray? = null): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        // 12 bytes IV
        val iv = ByteArray(12)
        SecureRandom().nextBytes(iv)
        val gcmSpec = GCMParameterSpec(128, iv)
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, gcmSpec)
        if (aad != null) cipher.updateAAD(aad)

        val encryptedData = cipher.doFinal(data, 0, length)
        
        // Output format: IV (12 bytes) + Encrypted Payload (includes 16 bytes GCM tag)
        val output = ByteArray(iv.size + encryptedData.size)
        System.arraycopy(iv, 0, output, 0, iv.size)
        System.arraycopy(encryptedData, 0, output, iv.size, encryptedData.size)
        return output
    }

    // Decrypt a single block/chunk of bytes with AES-GCM
    fun decryptChunk(encryptedPayload: ByteArray, aesKey: SecretKey, aad: ByteArray? = null): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val iv = ByteArray(12)
        System.arraycopy(encryptedPayload, 0, iv, 0, iv.size)

        val encryptedDataSize = encryptedPayload.size - iv.size
        val gcmSpec = GCMParameterSpec(128, iv)
        cipher.init(Cipher.DECRYPT_MODE, aesKey, gcmSpec)
        if (aad != null) cipher.updateAAD(aad)

        return cipher.doFinal(encryptedPayload, iv.size, encryptedDataSize)
    }
}
