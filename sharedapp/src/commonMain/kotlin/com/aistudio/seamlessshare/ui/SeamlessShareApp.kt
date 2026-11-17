package com.aistudio.seamlessshare.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.getPlatformName
import com.aistudio.seamlessshare.isWifiConnected
import com.aistudio.seamlessshare.network.ConnectionLink
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.rememberPlatformClipboard
import com.aistudio.seamlessshare.rememberPlatformFileOpener
import com.aistudio.seamlessshare.rememberPlatformFilePicker
import com.aistudio.seamlessshare.rememberQrScanner
import com.aistudio.seamlessshare.ui.theme.SuccessColor
import com.aistudio.seamlessshare.ui.theme.ThemeNames
import com.aistudio.seamlessshare.ui.theme.normalizeThemeName
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.*

// ============================================================================================
// Application mobile, direction « Signal » : grands titres, radar des appareils, tuiles
// d'action, barre de navigation flottante et transfert en plein écran (réductible en pastille).
// ============================================================================================

private enum class MobileTab(val label: String, val icon: ImageVector) {
    SEND("Envoyer", Icons.Outlined.Upload),
    RECEIVE("Recevoir", Icons.Outlined.Download),
    HISTORY("Historique", Icons.Outlined.History)
}

@Composable
fun SeamlessShareApp(viewModel: SharedTransferViewModel, modifier: Modifier = Modifier) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val activeTransfer by viewModel.activeTransfer.collectAsState()
    val wifiIpAddress = remember { getLocalWifiIpAddress() }
    var showThemeDialog by remember { mutableStateOf(false) }
    val currentTheme by viewModel.currentTheme.collectAsState()
    // Le transfert s'ouvre en grand ; on peut le réduire en pastille et continuer à naviguer.
    var transferExpanded by rememberSaveable { mutableStateOf(true) }

    val isConnected = isWifiConnected()
    var showConnectivityDialog by remember { mutableStateOf(false) }
    LaunchedEffect(isConnected) { if (!isConnected) showConnectivityDialog = true }
    // Chaque nouveau transfert repart en grand.
    LaunchedEffect(activeTransfer.status == "IDLE") { if (activeTransfer.status == "IDLE") transferExpanded = true }

    if (showConnectivityDialog) ConnectivityDialog(onDismiss = { showConnectivityDialog = false })
    if (showThemeDialog) {
        ThemeSelectionDialog(
            currentTheme = currentTheme,
            onThemeSelected = { viewModel.setTheme(it) },
            onDismiss = { showThemeDialog = false }
        )
    }

    val status = activeTransfer.status
    val decision = status == "AWAITING_APPROVAL" || status == "AWAITING_CODE_CONFIRMATION"
    val showMini = status != "IDLE" && !decision && !transferExpanded
    val bottomSpace = 104.dp + if (showMini) 72.dp else 0.dp

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val padding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = bottomSpace)
            val openTheme = { showThemeDialog = true }
            when (MobileTab.entries[selectedTab]) {
                MobileTab.SEND -> SendScreen(viewModel, padding, openTheme)
                MobileTab.RECEIVE -> ReceiveScreen(viewModel, wifiIpAddress, padding, openTheme)
                MobileTab.HISTORY -> HistoryScreen(viewModel, padding, openTheme, onGoSend = { selectedTab = 0 })
            }

            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showMini) {
                    LiveTransferPill(
                        activeTransfer,
                        onClick = { transferExpanded = true },
                        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                    ) {
                        if (status == "COMPLETED" || status == "FAILED") {
                            IconButton(onClick = { viewModel.dismissActiveTransferState() }, modifier = Modifier.focusRing()) {
                                Icon(Icons.Outlined.Close, contentDescription = "Fermer")
                            }
                        }
                    }
                }
                FloatingNavBar(selectedTab) { selectedTab = it }
            }
        }
    }

    if (status != "IDLE" && (decision || transferExpanded)) {
        TransferScreen(activeTransfer, viewModel, onMinimize = { transferExpanded = false })
    }
}

