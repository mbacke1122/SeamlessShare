package com.aistudio.seamlessshare.ui.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.seamlessshare.data.LOCAL_STORAGE_PEER
import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.getDesktopIpAddress
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.ui.*
import com.aistudio.seamlessshare.ui.theme.SuccessColor
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import com.aistudio.seamlessshare.viewmodel.DesktopTransferViewModel
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.swing.JFileChooser

// ============================================================================================
// État de l'interface desktop
// ============================================================================================

enum class DesktopTab(val label: String, val icon: ImageVector) {
    SEND("Envoyer", Icons.Outlined.Upload),
    RECEIVE("Recevoir", Icons.Outlined.Download),
    HISTORY("Historique", Icons.Outlined.History)
}

private val FINISHED_STATES = setOf("IDLE", "COMPLETED", "FAILED")

/**
 * État et actions de l'interface, partagés entre l'écran et la fenêtre (raccourcis clavier).
 *
 * L'envoi accepte les deux ordres : choisir l'appareil puis le fichier, ou déposer le fichier
 * puis cliquer sur l'appareil (le fichier attend alors dans [pendingPaths]).
 */
class DesktopUiState(val viewModel: DesktopTransferViewModel) {
    var tab by mutableStateOf(DesktopTab.SEND)
    var selectedDevice by mutableStateOf<DiscoveryDevice?>(null)
    var pendingPaths by mutableStateOf<List<String>>(emptyList())
    var showManualDialog by mutableStateOf(false)
    var showThemeDialog by mutableStateOf(false)
    var notice by mutableStateOf<String?>(null)

    /** Fenêtre parente des sélecteurs de fichiers (renseignée par la fenêtre principale). */
    var window: Frame? = null

    private val isBusy: Boolean
        get() = viewModel.activeTransfer.value.status !in FINISHED_STATES

    fun send(paths: List<String>) {
        if (paths.isEmpty()) return
        tab = DesktopTab.SEND
        if (isBusy) {
            notice = "Un transfert est déjà en cours. Attendez sa fin ou annulez-le."
            return
        }
        val target = selectedDevice
        if (target == null) {
            pendingPaths = paths
            notice = null
        } else {
            pendingPaths = emptyList()
            notice = null
            viewModel.sendFiles(target.ip, target.port, paths)
        }
    }

    fun selectDevice(device: DiscoveryDevice) {
        selectedDevice = device
        notice = null
        if (pendingPaths.isNotEmpty()) {
            val paths = pendingPaths
            pendingPaths = emptyList()
            send(paths)
        }
    }

    fun pickFiles() {
        // Sélecteur natif de Windows (et non celui de Swing), avec sélection multiple.
        val dialog = FileDialog(window, "Choisir les fichiers à envoyer", FileDialog.LOAD).apply {
            isMultipleMode = true
        }
        dialog.isVisible = true
        send(dialog.files.map { it.absolutePath })
    }

    fun pickFolder() {
        val chooser = JFileChooser().apply {
            dialogTitle = "Choisir un dossier à envoyer"
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        }
        if (chooser.showOpenDialog(window) == JFileChooser.APPROVE_OPTION) {
            send(listOf(chooser.selectedFile.absolutePath))
        }
    }

    fun sendClipboard() {
        tab = DesktopTab.SEND
        val target = selectedDevice
        if (target == null) {
            notice = "Choisissez d'abord l'appareil qui recevra le presse-papiers."
            return
        }
        if (isBusy) {
            notice = "Un transfert est déjà en cours. Attendez sa fin ou annulez-le."
            return
        }
        val text = try {
            Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
        } catch (_: Exception) {
            null
        }
        if (text.isNullOrEmpty()) {
            notice = "Le presse-papiers ne contient pas de texte."
            return
        }
        notice = null
        viewModel.sendClipboardText(target.ip, target.port, text)
    }

    /** Raccourcis clavier de la fenêtre. Renvoie true si la touche a été traitée. */
    fun handleKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        if (event.isCtrlPressed) {
            when (event.key) {
                Key.O -> { if (event.isShiftPressed) pickFolder() else pickFiles(); return true }
                // Ne reçoit Ctrl+V que si aucun champ de saisie ne l'a déjà utilisé.
                Key.V -> { sendClipboard(); return true }
                Key.One -> { tab = DesktopTab.SEND; return true }
                Key.Two -> { tab = DesktopTab.RECEIVE; return true }
                Key.Three -> { tab = DesktopTab.HISTORY; return true }
            }
        }
        if (event.key == Key.F5) {
            viewModel.refreshDiscovery()
            return true
        }
        return false
    }
}

