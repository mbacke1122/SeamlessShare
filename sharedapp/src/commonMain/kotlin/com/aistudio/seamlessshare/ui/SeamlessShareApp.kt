package com.aistudio.seamlessshare.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.rememberPlatformClipboard
import com.aistudio.seamlessshare.rememberPlatformFileOpener
import com.aistudio.seamlessshare.rememberPlatformFilePicker
import com.aistudio.seamlessshare.rememberQrScanner
import com.aistudio.seamlessshare.ui.theme.SuccessColor
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeamlessShareApp(viewModel: SharedTransferViewModel, modifier: Modifier = Modifier) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val activeTransfer by viewModel.activeTransfer.collectAsState()
    val wifiIpAddress = remember { getLocalWifiIpAddress() }
    var showThemeDialog by remember { mutableStateOf(false) }
    val currentTheme by viewModel.currentTheme.collectAsState()

    val isConnected = isWifiConnected()
    var showConnectivityDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isConnected) {
        if (!isConnected) {
            showConnectivityDialog = true
        }
    }

    if (showConnectivityDialog) {
        ConnectivityDialog(onDismiss = { showConnectivityDialog = false })
    }

    if (showThemeDialog) {
        ThemeSelectionDialog(
            currentTheme = currentTheme,
            onThemeSelected = { newTheme -> viewModel.setTheme(newTheme) },
            onDismiss = { showThemeDialog = false }
        )
    }

    // Le fond est peint ici, et le Scaffold est transparent : il faut donc lui donner
    // explicitement la couleur du texte, sinon tout le contenu hérite du noir par défaut.
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                title = { Text("Seamless Share", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showThemeDialog = true }) {
                        Icon(Icons.Outlined.Palette, contentDescription = "Choisir un thème")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { NavLabel("Envoyer") },
                    icon = { Icon(Icons.Outlined.Upload, contentDescription = null) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { NavLabel("Recevoir") },
                    icon = { Icon(Icons.Outlined.Download, contentDescription = null) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { NavLabel("Historique") },
                    icon = { Icon(Icons.Outlined.History, contentDescription = null) }
                )
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            when (selectedTab) {
                0 -> SendScreen(viewModel)
                1 -> ReceiveScreen(viewModel, wifiIpAddress)
                2 -> HistoryScreen(viewModel)
            }

            if (activeTransfer.status != "IDLE") {
                ActiveTransferDialog(state = activeTransfer, viewModel = viewModel)
            }
        }
    }
}

/**
 * Libellé d'onglet de la barre du bas, toujours sur une ligne. Il suit la taille du texte choisie
 * dans les réglages jusqu'à 150 % : au-delà, « Historique » ne tient plus dans le tiers d'un
 * écran de téléphone et se cassait au milieu du mot.
 */
@Composable
private fun NavLabel(text: String) {
    val density = LocalDensity.current
    val base = MaterialTheme.typography.labelMedium.fontSize.value
    val size = base * minOf(density.fontScale, 1.5f) / density.fontScale
    Text(text, maxLines = 1, softWrap = false, fontSize = size.sp)
}

