package com.aistudio.seamlessshare

import androidx.compose.runtime.Composable

interface PlatformLogger {
    fun d(tag: String, msg: String)
    fun e(tag: String, msg: String, throwable: Throwable? = null)
}

expect val Logger: PlatformLogger

interface PlatformClipboard {
    fun copyText(label: String, text: String)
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
}

@Composable
expect fun rememberPlatformFilePicker(): PlatformFilePicker

expect fun getPlatformName(): String
