package com.aistudio.seamlessshare

import androidx.compose.runtime.Composable

interface PlatformLogger {
    fun d(tag: String, msg: String)
    fun e(tag: String, msg: String, throwable: Throwable? = null)
}

expect val Logger: PlatformLogger

interface PlatformClipboard {
    fun copyText(label: String, text: String)
    /** Texte du presse-papiers, ou null s'il n'y en a pas (ou si le système en refuse la lecture). */
    fun readText(): String? = null
}

@Composable
expect fun rememberPlatformClipboard(): PlatformClipboard

interface PlatformFileOpener {
    fun openFile(path: String)
    fun shareFile(path: String)
}

@Composable
expect fun rememberPlatformFileOpener(): PlatformFileOpener

@Composable
expect fun isWifiConnected(): Boolean

interface PlatformFilePicker {
    fun pickFile(onFilePicked: (String) -> Unit)
    fun pickFolder(onFolderPicked: (String) -> Unit)
    /** Photos et vidéos (sélecteur de la galerie quand le système en a un). */
    fun pickMedia(onPicked: (String) -> Unit) = pickFile(onPicked)
}

@Composable
expect fun rememberPlatformFilePicker(): PlatformFilePicker

expect fun getPlatformName(): String

/** Lecteur de QR code de l'appareil (caméra). */
interface QrScanner {
    fun scan(onResult: (String) -> Unit, onError: (String) -> Unit)
}

/** Lecteur de QR code, ou null si la plateforme n'en a pas (desktop). */
@Composable
expect fun rememberQrScanner(): QrScanner?