/**
 * Couleurs d'interrupteur lisibles : à l'arrêt, la bordure et la pastille prennent
 * onSurfaceVariant (7:1 environ) au lieu d'outline, trop pâle dans les thèmes clairs (2,1 à 2,6:1).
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
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun SendScreen(viewModel: SharedTransferViewModel) {
    val devices by viewModel.discoveredDevices.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val directIp by viewModel.directTargetIp.collectAsState()

    val historyList by viewModel.transferHistory.collectAsState()
    val sendTransfers = historyList.filter { it.direction == "SEND" }.take(3)

    var selectedTargetDevice by remember { mutableStateOf<DiscoveryDevice?>(null) }
    var showDirectIpDialog by remember { mutableStateOf(false) }

    val filePicker = rememberPlatformFilePicker()
    val qrScanner = rememberQrScanner()
    val scannedTarget by viewModel.scannedTarget.collectAsState()
    var scanError by remember { mutableStateOf<String?>(null) }

    // Un QR code scanné (ou ouvert depuis l'appareil photo) choisit directement le destinataire.
    LaunchedEffect(scannedTarget) {
        scannedTarget?.let {
            selectedTargetDevice = it
            viewModel.clearScannedTarget()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Upload, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Envoi de fichiers sécurisé", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        "Choisissez un appareil sur le même Wi-Fi.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.toggleDiscovery() },
                        colors = if (isDiscovering) ButtonDefaults.outlinedButtonColors() else ButtonDefaults.buttonColors(),
                        border = if (isDiscovering) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isDiscovering) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Recherche… (appuyez pour arrêter)")
                        } else {
                            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Rechercher des appareils")
                        }
                    }
                    if (qrScanner != null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                scanError = null
                                qrScanner.scan(
                                    onResult = { text ->
                                        if (!viewModel.openConnectionLink(text)) {
                                            scanError = "Ce QR code n'est pas un code de connexion Seamless Share."
                                        }
                                    },
                                    onError = { message -> scanError = message }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Scanner un QR code")
                        }
                    }
                    scanError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("APPAREILS DÉTECTÉS (${devices.size})")
                TextButton(onClick = { showDirectIpDialog = true }) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Adresse IP")
                }
            }
        }

        if (devices.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().height(96.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (isDiscovering) "Recherche en cours…" else "Aucun appareil trouvé. Lancez une recherche.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(devices) { device ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { selectedTargetDevice = device },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(deviceIcon(device.platform), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${platformLabel(device.platform)} · ${device.ip}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (sendTransfers.isNotEmpty()) {
            item { SectionLabel("DERNIERS ENVOIS", Modifier.padding(top = 8.dp)) }
            items(sendTransfers) { item ->
                HistoryCard(item, { viewModel.deleteHistoryItem(item.id) })
            }
        }
    }

    if (showDirectIpDialog) {
        DirectIpDialog(
            initialIp = directIp,
            onDismiss = { showDirectIpDialog = false },
            onConfirm = { ip, port ->
                showDirectIpDialog = false
                viewModel.updateDirectIp(ip)
                selectedTargetDevice = DiscoveryDevice(ip, ip, port)
            }
        )
    }

    selectedTargetDevice?.let { target ->
        Dialog(onDismissRequest = { selectedTargetDevice = null }) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Que voulez-vous envoyer ?", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Destinataire : ${target.name}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Button(onClick = {
                        selectedTargetDevice = null
                        filePicker.pickFile { uri -> viewModel.sendFile(target.ip, target.port, uri) }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.InsertDriveFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Un fichier")
                    }

                    OutlinedButton(onClick = {
                        selectedTargetDevice = null
                        filePicker.pickFolder { uri -> viewModel.sendFile(target.ip, target.port, uri) }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Un dossier (envoyé en .zip)")
                    }

                    TextButton(onClick = { selectedTargetDevice = null }, modifier = Modifier.align(Alignment.End)) {
                        Text("Annuler")
                    }
                }
            }
        }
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
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Envoyer à une adresse IP", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "L'adresse et le port sont affichés dans l'onglet « Recevoir » de l'autre appareil.",
                    fontSize = 13.sp,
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

@Composable
fun ReceiveScreen(viewModel: SharedTransferViewModel, wifiIpAddress: String?) {
    val localDeviceName = viewModel.localDeviceName
    val activePort by viewModel.activeServerPort.collectAsState()
    val isWebPortalActive by viewModel.isWebPortalActive.collectAsState()
    val webPortalPort by viewModel.webPortalPort.collectAsState()
    val webPortalPin by viewModel.webPortalPin.collectAsState()
    val webPortalClients by viewModel.webPortalClients.collectAsState()
    val webPortalAccessPath by viewModel.webPortalAccessPath.collectAsState()
    val clipboard = rememberPlatformClipboard()

    val historyList by viewModel.transferHistory.collectAsState()
    val receiveTransfers = historyList.filter { it.direction == "RECEIVE" }.take(5)

    val infiniteTransition = rememberInfiniteTransition()
    val waveScale by infiniteTransition.animateFloat(0.4f, 1.0f, infiniteRepeatable(tween(2500), RepeatMode.Restart))
    val waveAlpha by infiniteTransition.animateFloat(0.6f, 0.0f, infiniteRepeatable(tween(2500), RepeatMode.Restart))
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.size(140.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(color = accent, radius = (size.minDimension / 2) * waveScale, alpha = waveAlpha, style = Stroke(2.dp.toPx()))
            }
            Box(Modifier.size(64.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp))
            }
        }

        Text("Prêt à recevoir", fontSize = 19.sp, fontWeight = FontWeight.Bold)

        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Visible sous le nom", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(localDeviceName, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Adresse pour un envoi manuel", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val address = if (wifiIpAddress != null && activePort > 0) "$wifiIpAddress  ·  port $activePort" else "Non connecté au Wi-Fi"
                Text(address, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                if (wifiIpAddress != null && activePort > 0) {
                    OutlinedButton(onClick = { clipboard.copyText("Adresse", "$wifiIpAddress:$activePort") }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Copier l'adresse")
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        QrCode(
                            com.aistudio.seamlessshare.network.ConnectionLink.build(wifiIpAddress, activePort, localDeviceName),
                            description = "QR code de connexion",
                            modifier = Modifier.size(170.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Un autre téléphone peut scanner ce code avec Seamless Share pour vous envoyer un fichier.",
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Portail web", fontWeight = FontWeight.Bold)
                        Text("Échanger avec un navigateur, sans application", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = isWebPortalActive,
                        onCheckedChange = { viewModel.toggleWebPortal() },
                        colors = readableSwitchColors(),
                        modifier = Modifier.semantics { contentDescription = "Portail web" }
                    )
                }

                if (isWebPortalActive) {
                    val portalUrl = "http://${wifiIpAddress ?: "?"}:$webPortalPort"
                    Text("Ouvrez cette adresse dans le navigateur :", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(portalUrl, fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Code PIN : ${formatVerificationCode(webPortalPin)}", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                    val accessPath = webPortalAccessPath
                    if (wifiIpAddress != null && accessPath != null) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            QrCode(portalUrl + accessPath, description = "QR code du portail web", modifier = Modifier.size(170.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Scannez-le avec l'appareil photo d'un autre appareil : le portail s'ouvre sans saisir le code.",
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (webPortalClients.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Navigateurs connectés", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        webPortalClients.forEach { ip ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).background(SuccessColor, CircleShape))
                                Spacer(Modifier.width(8.dp))
                                Text(ip, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }

        if (receiveTransfers.isNotEmpty()) {
            SectionLabel("DERNIERS FICHIERS REÇUS", Modifier.fillMaxWidth().padding(top = 4.dp))
            receiveTransfers.forEach { item ->
                HistoryCard(item, { viewModel.deleteHistoryItem(item.id) })
            }
        }
    }
}

@Composable
fun HistoryScreen(viewModel: SharedTransferViewModel) {
    val historyList by viewModel.transferHistory.collectAsState()
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("HISTORIQUE")
            if (historyList.isNotEmpty()) {
                // Ne supprime aucun fichier : vide seulement la liste affichée.
                TextButton(onClick = { viewModel.clearAllHistory() }) { Text("Vider la liste") }
            }
        }
        if (historyList.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Aucun transfert pour l'instant", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(historyList) { item -> HistoryCard(item, { viewModel.deleteHistoryItem(item.id) }) }
            }
        }
    }
}

@Composable
fun HistoryCard(item: TransferEntity, onRemove: () -> Unit) {
    val fileOpener = rememberPlatformFileOpener()
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = item.localPath != null) {
            item.localPath?.let { fileOpener.openFile(it) }
        },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (item.direction == "SEND") Icons.Outlined.Upload else Icons.Outlined.Download,
                contentDescription = if (item.direction == "SEND") "Envoyé" else "Reçu",
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.fileName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val failed = item.status != "COMPLETED"
                Text(
                    buildString {
                        append(formatFileSize(item.fileSize))
                        append(" · ")
                        append(item.peerName)
                        append(" · ")
                        append(formatRelativeTime(item.timestamp))
                        if (failed) append(" · ").append(historyStatusLabel(item.status))
                    },
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Retire seulement la ligne : le fichier reçu reste sur l'appareil.
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.Close, contentDescription = "Retirer de la liste", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun ActiveTransferDialog(state: ActiveTransferState, viewModel: SharedTransferViewModel) {
    val awaitingDecision = state.status == "AWAITING_APPROVAL" || state.status == "AWAITING_CODE_CONFIRMATION"
    val finished = state.status == "COMPLETED" || state.status == "FAILED"
    Dialog(
        onDismissRequest = {
            when {
                finished -> viewModel.dismissActiveTransferState()
                // Retour arrière / Échap sur une demande = refuser ou annuler, jamais accepter.
                state.status == "AWAITING_APPROVAL" -> viewModel.rejectIncomingTransfer()
                state.status == "AWAITING_CODE_CONFIRMATION" -> viewModel.cancelOutgoingTransfer()
            }
        },
        properties = DialogProperties(dismissOnClickOutside = finished)
    ) {
        Card(shape = RoundedCornerShape(24.dp)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(transferStatusLabel(state.status, state.direction), fontWeight = FontWeight.Bold, fontSize = 18.sp)

                if (state.fileName.isNotEmpty() && !awaitingDecision) {
                    Text(state.fileName, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                if (state.peerName.isNotEmpty()) {
                    Text(
                        (if (state.direction == "RECEIVE") "De : " else "Vers : ") + state.peerName,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when (state.status) {
                    "AWAITING_APPROVAL", "AWAITING_CODE_CONFIRMATION", "AWAITING_REMOTE_APPROVAL" -> {
                        Text(
                            formatVerificationCode(state.verificationCode),
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val hint = when (state.status) {
                            "AWAITING_APPROVAL" -> "N'acceptez que si ce code est le même sur l'appareil qui envoie."
                            "AWAITING_CODE_CONFIRMATION" -> "Ce code doit être identique sur l'autre appareil. S'il est différent, annulez."
                            else -> "Code confirmé. En attente de l'acceptation sur l'autre appareil…"
                        }
                        Text(hint, fontSize = 13.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (state.status) {
                                "AWAITING_APPROVAL" -> {
                                    OutlinedButton(onClick = { viewModel.rejectIncomingTransfer() }) { Text("Refuser") }
                                    Button(onClick = { viewModel.approveIncomingTransfer() }) { Text("Accepter") }
                                }
                                "AWAITING_CODE_CONFIRMATION" -> {
                                    OutlinedButton(onClick = { viewModel.cancelOutgoingTransfer() }) { Text("Annuler") }
                                    Button(onClick = { viewModel.confirmOutgoingCode() }) { Text("Le code correspond") }
                                }
                                else -> OutlinedButton(onClick = { viewModel.cancelActiveTransfer() }) { Text("Annuler l'envoi") }
                            }
                        }
                    }

                    "CONNECTING", "ZIPPING" -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        OutlinedButton(onClick = { viewModel.cancelActiveTransfer() }) { Text("Annuler") }
                    }

                    "TRANSFERRING" -> {
                        LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                        Text(
                            listOf(
                                "${(state.progress * 100).toInt()} %",
                                formatProgressBytes(state.bytesTransferred, state.fileSize),
                                formatSpeed(state.speedMbps),
                                formatEta(state.etaSeconds)
                            ).filter { it.isNotEmpty() }.joinToString(" · "),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(onClick = { viewModel.cancelActiveTransfer() }) { Text("Annuler") }
                    }

                    else -> {
                        val errorMessage = state.errorMessage
                        if (state.status == "FAILED" && !errorMessage.isNullOrBlank()) {
                            Text(errorMessage, fontSize = 13.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val savedPath = state.localSavedPath
                            if (state.status == "COMPLETED" && savedPath != null) {
                                val fileOpener = rememberPlatformFileOpener()
                                OutlinedButton(onClick = { fileOpener.openFile(savedPath); viewModel.dismissActiveTransferState() }) { Text("Ouvrir") }
                            }
                            Button(onClick = { viewModel.dismissActiveTransferState() }) { Text("Fermer") }
                        }
                    }
                }
            }
        }
    }
}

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

@Composable
fun ConnectivityDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp)) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text("Aucune connexion détectée", fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.Center)
                Text(
                    "Pour transférer des fichiers, connectez-vous à un réseau Wi-Fi ou activez le partage de connexion.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onDismiss, modifier = Modifier.focusRing()) { Text("Ignorer") }
            }
        }
    }
}

@Composable
fun ThemeSelectionDialog(currentTheme: String, onThemeSelected: (String) -> Unit, onDismiss: () -> Unit) {
    val isAndroid = getPlatformName() == "Android"
    val themes = buildList {
        add(ThemeOption("System", if (isAndroid) "Automatique" else "Comme Windows (clair ou sombre)", Color.Gray))
        add(ThemeOption("Deep Ocean", "Sombre, bleu profond", Color(0xFF7DB4FB)))
        if (isAndroid) add(ThemeOption("Sunset Glow", "Sombre, tons chauds", Color(0xFFFF9E80)))
        add(ThemeOption("Pure Snow", "Clair, épuré", Color(0xFF1D4ED8)))
        if (isAndroid) add(ThemeOption("Warm Amber", "Clair, tons chauds", Color(0xFFFFB300)))
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(24.dp).widthIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Thème", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Column(
                    Modifier.weight(1f, fill = false).selectableGroup().verticalScroll(rememberScrollState()).padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                themes.forEach { theme ->
                    val isSelected = theme.name == currentTheme
                    Row(
                        Modifier.fillMaxWidth().focusRing(12.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                            .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onThemeSelected(theme.name) })
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(16.dp).background(theme.primary, CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(theme.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(theme.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

data class ThemeOption(val name: String, val description: String, val primary: Color)