// ============================================================================================
// Actions système
// ============================================================================================

private fun openFile(path: String) {
    try { Desktop.getDesktop().open(File(path)) } catch (e: Exception) { println("[DesktopUI] Ouverture impossible : ${e.message}") }
}

/** Ouvre l'Explorateur avec le fichier sélectionné (ou le dossier, hors Windows). */
fun revealInFolder(path: String) {
    val file = File(path)
    try {
        if (System.getProperty("os.name").lowercase().contains("win") && file.exists()) {
            ProcessBuilder("explorer.exe", "/select,", file.absolutePath).start()
        } else {
            Desktop.getDesktop().open(if (file.isDirectory) file else file.parentFile)
        }
    } catch (e: Exception) {
        println("[DesktopUI] Affichage dans le dossier impossible : ${e.message}")
    }
}

private fun copyToClipboard(text: String) {
    val selection = StringSelection(text)
    Toolkit.getDefaultToolkit().systemClipboard.setContents(selection, selection)
}

// ============================================================================================
// Écran principal
// ============================================================================================

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun DesktopMainScreen(ui: DesktopUiState) {
    val viewModel = ui.viewModel
    val activeTransfer by viewModel.activeTransfer.collectAsState()
    val currentTheme by viewModel.currentTheme.collectAsState()
    var isDragging by remember { mutableStateOf(false) }

    // Glisser-déposer sur toute la fenêtre, quel que soit l'onglet affiché.
    val dropTarget = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) { isDragging = true }
            override fun onExited(event: DragAndDropEvent) { isDragging = false }
            override fun onEnded(event: DragAndDropEvent) { isDragging = false }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDragging = false
                val transferable = event.awtTransferable
                if (!transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) return false
                @Suppress("UNCHECKED_CAST")
                val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File> ?: return false
                ui.send(files.map { it.absolutePath })
                return true
            }
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Box(
            Modifier.fillMaxSize().dragAndDropTarget(
                shouldStartDragAndDrop = { event -> event.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) },
                target = dropTarget
            )
        ) {
            Row(Modifier.fillMaxSize()) {
                SideNavigation(ui)
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (ui.tab) {
                            DesktopTab.SEND -> SendPane(ui)
                            DesktopTab.RECEIVE -> ReceivePane(ui)
                            DesktopTab.HISTORY -> HistoryPane(ui)
                        }
                    }
                    TransferPanel(activeTransfer, viewModel)
                }
            }

            if (isDragging) DropOverlay(ui.selectedDevice)
        }
    }

    when (activeTransfer.status) {
        "AWAITING_APPROVAL" -> CodeDialog(
            title = "Demande de transfert",
            message = "${activeTransfer.peerName} veut vous envoyer un fichier. N'acceptez que si ce code est le même sur son appareil.",
            state = activeTransfer,
            dismissLabel = "Refuser",
            confirmLabel = "Accepter",
            onDismiss = { viewModel.rejectIncomingTransfer() },
            onConfirm = { viewModel.approveIncomingTransfer() }
        )
        "AWAITING_CODE_CONFIRMATION" -> CodeDialog(
            title = "Vérifiez le code",
            message = "Ce code doit être identique sur ${activeTransfer.peerName}. S'il est différent, annulez : quelqu'un d'autre pourrait recevoir le fichier.",
            state = activeTransfer,
            dismissLabel = "Annuler",
            confirmLabel = "Le code correspond",
            onDismiss = { viewModel.cancelOutgoingTransfer() },
            onConfirm = { viewModel.confirmOutgoingCode() }
        )
    }

    if (ui.showManualDialog) {
        DirectIpDialog(
            initialIp = viewModel.directTargetIp.collectAsState().value,
            onDismiss = { ui.showManualDialog = false },
            onConfirm = { ip, port ->
                ui.showManualDialog = false
                viewModel.updateDirectIp(ip)
                ui.selectDevice(DiscoveryDevice(ip, ip, port))
            }
        )
    }

    if (ui.showThemeDialog) {
        ThemeSelectionDialog(
            currentTheme = currentTheme,
            onThemeSelected = { viewModel.setTheme(it) },
            onDismiss = { ui.showThemeDialog = false }
        )
    }
}

