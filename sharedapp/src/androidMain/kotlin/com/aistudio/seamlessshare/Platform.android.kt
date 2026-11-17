package com.aistudio.seamlessshare

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

actual val Logger: PlatformLogger = object : PlatformLogger {
    override fun d(tag: String, msg: String) {
        Log.d(tag, msg)
    }
    override fun e(tag: String, msg: String, throwable: Throwable?) {
        Log.e(tag, msg, throwable)
    }
}

@Composable
actual fun rememberPlatformClipboard(): PlatformClipboard {
    val context = LocalContext.current
    return object : PlatformClipboard {
        override fun copyText(label: String, text: String) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText(label, text)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(context, "Copié dans le presse-papier", Toast.LENGTH_SHORT).show()
        }

        override fun readText(): String? {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = clipboard.primaryClip ?: return null
            if (clip.itemCount == 0) return null
            return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotEmpty() }
        }
    }
}

@Composable
actual fun rememberPlatformFileOpener(): PlatformFileOpener {
    val context = LocalContext.current
    return object : PlatformFileOpener {
        override fun openFile(path: String) {
            try {
                val uri = FileProvider.getUriForFile(context, "com.aistudio.seamlessshare.fileprovider", File(path))
                val ext = MimeTypeMap.getFileExtensionFromUrl(path).takeIf { !it.isNullOrEmpty() } ?: path.substringAfterLast('.', "")
                val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) ?: context.contentResolver.getType(uri) ?: "*/*"
                
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                shareFile(path)
            }
        }

        override fun shareFile(path: String) {
            try {
                val uri = FileProvider.getUriForFile(context, "com.aistudio.seamlessshare.fileprovider", File(path))
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "*/*"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Partager le fichier"))
            } catch (e: Exception) {
                Toast.makeText(context, "Erreur lors du partage", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
actual fun isWifiConnected(): Boolean {
    val context = LocalContext.current
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork
    val capabilities = cm.getNetworkCapabilities(network)
    return capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
}

@Composable
actual fun rememberPlatformFilePicker(): PlatformFilePicker {
    var pickFileCallback by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<((String) -> Unit)?>(null) }
    var pickFolderCallback by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<((String) -> Unit)?>(null) }
    
    val fileLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickFileCallback?.invoke(uri.toString())
        }
    }

    val folderLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            pickFolderCallback?.invoke(uri.toString())
        }
    }

    var pickMediaCallback by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<((String) -> Unit)?>(null) }
    // Sélecteur de photos du système : pas d'autorisation à demander, et l'utilisateur ne voit que sa galerie.
    val mediaLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickMediaCallback?.invoke(uri.toString())
    }

    return androidx.compose.runtime.remember(fileLauncher, folderLauncher, mediaLauncher) {
        object : PlatformFilePicker {
            override fun pickFile(onFilePicked: (String) -> Unit) {
                pickFileCallback = onFilePicked
                fileLauncher.launch(arrayOf("*/*"))
            }

            override fun pickFolder(onFolderPicked: (String) -> Unit) {
                pickFolderCallback = onFolderPicked
                folderLauncher.launch(null)
            }

            override fun pickMedia(onPicked: (String) -> Unit) {
                pickMediaCallback = onPicked
                mediaLauncher.launch(
                    androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
            }
        }
    }
}

actual fun getPlatformName(): String = "Android"

@Composable
actual fun rememberQrScanner(): QrScanner? {
    val context = LocalContext.current
    return remember(context) {
        object : QrScanner {
            override fun scan(onResult: (String) -> Unit, onError: (String) -> Unit) {
                val options = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                    .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE)
                    .build()
                com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context, options)
                    .startScan()
                    .addOnSuccessListener { barcode -> barcode.rawValue?.let(onResult) ?: onError("QR code illisible.") }
                    .addOnFailureListener { e ->
                        // Les messages des services Google sont en anglais et techniques : on les traduit.
                        val unavailable = (e as? com.google.mlkit.common.MlKitException)?.errorCode ==
                            com.google.mlkit.common.MlKitException.UNAVAILABLE
                        onError(
                            if (unavailable) "Le lecteur de QR code s'installe sur le téléphone. Réessayez dans quelques secondes."
                            else "Impossible de lire le QR code. Réessayez, ou saisissez l'adresse IP à la main."
                        )
                    }
                // Annulation par l'utilisateur : rien à signaler.
            }
        }
    }
}
