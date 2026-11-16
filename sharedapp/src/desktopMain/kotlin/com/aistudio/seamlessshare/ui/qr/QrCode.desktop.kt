package com.aistudio.seamlessshare.ui.qr

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.awt.image.BufferedImage

@Composable
actual fun QrCodeImage(text: String, size: Int, modifier: Modifier) {
    val bitmap = remember(text, size) {
        generateQrCodeBitmap(text, size)
    }
    bitmap?.let {
        Image(
            bitmap = it.toComposeImageBitmap(),
            contentDescription = "QR Code",
            modifier = modifier
        )
    }
}

private fun generateQrCodeBitmap(text: String, size: Int): BufferedImage? {
    return try {
        val writer = QRCodeWriter()
        val bitMatrix = writer.encode(text, BarcodeFormat.QR_CODE, size, size)
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until size) {
            for (y in 0 until size) {
                image.setRGB(x, y, if (bitMatrix.get(x, y)) 0x000000 else 0xFFFFFF)
            }
        }
        image
    } catch (e: Exception) {
        null
    }
}
