package com.aistudio.seamlessshare.ui.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.seamlessshare.getDesktopIpAddress
import com.aistudio.seamlessshare.ui.SharedTransferViewModel
import com.aistudio.seamlessshare.ui.theme.MinimalTheme
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.dnd.*
import java.io.File
import javax.swing.JFileChooser

// ========== NOTIFICATIONS SYSTÈME ==========
fun showSystemNotification(title: String, message: String) {
    if (SystemTray.isSupported()) {
        try {
            val tray = SystemTray.getSystemTray()
            val image = Toolkit.getDefaultToolkit().createImage("")
            val trayIcon = TrayIcon(image, "Seamless Share")
            trayIcon.isImageAutoSize = true
            trayIcon.displayMessage(title, message, TrayIcon.MessageType.INFO)
            tray.add(trayIcon)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

// ========== BARRE DES TÂCHES WINDOWS ==========
// Note: Taskbar.setWindowProgressValue/State require a java.awt.Window reference.
// Since we don't have one here, taskbar progress is handled via system notifications only.
object WindowsTaskbar {
    fun flashWindow(completed: Boolean) {
        if (completed) showSystemNotification("Transfert terminé", "Seamless Share a terminé un transfert.")
    }
    enum class ProgressState { NORMAL, ERROR, PAUSED, INDETERMINATE }
}

// ========== COMPOSANTS PRINCIPAUX ==========
@Composable
fun DesktopMainScreen(viewModel: SharedTransferViewModel) {
    var selectedTab by remember { mutableStateOf("SEND") }
    val ipAddress = remember { getDesktopIpAddress() }
    val activeTransfer by viewModel.activeTransfer.collectAsState()

    // Flash taskbar on completion
    LaunchedEffect(activeTransfer.status) {
        when (activeTransfer.status) {
            "COMPLETED" -> WindowsTaskbar.flashWindow(true)
        }
    }

    // Show incoming approval dialog on top of the main UI
    if (activeTransfer.status == "AWAITING_APPROVAL") {
        IncomingTransferDialog(state = activeTransfer, viewModel = viewModel)
    }
    // Côté émetteur : rien n'est envoyé tant que le code n'est pas confirmé.
    if (activeTransfer.status == "AWAITING_CODE_CONFIRMATION") {
        androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
            Surface(shape = RoundedCornerShape(0.dp), color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("code de vérification", fontSize = 11.sp, letterSpacing = 3.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    Text(
                        activeTransfer.verificationCode ?: "------",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        letterSpacing = 8.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Ce code doit être identique sur ${activeTransfer.peerName}.", fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { viewModel.cancelOutgoingTransfer() }, shape = RoundedCornerShape(0.dp)) {
                            Text("annuler", fontSize = 12.sp, letterSpacing = 1.sp)
                        }
                        Button(onClick = { viewModel.confirmOutgoingCode() }, shape = RoundedCornerShape(0.dp)) {
                            Text("le code correspond", fontSize = 12.sp, letterSpacing = 1.sp)
                        }
                    }
                }
            }
        }
    }

    MinimalTheme {
        Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            // --- Sidebar ---
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(200.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
                    .padding(24.dp, 32.dp)
            ) {
                Text(
                    "seamless",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 2.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(48.dp))
                MinimalSidebarItem("envoyer", selectedTab == "SEND") { selectedTab = "SEND" }
                Spacer(Modifier.height(8.dp))
                MinimalSidebarItem("recevoir", selectedTab == "RECEIVE") { selectedTab = "RECEIVE" }
                Spacer(Modifier.height(8.dp))
                MinimalSidebarItem("historique", selectedTab == "HISTORY") { selectedTab = "HISTORY" }
                Spacer(Modifier.weight(1f))
                Text(
                    ipAddress,
                    fontSize = 10.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }

            // --- Main Content ---
            Box(modifier = Modifier.fillMaxSize().padding(48.dp)) {
                AnimatedContent(targetState = selectedTab) { target ->
                    when (target) {
                        "SEND" -> MinimalSendScreen(viewModel, ipAddress)
                        "RECEIVE" -> MinimalReceiveScreen(viewModel, ipAddress)
                        "HISTORY" -> MinimalHistoryScreen(viewModel)
                        else -> MinimalSendScreen(viewModel, ipAddress)
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingTransferDialog(state: ActiveTransferState, viewModel: SharedTransferViewModel) {
    androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
        Surface(shape = RoundedCornerShape(0.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("demande de transfert", fontSize = 11.sp, letterSpacing = 3.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Text(state.peerName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(state.peerIp, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(Modifier.height(8.dp))
                Text("code de vérification", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), letterSpacing = 1.sp)
                Text(
                    state.verificationCode ?: "------",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    letterSpacing = 8.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.rejectIncomingTransfer() },
                        shape = RoundedCornerShape(0.dp)
                    ) { Text("refuser", fontSize = 12.sp, letterSpacing = 1.sp) }
                    Button(
                        onClick = { viewModel.approveIncomingTransfer() },
                        shape = RoundedCornerShape(0.dp)
                    ) { Text("accepter", fontSize = 12.sp, letterSpacing = 1.sp) }
                }
            }
        }
    }
}

@Composable
fun MinimalSidebarItem(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(40.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shape = RoundedCornerShape(0.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                letterSpacing = 1.sp,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MinimalSendScreen(viewModel: SharedTransferViewModel, localIp: String) {
    var isDragging by remember { mutableStateOf(false) }
    var targetIp by remember { mutableStateOf("") }
    var targetPort by remember { mutableStateOf("8282") }
    val activeTransfer by viewModel.activeTransfer.collectAsState()

    fun selectAndSendFile() {
        val fileChooser = JFileChooser().apply {
            dialogTitle = "Sélectionner un fichier ou dossier"
            isMultiSelectionEnabled = false
            fileSelectionMode = JFileChooser.FILES_AND_DIRECTORIES
        }
        if (fileChooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            val file = fileChooser.selectedFile
            val port = targetPort.toIntOrNull() ?: 8282
            viewModel.sendFile(targetIp.ifEmpty { "127.0.0.1" }, port, file.absolutePath)
        }
    }

    fun sendClipboard() {
        try {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            val text = clipboard.getData(DataFlavor.stringFlavor) as? String ?: return
            val port = targetPort.toIntOrNull() ?: 8282
            viewModel.sendClipboardText(targetIp.ifEmpty { "127.0.0.1" }, port, text)
        } catch (e: Exception) {
            println("[DesktopUI] Clipboard read failed: ${e.message}")
        }
    }

    DisposableEffect(Unit) {
        val dropTarget = object : DropTarget() {
            override fun dragEnter(dtde: DropTargetDragEvent) { isDragging = true }
            override fun dragExit(dte: DropTargetEvent) { isDragging = false }
            override fun drop(dtde: DropTargetDropEvent) {
                isDragging = false
                dtde.acceptDrop(DnDConstants.ACTION_COPY)
                if (dtde.transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    @Suppress("UNCHECKED_CAST")
                    val files = dtde.transferable.getTransferData(DataFlavor.javaFileListFlavor) as List<File>
                    files.firstOrNull()?.let { file ->
                        val port = targetPort.toIntOrNull() ?: 8282
                        viewModel.sendFile(targetIp.ifEmpty { "127.0.0.1" }, port, file.absolutePath)
                    }
                    dtde.dropComplete(true)
                }
            }
        }
        onDispose { }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        // Destination fields
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = targetIp,
                onValueChange = { targetIp = it },
                label = { Text("IP de destination", fontSize = 11.sp) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(0.dp)
            )
            OutlinedTextField(
                value = targetPort,
                onValueChange = { targetPort = it },
                label = { Text("Port", fontSize = 11.sp) },
                modifier = Modifier.width(100.dp),
                singleLine = true,
                shape = RoundedCornerShape(0.dp)
            )
        }
        
        Spacer(Modifier.height(16.dp))
        
        val discoveredDevices by viewModel.discoveredDevices.collectAsState()
        val isDiscovering by viewModel.isDiscovering.collectAsState()
        
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Appareils à proximité", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            TextButton(
                onClick = { viewModel.toggleDiscovery() },
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(if (isDiscovering) "Arrêter" else "Rechercher", fontSize = 11.sp)
            }
        }
        
        if (discoveredDevices.isEmpty()) {
            Text("Aucun appareil détecté", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
        } else {
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                items(discoveredDevices.size) { index ->
                    val device = discoveredDevices[index]
                    Surface(
                        onClick = {
                            targetIp = device.ip
                            targetPort = device.port.toString()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).background(Color.Green, androidx.compose.foundation.shape.CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(device.name, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Drop zone
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .border(
                    width = if (isDragging) 2.dp else 1.dp,
                    color = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(0.dp)
                )
                .onPointerEvent(PointerEventType.Enter) { isDragging = true }
                .onPointerEvent(PointerEventType.Exit) { isDragging = false },
            color = if (isDragging) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
            onClick = { selectAndSendFile() }
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("⌘", fontSize = 48.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text("glissez un fichier ici ou cliquez pour parcourir", fontSize = 13.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        }

        Spacer(Modifier.height(16.dp))

        // Clipboard button
        OutlinedButton(
            onClick = { sendClipboard() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(0.dp),
            enabled = targetIp.isNotEmpty()
        ) {
            Text("envoyer le presse-papiers", fontSize = 12.sp, letterSpacing = 1.sp)
        }

        // Transfer progress
        if (activeTransfer.status == "TRANSFERRING" || activeTransfer.status == "COMPLETED" || activeTransfer.status == "FAILED") {
            Spacer(Modifier.height(24.dp))
            val progress = activeTransfer.progress
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = when (activeTransfer.status) {
                    "FAILED" -> MaterialTheme.colorScheme.error
                    "COMPLETED" -> Color(0xFF10B981)
                    else -> MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )
            Spacer(Modifier.height(8.dp))
            val etaText = if (activeTransfer.etaSeconds > 0) " • ~${activeTransfer.etaSeconds}s" else ""
            val statusText = when (activeTransfer.status) {
                "COMPLETED" -> "✓ Terminé"
                "FAILED" -> "✗ ${activeTransfer.errorMessage}"
                else -> "${(progress * 100).toInt()}% • ${String.format("%.1f Mbps", activeTransfer.speedMbps)}$etaText"
            }
            Text(statusText, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            if (activeTransfer.status == "COMPLETED" || activeTransfer.status == "FAILED") {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { viewModel.dismissActiveTransferState() }) {
                    Text("fermer", fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun MinimalReceiveScreen(viewModel: SharedTransferViewModel, ipAddress: String) {
    val activePort by viewModel.activeServerPort.collectAsState()
    val activeTransfer by viewModel.activeTransfer.collectAsState()

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("en attente", fontSize = 11.sp, letterSpacing = 3.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
        Spacer(Modifier.height(32.dp))

        // QR Code
        Surface(
            modifier = Modifier.size(240.dp),
            shape = RoundedCornerShape(0.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                if (activePort > 0) {
                    com.aistudio.seamlessshare.ui.qr.QrCodeImage(
                        "seamless-share://$ipAddress:$activePort",
                        512,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(Modifier.height(48.dp))
        Text(ipAddress, fontSize = 14.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(if (activePort > 0) "port: $activePort" else "démarrage...", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))

        // Receive progress
        if (activeTransfer.status == "TRANSFERRING" && activeTransfer.direction == "RECEIVE") {
            Spacer(Modifier.height(32.dp))
            LinearProgressIndicator(
                progress = { activeTransfer.progress },
                modifier = Modifier.fillMaxWidth(0.5f),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )
            Spacer(Modifier.height(8.dp))
            val etaText = if (activeTransfer.etaSeconds > 0) " • ~${activeTransfer.etaSeconds}s" else ""
            Text("${(activeTransfer.progress * 100).toInt()}%$etaText", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
        if (activeTransfer.status == "COMPLETED" && activeTransfer.direction == "RECEIVE") {
            Spacer(Modifier.height(16.dp))
            Text("✓ Fichier reçu", fontSize = 12.sp, color = Color(0xFF10B981))
            activeTransfer.localSavedPath?.let { path ->
                TextButton(onClick = { Desktop.getDesktop().open(File(path).parentFile) }) {
                    Text("ouvrir le dossier", fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun MinimalHistoryScreen(viewModel: SharedTransferViewModel) {
    val transfers by viewModel.transferHistory.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("historique", fontSize = 11.sp, letterSpacing = 3.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            if (transfers.isNotEmpty()) {
                TextButton(onClick = { viewModel.clearAllHistory() }) {
                    Text("effacer tout", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(32.dp))
        if (transfers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("aucun transfert", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), letterSpacing = 1.sp)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.fillMaxWidth()) {
                items(transfers.take(50)) { transfer ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(transfer.fileName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                formatFileSize(transfer.fileSize) + " • ${transfer.peerName} • ${transfer.status}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                        Row {
                            transfer.localPath?.let { path ->
                                IconButton(onClick = { try { Desktop.getDesktop().open(File(path).parentFile) } catch (_: Exception) {} }, modifier = Modifier.size(24.dp)) {
                                    Text("📂", fontSize = 12.sp)
                                }
                            }
                            Text(
                                if (transfer.direction == "SEND") "→" else "←",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatFileSize(size: Long): String {
    return when {
        size < 1024 -> "$size B"
        size < 1024 * 1024 -> "${size / 1024} KB"
        size < 1024 * 1024 * 1024 -> "${size / (1024 * 1024)} MB"
        else -> "${size / (1024 * 1024 * 1024)} GB"
    }
}