/** Barre de navigation flottante en forme de pilule ; l'onglet actif est rempli du vert du logo. */
@Composable
private fun FloatingNavBar(selected: Int, onSelect: (Int) -> Unit) {
    val (fill, onFill) = selectedDeviceColors()
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 10.dp
    ) {
        Row(Modifier.padding(6.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MobileTab.entries.forEachIndexed { index, tab ->
                val isSelected = index == selected
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .focusRing(24.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) fill else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                        .semantics { contentDescription = tab.label }
                        .padding(horizontal = if (isSelected) 18.dp else 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(tab.icon, contentDescription = null, tint = if (isSelected) onFill else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (isSelected) NavLabel(tab.label, onFill)
                }
            }
        }
    }
}

/**
 * Libellé d'onglet, toujours sur une ligne. Il suit la taille du texte choisie dans les réglages
 * jusqu'à 150 % : au-delà, il ne tiendrait plus dans la barre d'un écran de téléphone.
 */
@Composable
private fun NavLabel(text: String, color: Color) {
    val density = LocalDensity.current
    val base = MaterialTheme.typography.labelLarge.fontSize.value
    val size = base * minOf(density.fontScale, 1.5f) / density.fontScale
    Text(text, maxLines = 1, softWrap = false, fontSize = size.sp, style = MaterialTheme.typography.labelLarge, color = color)
}

@Composable
private fun ThemeButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.focusRing()) {
        Icon(Icons.Outlined.Contrast, contentDescription = "Choisir un thème", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Couleurs d'interrupteur lisibles : à l'arrêt, la bordure et la pastille prennent
 * onSurfaceVariant au lieu d'outline, trop pâle pour être vue (3:1 minimum).
 */
@Composable
fun readableSwitchColors() = SwitchDefaults.colors(
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Icône selon le type d'appareil annoncé lors de la découverte. */
fun deviceIcon(platform: String?): ImageVector = when (platform) {
    "android" -> Icons.Outlined.Smartphone
    "desktop" -> Icons.Outlined.Computer
    else -> Icons.Outlined.Devices
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        action()
    }
}

// ============================================================================================
// Envoyer
// ============================================================================================

@Composable
fun SendScreen(viewModel: SharedTransferViewModel, contentPadding: PaddingValues, onOpenTheme: () -> Unit) {
    val devices by viewModel.discoveredDevices.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val directIp by viewModel.directTargetIp.collectAsState()
    val historyList by viewModel.transferHistory.collectAsState()
    val sendTransfers = historyList.filter { it.direction == "SEND" }.take(3)

    var target by remember { mutableStateOf<DiscoveryDevice?>(null) }
    // Choisi sur le radar (et non par QR code ou adresse saisie) : il disparaît s'il quitte le réseau.
    var targetFromRadar by remember { mutableStateOf(false) }
    var showDirectIpDialog by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberPlatformFilePicker()
    val clipboard = rememberPlatformClipboard()
    val qrScanner = rememberQrScanner()
    val scannedTarget by viewModel.scannedTarget.collectAsState()

    // Le radar cherche en continu tant que l'écran est affiché.
    DisposableEffect(Unit) {
        viewModel.setContinuousDiscovery(true)
        onDispose { viewModel.setContinuousDiscovery(false) }
    }
    // Un QR code scanné (ou ouvert depuis l'appareil photo) choisit directement le destinataire.
    LaunchedEffect(scannedTarget) {
        scannedTarget?.let {
            target = it
            targetFromRadar = false
            message = null
            viewModel.clearScannedTarget()
        }
    }
    // Un appareil qui disparaît du réseau ne reste pas sélectionné (sauf une adresse saisie à la main).
    LaunchedEffect(devices) {
        val t = target
        if (t != null && targetFromRadar && devices.none { it.name == t.name }) target = null
    }

    val scan: () -> Unit = {
        message = null
        qrScanner?.scan(
            onResult = { text ->
                if (!viewModel.openConnectionLink(text)) message = "Ce QR code n'est pas un code de connexion Seamless Share."
            },
            onError = { message = it }
        )
    }

    fun withTarget(action: (DiscoveryDevice) -> Unit) {
        val t = target
        if (t == null) message = "Touchez d'abord l'appareil qui recevra le fichier." else { message = null; action(t) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenTitle(
            "Envoyer",
            status = when {
                devices.isNotEmpty() -> "${devices.size} appareil${if (devices.size > 1) "s" else ""} à proximité"
                isDiscovering -> "Recherche à proximité…"
                else -> "Aucun appareil à proximité"
            },
            statusDot = isDiscovering,
            style = MaterialTheme.typography.displaySmall,
            wrapWidth = 0.dp
        ) { ThemeButton(onOpenTheme) }

        DeviceRadar(
            devices = target?.takeIf { t -> !targetFromRadar && devices.none { it.name == t.name } }?.let { devices + it } ?: devices,
            selectedName = target?.name,
            isSearching = isDiscovering,
            onSelect = { target = it; targetFromRadar = true; message = null },
            avatarSize = 52.dp,
            maxOnRadar = 4,
            modifier = Modifier.fillMaxWidth().height(340.dp),
            emptyHint = "Ouvrez Seamless Share sur l'autre appareil, sur le même Wi-Fi. Ou scannez son QR code (onglet Recevoir).",
            emptyAction = if (qrScanner != null) {
                { Button(onClick = scan, modifier = Modifier.focusRing()) { Text("Scanner un QR code") } }
            } else null
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (qrScanner != null) {
                OutlinedButton(onClick = scan, modifier = Modifier.focusRing()) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scanner")
                }
            }
            OutlinedButton(onClick = { showDirectIpDialog = true }, modifier = Modifier.focusRing()) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Adresse IP")
            }
        }

        Text(
            target?.let { "Envoyer à ${it.name}" } ?: "Touchez un appareil, puis choisissez quoi envoyer.",
            style = MaterialTheme.typography.titleMedium,
            color = if (target != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
            ActionTile("Fichiers", Icons.Outlined.InsertDriveFile, Modifier.weight(1f).fillMaxHeight(), emphasized = true) {
                withTarget { t -> filePicker.pickFile { uri -> viewModel.sendFile(t.ip, t.port, uri) } }
            }
            ActionTile("Photos", Icons.Outlined.Image, Modifier.weight(1f).fillMaxHeight()) {
                withTarget { t -> filePicker.pickMedia { uri -> viewModel.sendFile(t.ip, t.port, uri) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
            ActionTile("Dossier", Icons.Outlined.Folder, Modifier.weight(1f).fillMaxHeight(), supporting = "envoyé en .zip") {
                withTarget { t -> filePicker.pickFolder { uri -> viewModel.sendFile(t.ip, t.port, uri) } }
            }
            ActionTile("Presse-papiers", Icons.Outlined.ContentPaste, Modifier.weight(1f).fillMaxHeight(), supporting = "texte copié") {
                withTarget { t ->
                    val text = clipboard.readText()
                    if (text.isNullOrEmpty()) message = "Le presse-papiers ne contient pas de texte."
                    else viewModel.sendClipboardText(t.ip, t.port, text)
                }
            }
        }

        if (sendTransfers.isNotEmpty()) {
            SectionLabel("Derniers envois", Modifier.padding(top = 8.dp))
            sendTransfers.forEach { item -> HistoryCard(item, { viewModel.deleteHistoryItem(item.id) }) }
        }
    }

    if (showDirectIpDialog) {
        DirectIpDialog(
            initialIp = directIp,
            onDismiss = { showDirectIpDialog = false },
            onConfirm = { ip, port ->
                showDirectIpDialog = false
                viewModel.updateDirectIp(ip)
                target = DiscoveryDevice(ip, ip, port)
                targetFromRadar = false
                message = null
            }
        )
    }
}

/**
 * Saisie manuelle d'un destinataire. Le port est obligatoire : il est choisi au hasard par
 * l'autre appareil et affiché dans son onglet « Recevoir » (il n'y a pas de port par défaut).
 */
@Composable
fun DirectIpDialog(initialIp: String, onDismiss: () -> Unit, onConfirm: (ip: String, port: Int) -> Unit) {
    var ipInput by remember { mutableStateOf(initialIp) }
    var portInput by remember { mutableStateOf("") }
    val port = portInput.toIntOrNull()?.takeIf { it in 1..65535 }
    val ipValid = ipInput.trim().matches(Regex("""\d{1,3}(\.\d{1,3}){3}"""))

    Dialog(onDismissRequest = onDismiss) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Envoyer à une adresse IP", style = MaterialTheme.typography.titleLarge)
                Text(
                    "L'adresse et le port sont affichés dans l'onglet « Recevoir » de l'autre appareil.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it.trim() },
                    label = { Text("Adresse IP") },
                    placeholder = { Text("192.168.1.20") },
                    singleLine = true,
                    isError = ipInput.isNotEmpty() && !ipValid,
                    supportingText = if (ipInput.isNotEmpty() && !ipValid) {
                        { Text("Format attendu : quatre nombres séparés par des points, par exemple 192.168.1.20.") }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                    label = { Text("Port") },
                    singleLine = true,
                    isError = portInput.isNotEmpty() && port == null,
                    supportingText = if (portInput.isNotEmpty() && port == null) {
                        { Text("Le port est un nombre entre 1 et 65535.") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.focusRing()) { Text("Annuler") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onConfirm(ipInput.trim(), port!!) }, enabled = ipValid && port != null, modifier = Modifier.focusRing()) { Text("Continuer") }
                }
            }
        }
    }
}

// ============================================================================================
// Recevoir
// ============================================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiveScreen(viewModel: SharedTransferViewModel, wifiIpAddress: String?, contentPadding: PaddingValues, onOpenTheme: () -> Unit) {
    val localDeviceName = viewModel.localDeviceName
    val activePort by viewModel.activeServerPort.collectAsState()
    val isWebPortalActive by viewModel.isWebPortalActive.collectAsState()
    val historyList by viewModel.transferHistory.collectAsState()
    val receiveTransfers = historyList.filter { it.direction == "RECEIVE" }.take(5)
    // 0 = avec l'application (QR de connexion), 1 = sans l'application (portail web).
    var mode by rememberSaveable { mutableIntStateOf(if (isWebPortalActive) 1 else 0) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenTitle(
            "Recevoir",
            status = if (activePort > 0) "Visible sous « $localDeviceName »" else "Démarrage…",
            statusDot = activePort > 0,
            style = MaterialTheme.typography.displaySmall,
            wrapWidth = 0.dp
        ) { ThemeButton(onOpenTheme) }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Avec l'app", "Sans l'app").forEachIndexed { index, label ->
                SegmentedButton(
                    selected = mode == index,
                    onClick = { mode = index },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                    modifier = Modifier.focusRing(),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = selectedDeviceColors().first,
                        activeContentColor = selectedDeviceColors().second,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        inactiveBorderColor = MaterialTheme.colorScheme.outline,
                        activeBorderColor = MaterialTheme.colorScheme.outline
                    )
                ) { Text(label) }
            }
        }

        if (mode == 0) WithAppCard(viewModel, wifiIpAddress, activePort) else WithoutAppCard(viewModel, wifiIpAddress)

        if (receiveTransfers.isNotEmpty()) {
            SectionLabel("Derniers fichiers reçus", Modifier.padding(top = 8.dp))
            receiveTransfers.forEach { item -> HistoryCard(item, { viewModel.deleteHistoryItem(item.id) }) }
        }
    }
}

