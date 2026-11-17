package com.aistudio.seamlessshare

import androidx.compose.runtime.Composable
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.NetworkInterface

actual val Logger: PlatformLogger = object : PlatformLogger {
    override fun d(tag: String, msg: String) {
        println("[$tag] $msg")
    }
    override fun e(tag: String, msg: String, throwable: Throwable?) {
        System.err.println("[$tag] $msg")
        throwable?.printStackTrace()
    }
}

@Composable
actual fun rememberPlatformClipboard(): PlatformClipboard {
    return object : PlatformClipboard {
        override fun copyText(label: String, text: String) {
            val selection = StringSelection(text)
            Toolkit.getDefaultToolkit().systemClipboard.setContents(selection, selection)
        }
    }
}

@Composable
actual fun rememberPlatformFileOpener(): PlatformFileOpener {
    return object : PlatformFileOpener {
        override fun openFile(path: String) {
            try {
                Desktop.getDesktop().open(File(path))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        override fun shareFile(path: String) {
            try {
                Desktop.getDesktop().open(File(path).parentFile)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

@Composable
actual fun isWifiConnected(): Boolean {
    return try {
        NetworkInterface.getNetworkInterfaces().asSequence().any { 
            it.isUp && !it.isLoopback
        }
    } catch (e: Exception) {
        true
    }
}

@Composable
actual fun rememberPlatformFilePicker(): PlatformFilePicker {
    return object : PlatformFilePicker {
        override fun pickFile(onFilePicked: (String) -> Unit) {
            val chooser = javax.swing.JFileChooser().apply {
                fileSelectionMode = javax.swing.JFileChooser.FILES_ONLY
                dialogTitle = "Sélectionner un fichier"
            }
            if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
                onFilePicked(chooser.selectedFile.absolutePath)
            }
        }

        override fun pickFolder(onFolderPicked: (String) -> Unit) {
            val chooser = javax.swing.JFileChooser().apply {
                fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
                dialogTitle = "Sélectionner un dossier"
            }
            if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
                onFolderPicked(chooser.selectedFile.absolutePath)
            }
        }
    }
}

fun getDesktopIpAddress(): String {
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces().toList()
        
        // Filter out known virtual/VPN interfaces common on Windows
        val filteredInterfaces = interfaces.filter { ni ->
            val name = ni.name.lowercase()
            val displayName = ni.displayName.lowercase()
            
            ni.isUp && !ni.isLoopback && !ni.isVirtual &&
            !name.contains("virtual") && !displayName.contains("virtual") &&
            !name.contains("vbox") && !displayName.contains("vbox") &&
            !name.contains("vmware") && !displayName.contains("vmware") &&
            !name.contains("wsl") && !displayName.contains("wsl") &&
            !name.contains("hyper-v") && !displayName.contains("hyper-v") &&
            !name.contains("docker") && !displayName.contains("docker") &&
            !name.contains("fortinet") && !displayName.contains("fortinet") &&
            !name.contains("tailscale") && !displayName.contains("tailscale") &&
            !name.contains("zerotier") && !displayName.contains("zerotier")
        }

        // Try to find Wi-Fi first, then Ethernet
        val preferred = filteredInterfaces.find { ni ->
            val d = ni.displayName.lowercase()
            d.contains("wi-fi") || d.contains("wlan") || d.contains("wireless")
        } ?: filteredInterfaces.find { ni ->
            val d = ni.displayName.lowercase()
            d.contains("ethernet") || d.contains("lan") || d.contains("local area")
        } ?: filteredInterfaces.firstOrNull()

        if (preferred != null) {
            for (address in preferred.inetAddresses) {
                if (address is java.net.Inet4Address && address.isSiteLocalAddress) {
                    return address.hostAddress
                }
            }
        }

        // Fallback to the first available Site Local IPv4 on any filtered interface
        for (ni in filteredInterfaces) {
            for (address in ni.inetAddresses) {
                if (address is java.net.Inet4Address && address.isSiteLocalAddress) {
                    return address.hostAddress
                }
            }
        }
        
        // Final fallback
        for (ni in filteredInterfaces) {
            for (address in ni.inetAddresses) {
                if (address is java.net.Inet4Address && !address.isLoopbackAddress && !address.isLinkLocalAddress) {
                    return address.hostAddress
                }
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return "127.0.0.1"
}

actual fun getPlatformName(): String = "Desktop"

// Pas de caméra sur desktop : c'est l'ordinateur qui affiche le QR code.
@Composable
actual fun rememberQrScanner(): QrScanner? = null