@Composable
private fun SideNavigation(ui: DesktopUiState) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        header = {
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = "Seamless Share", tint = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(Modifier.height(16.dp))
        }
    ) {
        DesktopTab.entries.forEachIndexed { index, tab ->
            WithTooltip("${tab.label}  (Ctrl+${index + 1})", placementRight = true) {
                NavigationRailItem(
                    selected = ui.tab == tab,
                    onClick = { ui.tab = tab },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    label = { Text(tab.label) },
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                )
            }
        }
        Spacer(Modifier.weight(1f))
        WithTooltip("Thème", placementRight = true) {
            IconButton(onClick = { ui.showThemeDialog = true }, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                Icon(Icons.Outlined.Palette, contentDescription = "Choisir un thème")
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

// ============================================================================================
// Envoyer
// ============================================================================================

@Composable
private fun SendPane(ui: DesktopUiState) {
    val viewModel = ui.viewModel
    val devices by viewModel.discoveredDevices.collectAsState()

    // Un appareil qui disparaît du réseau ne doit pas rester sélectionné.
    LaunchedEffect(devices) {
        val selected = ui.selectedDevice
        if (selected != null && selected.name != selected.ip && devices.none { it.name == selected.name }) {
            ui.selectedDevice = null
        }
    }

    Row(Modifier.fillMaxSize()) {
        DeviceList(ui, devices, Modifier.width(300.dp).fillMaxHeight())
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.weight(1f).fillMaxHeight().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            RecipientBanner(ui)
            DropZone(ui, Modifier.weight(1f).fillMaxWidth())
            ui.notice?.let { NoticeBar(it, onClose = { ui.notice = null }) }
        }
    }
}

@Composable
private fun DeviceList(ui: DesktopUiState, devices: List<DiscoveryDevice>, modifier: Modifier) {
    val viewModel = ui.viewModel
    val isDiscovering by viewModel.isDiscovering.collectAsState()

    Column(modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Appareils à proximité", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            WithTooltip("Relancer la recherche  (F5)") {
                IconButton(onClick = { viewModel.refreshDiscovery() }, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Relancer la recherche", modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (devices.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.WifiFind, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(12.dp))
                Text(if (isDiscovering) "Recherche en cours…" else "Aucun appareil trouvé", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ouvrez Seamless Share sur l'autre appareil, connecté au même Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(horizontal = 8.dp)) {
                items(devices, key = { it.name }) { device ->
                    DeviceRow(device, selected = ui.selectedDevice?.name == device.name, onClick = { ui.selectDevice(device) })
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { ui.showManualDialog = true },
            modifier = Modifier.padding(horizontal = 12.dp).pointerHoverIcon(PointerIcon.Hand)
        ) {
            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Saisir une adresse IP")
        }
    }
}

@Composable
private fun DeviceRow(device: DiscoveryDevice, selected: Boolean, onClick: () -> Unit) {
    WithTooltip("${device.ip}  ·  port ${device.port}") {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).pointerHoverIcon(PointerIcon.Hand)
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(deviceIcon(device.platform), contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(device.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(platformLabel(device.platform), style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.75f))
                }
                if (selected) Icon(Icons.Outlined.CheckCircle, contentDescription = "Sélectionné", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun RecipientBanner(ui: DesktopUiState) {
    val target = ui.selectedDevice
    val pending = ui.pendingPaths
    val (icon, text) = when {
        pending.isNotEmpty() -> Icons.Outlined.TouchApp to
            "${pending.size} élément${if (pending.size > 1) "s" else ""} prêt${if (pending.size > 1) "s" else ""} à partir : choisissez le destinataire dans la liste."
        target == null -> Icons.Outlined.ArrowBack to "Choisissez d'abord le destinataire dans la liste."
        else -> deviceIcon(target.platform) to "Destinataire : ${target.name}"
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (target != null && pending.isEmpty()) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (target != null && pending.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(text, modifier = Modifier.weight(1f), fontWeight = if (target != null) FontWeight.SemiBold else FontWeight.Normal)
            if (pending.isNotEmpty()) {
                TextButton(onClick = { ui.pendingPaths = emptyList() }) { Text("Annuler") }
            }
        }
    }
}

@Composable
private fun DropZone(ui: DesktopUiState, modifier: Modifier) {
    Surface(
        modifier = modifier.border(
            BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
            RoundedCornerShape(16.dp)
        ),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text("Glissez des fichiers ou des dossiers ici", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Plusieurs éléments ou un dossier partent dans une seule archive .zip.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WithTooltip("Ctrl+O") {
                    Button(onClick = { ui.pickFiles() }, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.InsertDriveFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choisir des fichiers…")
                    }
                }
                WithTooltip("Ctrl+Maj+O") {
                    OutlinedButton(onClick = { ui.pickFolder() }, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choisir un dossier…")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            WithTooltip("Ctrl+V") {
                TextButton(onClick = { ui.sendClipboard() }, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Envoyer le texte du presse-papiers")
                }
            }
        }
    }
}

@Composable
private fun DropOverlay(target: DiscoveryDevice?) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)).padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        ) {
            Column(Modifier.padding(horizontal = 48.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    if (target != null) "Déposez pour envoyer à ${target.name}" else "Déposez, puis choisissez le destinataire",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun NoticeBar(text: String, onClose: () -> Unit) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Fermer", modifier = Modifier.size(18.dp)) }
        }
    }
}

// ============================================================================================
// Recevoir
// ============================================================================================

@Composable
private fun ReceivePane(ui: DesktopUiState) {
    val viewModel = ui.viewModel
    val activePort by viewModel.activeServerPort.collectAsState()
    val history by viewModel.transferHistory.collectAsState()
    val ipAddress = remember { getDesktopIpAddress() }
    val received = history.filter { it.direction == "RECEIVE" }.take(5)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Recevoir", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val ready = activePort > 0
                    Box(Modifier.size(10.dp).background(if (ready) SuccessColor else MaterialTheme.colorScheme.outline, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Text(if (ready) "Prêt à recevoir" else "Démarrage…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                InfoRow("Visible sous le nom", viewModel.localDeviceName)
                InfoRow(
                    "Adresse pour un envoi manuel",
                    if (activePort > 0) "$ipAddress  ·  port $activePort" else "…",
                    monospace = true,
                    copyValue = if (activePort > 0) "$ipAddress:$activePort" else null
                )
                InfoRow("Fichiers enregistrés dans", viewModel.receiveDirectory.absolutePath, monospace = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.receiveDirectory.mkdirs(); openFile(viewModel.receiveDirectory.absolutePath) },
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Ouvrir le dossier")
                    }
                }
            }
        }

        if (received.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Derniers fichiers reçus", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { ui.tab = DesktopTab.HISTORY }) { Text("Tout l'historique") }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column {
                    received.forEach { HistoryRow(it, onRemove = { viewModel.deleteHistoryItem(it.id) }) }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, monospace: Boolean = false, copyValue: String? = null) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                value,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (copyValue != null) {
                WithTooltip("Copier") {
                    IconButton(onClick = { copyToClipboard(copyValue) }, modifier = Modifier.size(32.dp).pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

// ============================================================================================
// Historique
// ============================================================================================

@Composable
private fun HistoryPane(ui: DesktopUiState) {
    val viewModel = ui.viewModel
    val history by viewModel.transferHistory.collectAsState()

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Historique", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (history.isNotEmpty()) {
                WithTooltip("Vide la liste sans supprimer aucun fichier") {
                    TextButton(onClick = { viewModel.clearAllHistory() }) { Text("Vider la liste") }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Aucun transfert pour l'instant", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                LazyColumn {
                    items(history) { item -> HistoryRow(item, onRemove = { viewModel.deleteHistoryItem(item.id) }) }
                }
            }
        }
    }
}

/** Ligne d'historique : les actions apparaissent au survol, avec une infobulle explicite. */
@Composable
private fun HistoryRow(item: TransferEntity, onRemove: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val path = item.localPath
    val exists = path != null && File(path).exists()

    Row(
        Modifier.fillMaxWidth()
            .hoverable(interaction)
            .background(if (hovered) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (item.direction == "SEND") Icons.Outlined.Upload else Icons.Outlined.Download,
            contentDescription = if (item.direction == "SEND") "Envoyé" else "Reçu",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            WithTooltip(item.fileName) {
                Text(item.fileName, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val failed = item.status != "COMPLETED"
            Text(
                listOfNotNull(
                    formatFileSize(item.fileSize),
                    when {
                        item.peerName == LOCAL_STORAGE_PEER -> "dans le dossier de réception"
                        item.direction == "SEND" -> "vers ${item.peerName}"
                        else -> "de ${item.peerName}"
                    },
                    formatRelativeTime(item.timestamp),
                    if (failed) historyStatusLabel(item.status) else null
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(Modifier.alpha(if (hovered) 1f else 0f)) {
            if (exists) {
                RowAction(Icons.Outlined.OpenInNew, "Ouvrir") { openFile(path!!) }
                RowAction(Icons.Outlined.FolderOpen, "Afficher dans le dossier") { revealInFolder(path!!) }
            }
            RowAction(Icons.Outlined.Close, "Retirer de la liste (le fichier est conservé)", onRemove)
        }
    }
}

@Composable
private fun RowAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    WithTooltip(label) {
        IconButton(onClick = onClick, modifier = Modifier.size(36.dp).pointerHoverIcon(PointerIcon.Hand)) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ============================================================================================
// Transfert en cours (panneau non bloquant)
// ============================================================================================

@Composable
private fun TransferPanel(state: ActiveTransferState, viewModel: DesktopTransferViewModel) {
    val visibleStates = setOf("CONNECTING", "ZIPPING", "AWAITING_REMOTE_APPROVAL", "TRANSFERRING", "COMPLETED", "FAILED")
    if (state.status !in visibleStates) return

    val isText = state.fileName == "(texte)" || state.fileName == "(presse-papiers)"
    val title = when {
        state.status == "COMPLETED" && isText && state.direction == "RECEIVE" -> "Texte reçu et copié dans le presse-papiers"
        state.status == "COMPLETED" && isText -> "Texte envoyé"
        else -> transferStatusLabel(state.status, state.direction)
    }
    val accent = when (state.status) {
        "FAILED" -> MaterialTheme.colorScheme.error
        "COMPLETED" -> SuccessColor
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (state.status) {
                        "FAILED" -> Icons.Outlined.ErrorOutline
                        "COMPLETED" -> Icons.Outlined.CheckCircle
                        else -> if (state.direction == "RECEIVE") Icons.Outlined.Download else Icons.Outlined.Upload
                    },
                    contentDescription = null,
                    tint = accent
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, fontWeight = FontWeight.SemiBold)
                        if (state.peerName.isNotEmpty()) {
                            Text(
                                (if (state.direction == "RECEIVE") "  ·  de " else "  ·  vers ") + state.peerName,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (state.fileName.isNotEmpty() && !isText) {
                        Text(state.fileName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    when (state.status) {
                        "TRANSFERRING" -> {
                            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                            Text(
                                listOf(
                                    "${(state.progress * 100).toInt()} %",
                                    formatProgressBytes(state.bytesTransferred, state.fileSize),
                                    formatSpeed(state.speedMbps),
                                    formatEta(state.etaSeconds)
                                ).filter { it.isNotEmpty() }.joinToString("  ·  "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        "CONNECTING", "ZIPPING" -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        "AWAITING_REMOTE_APPROVAL" -> Text(
                            "Code ${formatVerificationCode(state.verificationCode)} confirmé. En attente de l'acceptation sur l'autre appareil…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        "FAILED" -> Text(
                            state.errorMessage ?: "Le transfert a échoué.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                when (state.status) {
                    "COMPLETED" -> {
                        val saved = state.localSavedPath
                        if (saved != null && state.direction == "RECEIVE") {
                            TextButton(onClick = { openFile(saved) }) { Text("Ouvrir") }
                            TextButton(onClick = { revealInFolder(saved) }) { Text("Afficher dans le dossier") }
                        }
                        IconButton(onClick = { viewModel.dismissActiveTransferState() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Fermer")
                        }
                    }
                    "FAILED" -> IconButton(onClick = { viewModel.dismissActiveTransferState() }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Fermer")
                    }
                    else -> OutlinedButton(onClick = { viewModel.cancelActiveTransfer() }, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                        Text("Annuler")
                    }
                }
            }
        }
    }
}

// ============================================================================================
// Dialogues de décision
// ============================================================================================

@Composable
private fun CodeDialog(
    title: String,
    message: String,
    state: ActiveTransferState,
    dismissLabel: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    // Échap = refuser ou annuler ; un clic à côté ne décide rien.
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnClickOutside = false)) {
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(
                Modifier.width(420.dp).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(state.peerName, fontWeight = FontWeight.Medium)
                Text(state.peerIp, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    formatVerificationCode(state.verificationCode),
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) { Text(dismissLabel) }
                    Button(onClick = onConfirm, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) { Text(confirmLabel) }
                }
            }
        }
    }
}

// ============================================================================================
// Utilitaires
// ============================================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WithTooltip(text: String, placementRight: Boolean = false, content: @Composable () -> Unit) {
    TooltipArea(
        tooltip = {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 4.dp
            ) {
                Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        },
        delayMillis = 500,
        tooltipPlacement = if (placementRight) {
            TooltipPlacement.ComponentRect(anchor = Alignment.CenterEnd, alignment = Alignment.CenterEnd, offset = DpOffset(8.dp, 0.dp))
        } else {
            TooltipPlacement.CursorPoint(offset = DpOffset(0.dp, 16.dp))
        }
    ) {
        content()
    }
}
