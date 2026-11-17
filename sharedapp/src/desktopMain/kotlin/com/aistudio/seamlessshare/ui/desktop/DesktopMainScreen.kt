package com.aistudio.seamlessshare.ui.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.seamlessshare.data.LOCAL_STORAGE_PEER
import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.getDesktopIpAddress
import com.aistudio.seamlessshare.network.ConnectionLink
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.ui.*
import com.aistudio.seamlessshare.ui.theme.SuccessColor
import com.aistudio.seamlessshare.ui.theme.ThemeNames
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import com.aistudio.seamlessshare.viewmodel.DesktopTransferViewModel
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import java.text.Normalizer
import javax.swing.JFileChooser

// ============================================================================================
// État de l'interface desktop
// ============================================================================================

enum class DesktopTab(val label: String, val icon: ImageVector) {
    SEND("Envoyer", Icons.Outlined.Upload),
    RECEIVE("Recevoir", Icons.Outlined.Download),
    PORTAL("Portail web", Icons.Outlined.Language),
    HISTORY("Historique", Icons.Outlined.History)
}

private val FINISHED_STATES = setOf("IDLE", "COMPLETED", "FAILED")
private val PILL_STATES = setOf("CONNECTING", "ZIPPING", "AWAITING_REMOTE_APPROVAL", "TRANSFERRING", "COMPLETED", "FAILED")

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
    var showQrDialog by mutableStateOf(false)
    var showPalette by mutableStateOf(false)
    var notice by mutableStateOf<String?>(null)

    /** Fenêtre parente des sélecteurs de fichiers (renseignée par la fenêtre principale). */
    var window: Frame? = null

    private val isBusy: Boolean
        get() = viewModel.activeTransfer.value.status !in FINISHED_STATES

    fun send(paths: List<String>) {
        if (paths.isEmpty()) return
        // Sur l'onglet Portail web, un fichier déposé ou choisi est partagé sur le portail.
        if (tab == DesktopTab.PORTAL) {
            shareOnPortal(paths)
            return
        }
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

    var portalNotice by mutableStateOf<String?>(null)

    fun shareOnPortal(paths: List<String>) {
        val ignored = viewModel.addSharedFiles(paths)
        portalNotice = if (ignored > 0) {
            "Les dossiers ne peuvent pas être partagés sur le portail. Envoyez-les en .zip, ou partagez leurs fichiers."
        } else null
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
        if (tab == DesktopTab.PORTAL) {
            portalNotice = "Les dossiers ne peuvent pas être partagés sur le portail. Ajoutez leurs fichiers."
            return
        }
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
                Key.K -> { showPalette = true; return true }
                Key.O -> { if (event.isShiftPressed) pickFolder() else pickFiles(); return true }
                // Ne reçoit Ctrl+V que si aucun champ de saisie ne l'a déjà utilisé.
                Key.V -> { sendClipboard(); return true }
                Key.One -> { tab = DesktopTab.SEND; return true }
                Key.Two -> { tab = DesktopTab.RECEIVE; return true }
                Key.Three -> { tab = DesktopTab.PORTAL; return true }
                Key.Four -> { tab = DesktopTab.HISTORY; return true }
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
        BoxWithConstraints(
            Modifier.fillMaxSize().dragAndDropTarget(
                shouldStartDragAndDrop = { event -> event.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) },
                target = dropTarget
            )
        ) {
            val compactSidebar = maxWidth < 1000.dp
            val showPill = activeTransfer.status in PILL_STATES
            Row(Modifier.fillMaxSize()) {
                Sidebar(ui, compact = compactSidebar)
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val bottom = if (showPill) 96.dp else 0.dp
                    Box(Modifier.fillMaxSize().padding(bottom = bottom)) {
                        when (ui.tab) {
                            DesktopTab.SEND -> SendPane(ui)
                            DesktopTab.RECEIVE -> ReceivePane(ui)
                            DesktopTab.PORTAL -> PortalPane(ui)
                            DesktopTab.HISTORY -> HistoryPane(ui)
                        }
                    }
                    if (showPill) {
                        DesktopTransferPill(
                            activeTransfer, viewModel,
                            Modifier.align(Alignment.BottomCenter).padding(20.dp).widthIn(max = 720.dp).fillMaxWidth()
                        )
                    }
                }
            }

            if (isDragging) DropOverlay(ui.selectedDevice, toPortal = ui.tab == DesktopTab.PORTAL)
        }
    }

    when (activeTransfer.status) {
        "AWAITING_APPROVAL" -> CodeDialog(
            title = "${activeTransfer.peerName.ifEmpty { "Un appareil" }} veut vous envoyer un fichier",
            message = "N'acceptez que si ce code est le même sur l'appareil qui envoie.",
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

    if (ui.showQrDialog) ConnectionQrDialog(ui, onDismiss = { ui.showQrDialog = false })
    if (ui.showPalette) CommandPalette(ui, onDismiss = { ui.showPalette = false })
}

// ============================================================================================
// Barre latérale
// ============================================================================================

@Composable
private fun Sidebar(ui: DesktopUiState, compact: Boolean) {
    val viewModel = ui.viewModel
    val activePort by viewModel.activeServerPort.collectAsState()
    val (logoFill, logoOn) = selectedDeviceColors()

    Column(
        Modifier.width(if (compact) 76.dp else 240.dp).fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = if (compact) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(logoFill), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Bolt, contentDescription = if (compact) "Seamless Share" else null, tint = logoOn)
            }
            if (!compact) {
                Spacer(Modifier.width(10.dp))
                Text("Seamless Share", style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(10.dp))

        // Palette de commandes (Ctrl+K).
        WithTooltip("Rechercher une action  (Ctrl+K)", placementRight = compact) {
            Surface(
                onClick = { ui.showPalette = true },
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.then(if (compact) Modifier else Modifier.fillMaxWidth()).focusRing(14.dp)
                    .pointerHoverIcon(PointerIcon.Hand).semantics { contentDescription = "Rechercher une action" }
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!compact) {
                        Spacer(Modifier.width(10.dp))
                        Text("Rechercher…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        KeyHint("Ctrl K")
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DesktopTab.entries.forEachIndexed { index, tab ->
                val selected = ui.tab == tab
                WithTooltip("${tab.label}  (Ctrl+${index + 1})", placementRight = true) {
                    Row(
                        Modifier.then(if (compact) Modifier.size(52.dp) else Modifier.fillMaxWidth().heightIn(min = 44.dp))
                            .focusRing(14.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow)
                            .selectable(selected = selected, role = Role.Tab, onClick = { ui.tab = tab })
                            .pointerHoverIcon(PointerIcon.Hand)
                            .semantics { contentDescription = tab.label }
                            .padding(horizontal = if (compact) 0.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start
                    ) {
                        Icon(
                            tab.icon, contentDescription = null, modifier = Modifier.size(20.dp),
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!compact) {
                            Spacer(Modifier.width(12.dp))
                            Text(
                                tab.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            KeyHint("Ctrl ${index + 1}")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Cet ordinateur : nom et état de la réception.
        if (compact) {
            WithTooltip(if (activePort > 0) "Prêt à recevoir" else "Démarrage…", placementRight = true) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (activePort > 0) SuccessColor else MaterialTheme.colorScheme.outline))
            }
        } else {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (activePort > 0) SuccessColor else MaterialTheme.colorScheme.outline))
                        Spacer(Modifier.width(8.dp))
                        Text(if (activePort > 0) "Prêt à recevoir" else "Démarrage…", style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        viewModel.localDeviceName, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        WithTooltip("Thème", placementRight = true) {
            IconButton(onClick = { ui.showThemeDialog = true }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                Icon(Icons.Outlined.Contrast, contentDescription = "Choisir un thème", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Raccourci clavier affiché en petites capitales de chasse fixe. */
@Composable
private fun KeyHint(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        MonoText(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ============================================================================================
// Envoyer
// ============================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SendPane(ui: DesktopUiState) {
    val viewModel = ui.viewModel
    val devices by viewModel.discoveredDevices.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()

    // Un appareil qui disparaît du réseau ne doit pas rester sélectionné.
    LaunchedEffect(devices) {
        val selected = ui.selectedDevice
        if (selected != null && selected.name != selected.ip && devices.none { it.name == selected.name }) {
            ui.selectedDevice = null
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val showActivity = maxWidth >= 900.dp
        // Fenêtre basse ou grand texte : l'écran défile et le radar garde une hauteur fixe.
        val roomy = maxHeight >= 620.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .then(if (roomy) Modifier else Modifier.verticalScroll(rememberScrollState()))
                    .padding(horizontal = 32.dp, vertical = 28.dp)
            ) {
                ScreenTitle(
                    "Envoyer",
                    status = when (devices.size) {
                        0 -> "Recherche des appareils à proximité…"
                        1 -> "1 appareil à proximité · recherche en continu"
                        else -> "${devices.size} appareils à proximité · recherche en continu"
                    },
                    statusDot = true
                ) {
                    WithTooltip("Le téléphone scanne ce code pour vous choisir") {
                        OutlinedButton(onClick = { ui.showQrDialog = true }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mon QR code")
                        }
                    }
                    OutlinedButton(onClick = { ui.showManualDialog = true }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                        Text("Adresse IP")
                    }
                    WithTooltip("Relancer la recherche  (F5)") {
                        IconButton(onClick = { viewModel.refreshDiscovery() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Relancer la recherche")
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))

                DeviceRadar(
                    devices = devices,
                    selectedName = ui.selectedDevice?.name,
                    isSearching = isDiscovering || devices.isEmpty(),
                    onSelect = { ui.selectDevice(it) },
                    modifier = (if (roomy) Modifier.weight(1f) else Modifier.height(340.dp)).fillMaxWidth(),
                    centerLabel = "Cet ordinateur",
                    emptyHint = "Ouvrez Seamless Share sur l'autre appareil, connecté au même Wi-Fi. Un téléphone peut aussi scanner votre QR code.",
                    emptyAction = {
                        Button(onClick = { ui.showQrDialog = true }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Afficher mon QR code")
                        }
                    }
                )
                Spacer(Modifier.height(16.dp))

                RecipientLine(ui)
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = { ui.pickFiles() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.InsertDriveFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choisir des fichiers")
                        Spacer(Modifier.width(10.dp))
                        MonoText("Ctrl O", style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current)
                    }
                    OutlinedButton(onClick = { ui.pickFolder() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Dossier")
                        Spacer(Modifier.width(10.dp))
                        KeyHint("Ctrl Maj O")
                    }
                    OutlinedButton(onClick = { ui.sendClipboard() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Presse-papiers")
                        Spacer(Modifier.width(10.dp))
                        KeyHint("Ctrl V")
                    }
                    Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) {
                        Text(
                            "ou glissez des fichiers n'importe où",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                ui.notice?.let {
                    Spacer(Modifier.height(12.dp))
                    NoticeBar(it, onClose = { ui.notice = null })
                }
            }
            if (showActivity) {
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ActivityPanel(ui, Modifier.width(300.dp).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun RecipientLine(ui: DesktopUiState) {
    val target = ui.selectedDevice
    val pending = ui.pendingPaths
    Row(verticalAlignment = Alignment.CenterVertically) {
        val text = when {
            pending.isNotEmpty() ->
                "${pending.size} élément${if (pending.size > 1) "s" else ""} prêt${if (pending.size > 1) "s" else ""} à partir : choisissez l'appareil sur le radar."
            target == null -> "Choisissez l'appareil sur le radar, puis ce que vous envoyez."
            else -> "Envoyer à ${target.name}"
        }
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = if (target != null && pending.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (pending.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { ui.pendingPaths = emptyList() }, modifier = Modifier.focusRing()) { Text("Annuler") }
        }
    }
}

/** Panneau « Activité » : les derniers transferts, à droite de l'écran Envoyer. */
@Composable
private fun ActivityPanel(ui: DesktopUiState, modifier: Modifier) {
    val history by ui.viewModel.transferHistory.collectAsState()
    val recent = history.take(8)
    Column(modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(vertical = 28.dp)) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Activité", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (history.isNotEmpty()) {
                TextButton(onClick = { ui.tab = DesktopTab.HISTORY }, modifier = Modifier.focusRing()) { Text("Tout voir") }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (recent.isEmpty()) {
            Text(
                "Les fichiers envoyés et reçus apparaîtront ici.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(recent, key = { it.id }) { item ->
                    HistoryRow(item, compact = true, onRemove = { ui.viewModel.deleteHistoryItem(item.id) })
                }
            }
        }
    }
}

@Composable
private fun DropOverlay(target: DiscoveryDevice?, toPortal: Boolean) {
    val (fill, onFill) = selectedDeviceColors()
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)).padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = fill, contentColor = onFill) {
            Column(Modifier.padding(horizontal = 56.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    when {
                        toPortal -> "Déposez pour partager sur le portail web"
                        target != null -> "Déposez pour envoyer à ${target.name}"
                        else -> "Déposez, puis choisissez l'appareil"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }
    }
}

@Composable
private fun NoticeBar(text: String, onClose: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            IconButton(onClick = onClose, modifier = Modifier.focusRing()) { Icon(Icons.Outlined.Close, contentDescription = "Fermer", modifier = Modifier.size(18.dp)) }
        }
    }
}

// ============================================================================================
// Recevoir
// ============================================================================================

@Composable
private fun PaneColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        content = content
    )
}

@Composable
private fun SignalCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
private fun ReceivePane(ui: DesktopUiState) {
    val viewModel = ui.viewModel
    val activePort by viewModel.activeServerPort.collectAsState()
    val history by viewModel.transferHistory.collectAsState()
    val ipAddress = remember { getDesktopIpAddress() }
    val received = history.filter { it.direction == "RECEIVE" }.take(5)

    PaneColumn {
        ScreenTitle(
            "Recevoir",
            status = if (activePort > 0) "Prêt · visible sous « ${viewModel.localDeviceName} »" else "Démarrage…",
            statusDot = activePort > 0
        )

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
            SignalCard(Modifier.width(300.dp).fillMaxHeight()) {
                Text("Depuis un téléphone", style = MaterialTheme.typography.titleMedium)
                val link = if (activePort > 0) ConnectionLink.build(ipAddress, activePort, viewModel.localDeviceName) else null
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (link != null) {
                        QrCode(link, description = "QR code de connexion à cet ordinateur", modifier = Modifier.size(220.dp))
                    } else {
                        Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                }
                Text(
                    "Dans Seamless Share sur le téléphone : Envoyer › Scanner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SignalCard(Modifier.weight(1f).fillMaxHeight()) {
                Text("Cet ordinateur", style = MaterialTheme.typography.titleMedium)
                InfoRow("Visible sous le nom", viewModel.localDeviceName)
                InfoRow(
                    "Adresse pour un envoi manuel",
                    if (activePort > 0) "$ipAddress  ·  port $activePort" else "…",
                    monospace = true,
                    copyValue = if (activePort > 0) "$ipAddress:$activePort" else null
                )
                InfoRow("Fichiers enregistrés dans", viewModel.receiveDirectory.absolutePath, monospace = true)
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = { viewModel.receiveDirectory.mkdirs(); openFile(viewModel.receiveDirectory.absolutePath) },
                    modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ouvrir le dossier")
                }
            }
        }

        if (received.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Derniers fichiers reçus", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { ui.tab = DesktopTab.HISTORY }, modifier = Modifier.focusRing()) { Text("Tout l'historique") }
            }
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    received.forEach { HistoryRow(it, onRemove = { viewModel.deleteHistoryItem(it.id) }) }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, monospace: Boolean = false, copyValue: String? = null) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (monospace) {
                MonoText(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
            } else {
                Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
            }
            if (copyValue != null) {
                WithTooltip("Copier") {
                    IconButton(onClick = { copyToClipboard(copyValue) }, modifier = Modifier.focusRing().size(32.dp).pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

/** QR code de connexion en grand, ouvert depuis l'écran Envoyer ou la palette de commandes. */
@Composable
private fun ConnectionQrDialog(ui: DesktopUiState, onDismiss: () -> Unit) {
    val viewModel = ui.viewModel
    val activePort by viewModel.activeServerPort.collectAsState()
    val ipAddress = remember { getDesktopIpAddress() }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.width(380.dp).verticalScroll(rememberScrollState()).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Scannez avec le téléphone", style = MaterialTheme.typography.titleLarge)
                if (activePort > 0) {
                    QrCode(ConnectionLink.build(ipAddress, activePort, viewModel.localDeviceName), "QR code de connexion à cet ordinateur", Modifier.size(260.dp))
                    MonoText("$ipAddress  ·  port $activePort", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                Text(
                    "Dans Seamless Share sur le téléphone : Envoyer › Scanner. Le téléphone pourra ensuite vous envoyer des fichiers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).focusRing()) { Text("Fermer") }
            }
        }
    }
}

// ============================================================================================
// Portail web
// ============================================================================================

@Composable
private fun PortalPane(ui: DesktopUiState) {
    val viewModel = ui.viewModel
    val active by viewModel.isWebPortalActive.collectAsState()
    val clients by viewModel.webPortalClients.collectAsState()
    val error by viewModel.webPortalError.collectAsState()

    PaneColumn {
        ScreenTitle(
            "Portail web",
            status = when {
                !active -> "Fermé · pour les appareils sans l'application"
                clients.isEmpty() -> "Ouvert sur le réseau Wi-Fi"
                else -> "Ouvert · ${clients.size} navigateur${if (clients.size > 1) "s" else ""} connecté${if (clients.size > 1) "s" else ""}"
            },
            statusDot = active
        ) {
            Text(if (active) "Ouvert" else "Fermé", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Switch(
                checked = active,
                onCheckedChange = { viewModel.toggleWebPortal() },
                colors = readableSwitchColors(),
                modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand).semantics { contentDescription = "Portail web" }
            )
        }
        error?.let { NoticeBar(it, onClose = {}) }
        ui.portalNotice?.let { NoticeBar(it, onClose = { ui.portalNotice = null }) }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
            PortalAccessCard(viewModel, active, Modifier.width(320.dp).fillMaxHeight())
            SharedFilesCard(ui, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun PortalAccessCard(viewModel: DesktopTransferViewModel, active: Boolean, modifier: Modifier) {
    val port by viewModel.webPortalPort.collectAsState()
    val pin by viewModel.webPortalPin.collectAsState()
    val accessPath by viewModel.webPortalAccessPath.collectAsState()
    val clients by viewModel.webPortalClients.collectAsState()
    val ipAddress = remember { getDesktopIpAddress() }
    val url = "http://$ipAddress:$port"

    SignalCard(modifier) {
        if (!active || accessPath == null) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Text("Le portail est fermé", style = MaterialTheme.typography.titleMedium)
            Text(
                "Ouvrez-le pour obtenir un QR code et une adresse à ouvrir dans un navigateur. Un code protège l'accès.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = { viewModel.toggleWebPortal() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) { Text("Ouvrir le portail") }
        } else {
            Text("Scannez avec l'appareil photo", style = MaterialTheme.typography.titleMedium)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                QrCode(url + accessPath, description = "QR code d'accès au portail web", modifier = Modifier.size(220.dp))
            }
            Text("Le portail s'ouvre directement, sans code.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Ou ouvrez cette adresse", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonoText(url, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                WithTooltip("Copier l'adresse") {
                    IconButton(onClick = { copyToClipboard(url) }, modifier = Modifier.focusRing().size(32.dp).pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier l'adresse", modifier = Modifier.size(16.dp))
                    }
                }
            }
            Text("puis saisissez le code", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            VerificationCode(pin, style = MaterialTheme.typography.headlineLarge)
            if (clients.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Navigateurs connectés", style = MaterialTheme.typography.titleSmall)
                clients.forEach { ip ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(SuccessColor, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        MonoText(ip, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedFilesCard(ui: DesktopUiState, modifier: Modifier) {
    val viewModel = ui.viewModel
    val shared by viewModel.sharedFiles.collectAsState()
    val upload by viewModel.portalUpload.collectAsState()

    SignalCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Fichiers à télécharger", style = MaterialTheme.typography.titleMedium)
                Text("Seuls ces fichiers sont visibles dans le navigateur.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            WithTooltip("Ctrl+O") {
                Button(onClick = { ui.pickFiles() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ajouter des fichiers")
                }
            }
        }

        if (shared.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 160.dp)
                    .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline), MaterialTheme.shapes.medium)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Glissez des fichiers ici pour les partager.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        } else {
            Column {
                shared.forEach { file ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        FileBadge(Icons.Outlined.InsertDriveFile, MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            WithTooltip(file.name) {
                                Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                if (file.exists()) formatFileSize(file.length()) else "Fichier introuvable",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (file.exists()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                            )
                        }
                        RowAction(Icons.Outlined.Close, "Ne plus partager (le fichier est conservé)") { viewModel.removeSharedFile(file) }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            "Les fichiers envoyés depuis un navigateur arrivent dans ${viewModel.receiveDirectory.absolutePath}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        upload?.let { current ->
            Text("Réception de ${current.fileName}", style = MaterialTheme.typography.titleSmall)
            LinearProgressIndicator(
                progress = { if (current.total > 0) current.bytes.toFloat() / current.total else 0f },
                modifier = Modifier.fillMaxWidth()
            )
            MonoText(formatProgressBytes(current.bytes, current.total), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 28.dp)) {
        ScreenTitle(
            "Historique",
            status = if (history.isEmpty()) null else "${history.size} transfert${if (history.size > 1) "s" else ""}"
        ) {
            if (history.isNotEmpty()) {
                WithTooltip("Vide la liste sans supprimer aucun fichier") {
                    TextButton(onClick = { viewModel.clearAllHistory() }, modifier = Modifier.focusRing()) { Text("Vider la liste") }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(28.dp))
                    }
                    Text("Aucun transfert pour l'instant", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Envoyez un fichier, ou montrez votre QR code à un téléphone pour qu'il vous en envoie.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { ui.tab = DesktopTab.SEND }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) { Text("Envoyer des fichiers") }
                        OutlinedButton(onClick = { ui.showQrDialog = true }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) { Text("Afficher mon QR code") }
                    }
                }
            }
        } else {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(history, key = { it.id }) { item -> HistoryRow(item, onRemove = { viewModel.deleteHistoryItem(item.id) }) }
                }
            }
        }
    }
}

@Composable
private fun FileBadge(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, contentDescription: String? = null) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

/** Ligne d'historique : les actions apparaissent au survol et au focus, avec une infobulle explicite. */
@Composable
private fun HistoryRow(item: TransferEntity, compact: Boolean = false, onRemove: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var actionsFocused by remember { mutableStateOf(false) }
    val path = item.localPath
    val exists = path != null && File(path).exists()
    val failed = item.status != "COMPLETED"

    Row(
        Modifier.fillMaxWidth()
            .hoverable(interaction)
            .background(if (hovered) MaterialTheme.colorScheme.surfaceContainerHighest else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = if (compact) 20.dp else 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileBadge(
            if (item.direction == "SEND") Icons.Outlined.Upload else Icons.Outlined.Download,
            if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            contentDescription = if (item.direction == "SEND") "Envoyé" else "Reçu"
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            WithTooltip(item.fileName) {
                Text(item.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                listOfNotNull(
                    if (compact) formatRelativeTime(item.timestamp) else formatFileSize(item.fileSize),
                    when {
                        item.peerName == LOCAL_STORAGE_PEER -> if (compact) "reçu" else "dans le dossier de réception"
                        item.direction == "SEND" -> "vers ${item.peerName}"
                        else -> "de ${item.peerName}"
                    },
                    if (compact) null else formatRelativeTime(item.timestamp),
                    if (failed) historyStatusLabel(item.status) else null
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(Modifier.onFocusChanged { actionsFocused = it.hasFocus }.alpha(if (hovered || actionsFocused) 1f else 0f)) {
            if (exists) {
                RowAction(Icons.Outlined.OpenInNew, "Ouvrir") { openFile(path!!) }
                if (!compact) RowAction(Icons.Outlined.FolderOpen, "Afficher dans le dossier") { revealInFolder(path!!) }
            }
            RowAction(Icons.Outlined.Close, "Retirer de la liste (le fichier est conservé)", onRemove)
        }
    }
}

@Composable
private fun RowAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    WithTooltip(label) {
        IconButton(onClick = onClick, modifier = Modifier.focusRing().size(36.dp).pointerHoverIcon(PointerIcon.Hand)) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ============================================================================================
// Transfert en cours : pastille flottante, visible sur tous les onglets
// ============================================================================================

@Composable
private fun DesktopTransferPill(state: ActiveTransferState, viewModel: DesktopTransferViewModel, modifier: Modifier) {
    LiveTransferPill(state, modifier) {
        when (state.status) {
            "COMPLETED" -> {
                val saved = state.localSavedPath
                if (saved != null && state.direction == "RECEIVE") {
                    TextButton(onClick = { openFile(saved) }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) { Text("Ouvrir") }
                    TextButton(onClick = { revealInFolder(saved) }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) { Text("Afficher") }
                }
                IconButton(onClick = { viewModel.dismissActiveTransferState() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Fermer")
                }
            }
            "FAILED" -> IconButton(onClick = { viewModel.dismissActiveTransferState() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                Icon(Icons.Outlined.Close, contentDescription = "Fermer")
            }
            else -> TextButton(onClick = { viewModel.cancelActiveTransfer() }, modifier = Modifier.focusRing().pointerHoverIcon(PointerIcon.Hand)) {
                Text("Annuler")
            }
        }
    }
}

// ============================================================================================
// Dialogues de décision
// ============================================================================================

@OptIn(ExperimentalLayoutApi::class)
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
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.width(460.dp).verticalScroll(rememberScrollState()).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DeviceAvatar(DiscoveryDevice(state.peerName.ifEmpty { "?" }, state.peerIp, 0), selected = true, size = 64.dp)
                Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (state.fileName.isNotEmpty() && !state.fileName.startsWith("(")) {
                    Text(
                        buildString {
                            append(state.fileName)
                            if (state.fileSize > 0) append(" · ").append(formatFileSize(state.fileSize))
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
                if (state.peerIp.isNotEmpty()) MonoText(state.peerIp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                VerificationCode(state.verificationCode)
                Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp).focusRing().pointerHoverIcon(PointerIcon.Hand)) { Text(dismissLabel) }
                    Button(onClick = onConfirm, modifier = Modifier.heightIn(min = 44.dp).focusRing().pointerHoverIcon(PointerIcon.Hand)) { Text(confirmLabel) }
                }
            }
        }
    }
}

// ============================================================================================
// Palette de commandes (Ctrl+K)
// ============================================================================================

private class PaletteCommand(val label: String, val icon: ImageVector, val hint: String? = null, val keywords: String = "", val run: () -> Unit)

private fun normalize(text: String): String =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

@Composable
private fun CommandPalette(ui: DesktopUiState, onDismiss: () -> Unit) {
    val viewModel = ui.viewModel
    val devices by viewModel.discoveredDevices.collectAsState()
    val portalActive by viewModel.isWebPortalActive.collectAsState()
    val history by viewModel.transferHistory.collectAsState()
    var query by remember { mutableStateOf("") }
    var index by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val listState = rememberLazyListState()

    val commands = buildList {
        devices.forEach { device ->
            add(PaletteCommand("Envoyer à ${device.name}", deviceIcon(device.platform), platformLabel(device.platform), "appareil fichier") {
                ui.selectDevice(device); ui.tab = DesktopTab.SEND; ui.pickFiles()
            })
        }
        add(PaletteCommand("Choisir des fichiers à envoyer", Icons.Outlined.InsertDriveFile, "Ctrl O", "ouvrir") { ui.pickFiles() })
        add(PaletteCommand("Envoyer un dossier", Icons.Outlined.Folder, "Ctrl Maj O", "zip") { ui.pickFolder() })
        add(PaletteCommand("Envoyer le presse-papiers", Icons.Outlined.ContentPaste, "Ctrl V", "texte copier coller") { ui.sendClipboard() })
        add(PaletteCommand("Afficher mon QR code de connexion", Icons.Outlined.QrCode2, null, "telephone scanner") { ui.showQrDialog = true })
        add(PaletteCommand("Saisir une adresse IP", Icons.Outlined.Edit, null, "manuel port") { ui.showManualDialog = true })
        add(
            if (portalActive) PaletteCommand("Fermer le portail web", Icons.Outlined.Language, null, "navigateur") { viewModel.toggleWebPortal() }
            else PaletteCommand("Ouvrir le portail web", Icons.Outlined.Language, null, "navigateur sans application") { viewModel.toggleWebPortal(); ui.tab = DesktopTab.PORTAL }
        )
        DesktopTab.entries.forEachIndexed { i, tab ->
            add(PaletteCommand("Aller à ${tab.label}", tab.icon, "Ctrl ${i + 1}", "onglet") { ui.tab = tab })
        }
        add(PaletteCommand("Relancer la recherche des appareils", Icons.Outlined.Refresh, "F5", "actualiser") { viewModel.refreshDiscovery() })
        history.firstOrNull { it.direction == "RECEIVE" && it.localPath?.let { p -> File(p).exists() } == true }?.let { last ->
            add(PaletteCommand("Ouvrir le dernier fichier reçu", Icons.Outlined.OpenInNew, last.fileName, "recu") { openFile(last.localPath!!) })
        }
        add(PaletteCommand("Ouvrir le dossier de réception", Icons.Outlined.FolderOpen, null, "telechargements") {
            viewModel.receiveDirectory.mkdirs(); openFile(viewModel.receiveDirectory.absolutePath)
        })
        add(PaletteCommand("Thème automatique", Icons.Outlined.Contrast, null, "systeme") { viewModel.setTheme(ThemeNames.SYSTEM) })
        add(PaletteCommand("Thème sombre", Icons.Outlined.DarkMode, null, "nuit") { viewModel.setTheme(ThemeNames.DARK) })
        add(PaletteCommand("Thème clair", Icons.Outlined.LightMode, null, "jour") { viewModel.setTheme(ThemeNames.LIGHT) })
    }
    val words = normalize(query).split(' ').filter { it.isNotBlank() }
    val filtered = commands.filter { c -> val hay = normalize(c.label + " " + c.keywords); words.all { it in hay } }
    val selected = index.coerceIn(0, (filtered.size - 1).coerceAtLeast(0))

    fun runAt(i: Int) {
        val command = filtered.getOrNull(i) ?: return
        onDismiss()
        command.run()
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(selected) { if (filtered.isNotEmpty()) listState.animateScrollToItem(selected) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 16.dp,
            modifier = Modifier.width(580.dp)
        ) {
            Column {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("Que voulez-vous faire ?", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it; index = 0 },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus)
                                .semantics { contentDescription = "Rechercher une action" }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (e.key) {
                                        Key.DirectionDown -> { index = (selected + 1).coerceAtMost(filtered.size - 1); true }
                                        Key.DirectionUp -> { index = (selected - 1).coerceAtLeast(0); true }
                                        Key.Enter, Key.NumPadEnter -> { runAt(selected); true }
                                        Key.Escape -> { onDismiss(); true }
                                        else -> false
                                    }
                                }
                        )
                    }
                    KeyHint("Échap")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (filtered.isEmpty()) {
                    Text(
                        "Aucune action ne correspond.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 380.dp), state = listState, contentPadding = PaddingValues(8.dp)) {
                        itemsIndexed(filtered) { i, command ->
                            val isSelected = i == selected
                            Row(
                                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                                    .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable { runAt(i) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    command.icon, contentDescription = null, modifier = Modifier.size(20.dp),
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(command.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                command.hint?.let {
                                    Spacer(Modifier.width(10.dp))
                                    if (it.startsWith("Ctrl") || it == "F5") KeyHint(it)
                                    else Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp))
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) { KeyHint("↑ ↓"); Spacer(Modifier.width(6.dp)); Text("choisir", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Row(verticalAlignment = Alignment.CenterVertically) { KeyHint("Entrée"); Spacer(Modifier.width(6.dp)); Text("lancer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
                shape = RoundedCornerShape(8.dp),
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