@Composable
private fun SignalCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun WithAppCard(viewModel: SharedTransferViewModel, wifiIpAddress: String?, activePort: Int) {
    val clipboard = rememberPlatformClipboard()
    SignalCard {
        if (wifiIpAddress == null || activePort <= 0) {
            Text("Connectez-vous à un Wi-Fi pour recevoir.", style = MaterialTheme.typography.titleMedium)
            Text(
                "Les deux appareils doivent être sur le même réseau Wi-Fi, ou l'un doit partager sa connexion.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@SignalCard
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            QrCode(
                ConnectionLink.build(wifiIpAddress, activePort, viewModel.localDeviceName),
                description = "QR code de connexion",
                modifier = Modifier.size(220.dp)
            )
            Text(
                "Sur l'autre appareil : Seamless Share › Envoyer › Scanner.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Ou saisissez l'adresse", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonoText("$wifiIpAddress  ·  port $activePort", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { clipboard.copyText("Adresse", "$wifiIpAddress:$activePort") }, modifier = Modifier.focusRing()) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier l'adresse")
            }
        }
    }
}

@Composable
private fun WithoutAppCard(viewModel: SharedTransferViewModel, wifiIpAddress: String?) {
    val isWebPortalActive by viewModel.isWebPortalActive.collectAsState()
    val webPortalPort by viewModel.webPortalPort.collectAsState()
    val webPortalPin by viewModel.webPortalPin.collectAsState()
    val webPortalClients by viewModel.webPortalClients.collectAsState()
    val webPortalAccessPath by viewModel.webPortalAccessPath.collectAsState()
    val clipboard = rememberPlatformClipboard()

    SignalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Portail web", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (isWebPortalActive) "Ouvert sur le réseau Wi-Fi" else "Pour un appareil sans l'application",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isWebPortalActive,
                onCheckedChange = { viewModel.toggleWebPortal() },
                colors = readableSwitchColors(),
                modifier = Modifier.focusRing().semantics { contentDescription = "Portail web" }
            )
        }

        if (!isWebPortalActive) {
            Text(
                "L'autre appareil ouvre une page dans son navigateur pour vous envoyer des fichiers ou télécharger les vôtres. Un code protège l'accès.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = { viewModel.toggleWebPortal() }, modifier = Modifier.focusRing()) { Text("Ouvrir le portail") }
            return@SignalCard
        }

        val portalUrl = "http://${wifiIpAddress ?: "?"}:$webPortalPort"
        val accessPath = webPortalAccessPath
        if (wifiIpAddress != null && accessPath != null) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QrCode(portalUrl + accessPath, description = "QR code du portail web", modifier = Modifier.size(220.dp))
                Text(
                    "Scannez avec l'appareil photo : le portail s'ouvre sans saisir le code.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Ou ouvrez l'adresse", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonoText(portalUrl, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { clipboard.copyText("Adresse du portail", portalUrl) }, modifier = Modifier.focusRing()) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier l'adresse du portail")
            }
        }
        Text("puis saisissez le code", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        VerificationCode(webPortalPin, style = MaterialTheme.typography.headlineLarge)

        if (webPortalClients.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Navigateurs connectés", style = MaterialTheme.typography.titleSmall)
            webPortalClients.forEach { ip ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(SuccessColor, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    MonoText(ip, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// ============================================================================================
// Historique
// ============================================================================================

@Composable
fun HistoryScreen(viewModel: SharedTransferViewModel, contentPadding: PaddingValues, onOpenTheme: () -> Unit, onGoSend: () -> Unit) {
    val historyList by viewModel.transferHistory.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ScreenTitle(
            "Historique",
            status = if (historyList.isEmpty()) null else "${historyList.size} transfert${if (historyList.size > 1) "s" else ""}",
            style = MaterialTheme.typography.displaySmall,
            wrapWidth = 0.dp
        ) { ThemeButton(onOpenTheme) }

        if (historyList.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(top = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(28.dp))
                }
                Text("Aucun transfert pour l'instant", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Les fichiers envoyés et reçus apparaîtront ici.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onGoSend, modifier = Modifier.focusRing()) { Text("Envoyer un fichier") }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                // Ne supprime aucun fichier : vide seulement la liste affichée.
                TextButton(onClick = { viewModel.clearAllHistory() }, modifier = Modifier.focusRing()) { Text("Vider la liste") }
            }
            historyList.forEach { item -> HistoryCard(item, { viewModel.deleteHistoryItem(item.id) }) }
        }
    }
}

@Composable
fun HistoryCard(item: TransferEntity, onRemove: () -> Unit) {
    val fileOpener = rememberPlatformFileOpener()
    val failed = item.status != "COMPLETED"
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().focusRing(20.dp).clip(MaterialTheme.shapes.medium)
            .clickable(enabled = item.localPath != null, onClickLabel = "Ouvrir") { item.localPath?.let { fileOpener.openFile(it) } }
    ) {
        Row(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Icon(
                    if (item.direction == "SEND") Icons.Outlined.Upload else Icons.Outlined.Download,
                    contentDescription = if (item.direction == "SEND") "Envoyé" else "Reçu",
                    tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        append(formatFileSize(item.fileSize))
                        append(" · ")
                        append(item.peerName)
                        append(" · ")
                        append(formatRelativeTime(item.timestamp))
                        if (failed) append(" · ").append(historyStatusLabel(item.status))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Retire seulement la ligne : le fichier reçu reste sur l'appareil.
            IconButton(onClick = onRemove, modifier = Modifier.focusRing()) {
                Icon(Icons.Outlined.Close, contentDescription = "Retirer de la liste", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ============================================================================================
// Transfert en plein écran (mobile)
// ============================================================================================

/**
 * Transfert en plein écran : grand anneau de progression, vitesse et temps restant. Pendant le
 * transfert, « Réduire » (ou le retour arrière) le range en pastille au-dessus de la navigation.
 * Les demandes (code à vérifier) restent ici tant qu'aucune décision n'est prise.
 */
@Composable
fun TransferScreen(state: ActiveTransferState, viewModel: SharedTransferViewModel, onMinimize: () -> Unit) {
    val awaitingDecision = state.status == "AWAITING_APPROVAL" || state.status == "AWAITING_CODE_CONFIRMATION"
    val finished = state.status == "COMPLETED" || state.status == "FAILED"
    Dialog(
        onDismissRequest = {
            when {
                finished -> viewModel.dismissActiveTransferState()
                // Retour arrière sur une demande = refuser ou annuler, jamais accepter.
                state.status == "AWAITING_APPROVAL" -> viewModel.rejectIncomingTransfer()
                state.status == "AWAITING_CODE_CONFIRMATION" -> viewModel.cancelOutgoingTransfer()
                else -> onMinimize()
            }
        },
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            // Hauteur minimale = l'écran : les boutons restent en bas, et tout défile avec un grand texte.
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (isTransferInProgress(state.status)) {
                        IconButton(onClick = onMinimize, modifier = Modifier.focusRing()) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Réduire")
                        }
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }
                    Text(
                        if (state.direction == "RECEIVE") "Réception" else "Envoi",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(48.dp))
                }

                if (awaitingDecision) DecisionContent(state, viewModel) else ProgressContent(state, viewModel)
            }
            }
        }
    }
}

@Composable
private fun ColumnScope.DecisionContent(state: ActiveTransferState, viewModel: SharedTransferViewModel) {
    Spacer(Modifier.height(24.dp))
    DeviceAvatar(DiscoveryDevice(state.peerName.ifEmpty { "?" }, state.peerIp, 0), selected = true, size = 72.dp)
    Text(
        if (state.status == "AWAITING_APPROVAL") "${state.peerName} veut vous envoyer un fichier" else "Vérifiez le code",
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center
    )
    if (state.fileName.isNotEmpty() && !state.fileName.startsWith("(")) {
        Text(
            buildString {
                append(state.fileName)
                if (state.fileSize > 0) append(" · ").append(formatFileSize(state.fileSize))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
    if (state.peerIp.isNotEmpty()) MonoText(state.peerIp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    VerificationCode(state.verificationCode)
    Text(
        if (state.status == "AWAITING_APPROVAL") "N'acceptez que si ce code est le même sur l'appareil qui envoie."
        else "Ce code doit être identique sur ${state.peerName.ifEmpty { "l'autre appareil" }}. S'il est différent, annulez.",
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.widthIn(max = 420.dp)
    )
    Spacer(Modifier.weight(1f))
    Row(Modifier.fillMaxWidth().widthIn(max = 480.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.status == "AWAITING_APPROVAL") {
            OutlinedButton(onClick = { viewModel.rejectIncomingTransfer() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRing()) { Text("Refuser") }
            Button(onClick = { viewModel.approveIncomingTransfer() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRing()) { Text("Accepter") }
        } else {
            OutlinedButton(onClick = { viewModel.cancelOutgoingTransfer() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRing()) { Text("Annuler") }
            Button(onClick = { viewModel.confirmOutgoingCode() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRing()) { Text("Le code correspond", textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun ColumnScope.ProgressContent(state: ActiveTransferState, viewModel: SharedTransferViewModel) {
    val failed = state.status == "FAILED"
    val done = state.status == "COMPLETED"
    val accent = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Spacer(Modifier.height(24.dp))
    ProgressRing(
        progress = when {
            done || failed -> 1f
            state.status == "TRANSFERRING" -> state.progress
            else -> null
        },
        color = accent,
        strokeWidth = 10.dp,
        modifier = Modifier.size(240.dp)
    ) {
        when {
            done -> Icon(Icons.Outlined.Check, contentDescription = null, tint = accent, modifier = Modifier.size(72.dp))
            failed -> Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = accent, modifier = Modifier.size(72.dp))
            state.status == "TRANSFERRING" -> Text("${(state.progress * 100).toInt()} %", style = MaterialTheme.typography.displayMedium)
            else -> Icon(
                if (state.direction == "RECEIVE") Icons.Outlined.Download else Icons.Outlined.Upload,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(48.dp)
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(transferHeadline(state), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    if (state.fileName.isNotEmpty() && !state.fileName.startsWith("(")) {
        Text(state.fileName, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
    when (state.status) {
        "TRANSFERRING" -> {
            MonoText(formatProgressBytes(state.bytesTransferred, state.fileSize), color = MaterialTheme.colorScheme.onSurfaceVariant)
            MonoText(
                listOf(formatSpeed(state.speedMbps), formatEta(state.etaSeconds)).filter { it.isNotEmpty() }.joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        "FAILED" -> Text(
            state.errorMessage ?: "Le transfert a échoué.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.error
        )
        "AWAITING_REMOTE_APPROVAL", "CONNECTING", "ZIPPING" -> Text(
            transferDetail(state),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.weight(1f))
    Row(Modifier.fillMaxWidth().widthIn(max = 480.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (finished(state)) {
            val savedPath = state.localSavedPath
            if (done && savedPath != null) {
                val fileOpener = rememberPlatformFileOpener()
                OutlinedButton(
                    onClick = { fileOpener.openFile(savedPath); viewModel.dismissActiveTransferState() },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRing()
                ) { Text("Ouvrir") }
            }
            Button(onClick = { viewModel.dismissActiveTransferState() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRing()) { Text("Fermer") }
        } else {
            OutlinedButton(onClick = { viewModel.cancelActiveTransfer() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRing()) { Text("Annuler") }
        }
    }
}

private fun finished(state: ActiveTransferState) = state.status == "COMPLETED" || state.status == "FAILED"

/** Adresse IPv4 privée de l'appareil sur le réseau local, ou null s'il n'y en a pas. */
private fun getLocalWifiIpAddress(): String? {
    try {
        val candidates = Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .flatMap { Collections.list(it.inetAddresses) }
            .filterIsInstance<Inet4Address>()
        // Une adresse privée (Wi-Fi, partage de connexion) plutôt que l'adresse du réseau mobile.
        return (candidates.firstOrNull { it.isSiteLocalAddress } ?: candidates.firstOrNull())?.hostAddress
    } catch (_: Exception) {
        return null
    }
}

// ============================================================================================
// Dialogues partagés (mobile et desktop)
// ============================================================================================

@Composable
fun ConnectivityDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                }
                Text("Aucune connexion Wi-Fi", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(
                    "Pour transférer des fichiers, connectez-vous à un réseau Wi-Fi ou activez le partage de connexion.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onDismiss, modifier = Modifier.focusRing()) { Text("Ignorer") }
            }
        }
    }
}

/** Choix du thème : Automatique (suit le système), Sombre ou Clair. */
@Composable
fun ThemeSelectionDialog(currentTheme: String, onThemeSelected: (String) -> Unit, onDismiss: () -> Unit) {
    val isAndroid = getPlatformName() == "Android"
    val current = normalizeThemeName(currentTheme)
    val themes = listOf(
        ThemeOption(ThemeNames.SYSTEM, "Automatique", if (isAndroid) "Suit le réglage du téléphone" else "Suit le réglage de Windows"),
        ThemeOption(ThemeNames.DARK, "Sombre", "Graphite et vert"),
        ThemeOption(ThemeNames.LIGHT, "Clair", "Blanc et vert profond")
    )
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.padding(24.dp).widthIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Thème", style = MaterialTheme.typography.titleLarge)
                Column(
                    Modifier.weight(1f, fill = false).selectableGroup().verticalScroll(rememberScrollState()).padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    themes.forEach { theme ->
                        val isSelected = theme.name == current
                        Row(
                            Modifier.fillMaxWidth().focusRing(14.dp).clip(MaterialTheme.shapes.small)
                                .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                                .border(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent, MaterialTheme.shapes.small)
                                .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onThemeSelected(theme.name) })
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ThemeSwatch(theme.name)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(theme.label, style = MaterialTheme.typography.titleSmall)
                                Text(theme.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isSelected) Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).focusRing()) { Text("Fermer") }
            }
        }
    }
}

/** Aperçu rond d'un thème : fond et accent ; moitié sombre, moitié claire pour « Automatique ». */
@Composable
private fun ThemeSwatch(name: String) {
    val darkBg = Color(0xFF0B0C0F)
    val lightBg = Color.White
    val outline = MaterialTheme.colorScheme.outline
    Canvas(Modifier.size(32.dp)) {
        val r = size.minDimension / 2
        when (name) {
            ThemeNames.DARK -> drawCircle(darkBg)
            ThemeNames.LIGHT -> drawCircle(lightBg)
            else -> {
                drawArc(darkBg, 90f, 180f, true)
                drawArc(lightBg, 270f, 180f, true)
            }
        }
        drawCircle(outline, radius = r - 0.5.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        drawCircle(
            if (name == ThemeNames.LIGHT) Color(0xFF05704A) else Color(0xFF34E39A),
            radius = r * 0.32f,
            center = Offset(center.x, center.y)
        )
    }
}

private data class ThemeOption(val name: String, val label: String, val description: String)
