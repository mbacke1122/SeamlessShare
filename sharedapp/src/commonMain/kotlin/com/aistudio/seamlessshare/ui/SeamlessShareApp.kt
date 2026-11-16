package com.aistudio.seamlessshare.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.seamlessshare.Logger
import com.aistudio.seamlessshare.isWifiConnected
import com.aistudio.seamlessshare.rememberPlatformClipboard
import com.aistudio.seamlessshare.rememberPlatformFileOpener
import com.aistudio.seamlessshare.ui.qr.QrCodeImage
import com.aistudio.seamlessshare.data.TransferEntity
import com.aistudio.seamlessshare.getPlatformName
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.rememberPlatformFilePicker
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import com.aistudio.seamlessshare.viewmodel.MultiTransferState
import com.aistudio.seamlessshare.viewmodel.IndividualMultiTransfer
import kotlinx.coroutines.flow.StateFlow
import java.net.NetworkInterface
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeamlessShareApp(viewModel: SharedTransferViewModel, modifier: Modifier = Modifier) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val activeTransfer by viewModel.activeTransfer.collectAsState()
    val wifiIpAddress = remember { getLocalWifiIpAddress() }
    var showThemeDialog by remember { mutableStateOf(false) }
    val currentTheme by viewModel.currentTheme.collectAsState()
    
    val isConnected = isWifiConnected()
    var showConnectivityDialog by remember { mutableStateOf(false) }
    
    val platformName = getPlatformName()
    
    LaunchedEffect(isConnected) {
        if (!isConnected) {
            showConnectivityDialog = true
        }
    }

    LaunchedEffect(Unit) {
        println("SeamlessShare starting on $platformName")
    }

    if (showConnectivityDialog) {
        ConnectivityDialog(
            onDismiss = { showConnectivityDialog = false }
        )
    }

    if (showThemeDialog) {
        ThemeSelectionDialog(
            currentTheme = currentTheme,
            onThemeSelected = { newTheme ->
                viewModel.setTheme(newTheme)
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Seamless Share ($platformName)", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showThemeDialog = true }) {
                            Text("🎨")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Envoyer") },
                        icon = { Text("📤") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Recevoir") },
                        icon = { Text("📥") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text("Historique") },
                        icon = { Text("📜") }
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

                val multiTransfer by viewModel.multiTransferState.collectAsState()
                if (multiTransfer.isActive) {
                    MultiTransferDialog(state = multiTransfer, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun SendScreen(viewModel: SharedTransferViewModel) {
    val devices by viewModel.discoveredDevices.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val directIp by viewModel.directTargetIp.collectAsState()
    val recentPeers by viewModel.recentPeers.collectAsState()
    val gatewayDevice = remember { viewModel.getWifiGatewayDevice() }
    
    val historyList by viewModel.transferHistory.collectAsState()
    val sendTransfers = historyList.filter { it.direction == "SEND" }.take(3)

    var selectedTargetDevice by remember { mutableStateOf<DiscoveryDevice?>(null) }
    var showDirectIpDialog by remember { mutableStateOf(false) }

    var isMultiSelectEnabled by remember { mutableStateOf(false) }
    val selectedDevices = remember { mutableStateListOf<DiscoveryDevice>() }
    
    val filePicker = rememberPlatformFilePicker()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Affichage des fichiers récents envoyés sur l'écran d'envoi
            if (sendTransfers.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("DERNIERS ENVOIS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                sendTransfers.forEach { item ->
                                    HistoryCard(item, { viewModel.deleteHistoryItem(item.id) })
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📤", fontSize = 40.sp)
                        Text("Envoi de fichiers sécurisé", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Détectez les appareils Wi-Fi pour un transfert direct.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 13.sp, textAlign = TextAlign.Center)
                        
                        Spacer(Modifier.height(16.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { viewModel.toggleDiscovery() },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isDiscovering) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                if (isDiscovering) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onError, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Arrêter")
                                } else {
                                    Text("🔍")
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scanner")
                                }
                            }
                        }
                    }
                }
            }

            if (gatewayDevice != null) {
                item {
                    Text("HOTSPOT CONNECTÉ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { /* TODO: Trigger File Picker */ },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("📡")
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Hôte Hotspot", fontWeight = FontWeight.Bold)
                                Text("IP: ${gatewayDevice.ip}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("APPAREILS DÉTECTÉS (${devices.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showDirectIpDialog = true }) {
                        Text("IP Manuelle", fontSize = 12.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Envoi multiple", modifier = Modifier.weight(1f), fontSize = 14.sp)
                    Switch(checked = isMultiSelectEnabled, onCheckedChange = { isMultiSelectEnabled = it; if (!it) selectedDevices.clear() })
                }
            }

            if (devices.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(100.dp).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Text("Aucun appareil trouvé", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                    }
                }
            } else {
                items(devices) { device ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (isMultiSelectEnabled) {
                                if (selectedDevices.any { it.ip == device.ip }) {
                                    selectedDevices.removeAll { it.ip == device.ip }
                                } else {
                                    selectedDevices.add(device)
                                }
                            } else {
                                selectedTargetDevice = device
                            }
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("📱")
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(device.name, fontWeight = FontWeight.Bold)
                                Text("IP: ${device.ip}", fontSize = 12.sp)
                            }
                            if (isMultiSelectEnabled) {
                                Checkbox(checked = selectedDevices.any { it.ip == device.ip }, onCheckedChange = null)
                            }
                        }
                    }
                }
            }

            if (recentPeers.isNotEmpty()) {
                item { Text("APPAREILS RÉCENTS", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                items(recentPeers) { device ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            selectedTargetDevice = device
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("🕒")
                            Spacer(Modifier.width(12.dp))
                            Text(device.name, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }

    if (showDirectIpDialog) {
        var ipInput by remember { mutableStateOf(directIp) }
        var portInput by remember { mutableStateOf("8282") }
        Dialog(onDismissRequest = { showDirectIpDialog = false }) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Connexion IP Directe", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = ipInput, onValueChange = { ipInput = it }, label = { Text("Adresse IP") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = portInput, onValueChange = { portInput = it }, label = { Text("Port (ex: 8282)") }, modifier = Modifier.fillMaxWidth())
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showDirectIpDialog = false }) { Text("Annuler") }
                        Button(onClick = {
                            showDirectIpDialog = false
                            val port = portInput.toIntOrNull() ?: 8282
                            selectedTargetDevice = DiscoveryDevice("Direct", ipInput, port)
                        }, enabled = ipInput.isNotEmpty()) { Text("Continuer") }
                    }
                }
            }
        }
    }
    
    if (selectedTargetDevice != null) {
        Dialog(onDismissRequest = { selectedTargetDevice = null }) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Que voulez-vous envoyer ?", fontWeight = FontWeight.Bold)
                    Text("Destinataire : ${selectedTargetDevice?.name}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha=0.6f))
                    
                    Button(onClick = {
                        val ip = selectedTargetDevice!!.ip
                        val port = selectedTargetDevice!!.port
                        selectedTargetDevice = null
                        filePicker.pickFile { uri -> viewModel.sendFile(ip, port, uri) }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("📄 Envoyer un Fichier")
                    }
                    
                    Button(onClick = {
                        val ip = selectedTargetDevice!!.ip
                        val port = selectedTargetDevice!!.port
                        selectedTargetDevice = null
                        filePicker.pickFolder { uri -> viewModel.sendFile(ip, port, uri) }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("📁 Envoyer un Dossier")
                    }

                    TextButton(onClick = { selectedTargetDevice = null }, modifier = Modifier.align(Alignment.End)) { 
                        Text("Annuler") 
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiveScreen(viewModel: SharedTransferViewModel, wifiIpAddress: String) {
    val localDeviceName = viewModel.localDeviceName
    val activePort by viewModel.activeServerPort.collectAsState()
    val isWebPortalActive by viewModel.isWebPortalActive.collectAsState()
    val webPortalPort by viewModel.webPortalPort.collectAsState()
    val webPortalPin by viewModel.webPortalPin.collectAsState()
    val webPortalClients by viewModel.webPortalClients.collectAsState()
    val clipboard = rememberPlatformClipboard()
    
    val historyList by viewModel.transferHistory.collectAsState()
    val receiveTransfers = historyList.filter { it.direction == "RECEIVE" }.take(5)

    val infiniteTransition = rememberInfiniteTransition()
    val waveScale by infiniteTransition.animateFloat(0.4f, 1.0f, infiniteRepeatable(tween(2500), RepeatMode.Restart))
    val waveAlpha by infiniteTransition.animateFloat(0.6f, 0.0f, infiniteRepeatable(tween(2500), RepeatMode.Restart))

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Affichage des fichiers récents reçus
        if (receiveTransfers.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("📥", fontSize = 14.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("DERNIERS REÇUS / SCAN", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        receiveTransfers.forEach { item ->
                            HistoryCard(item, { viewModel.deleteHistoryItem(item.id) })
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.size(160.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(color = Color(0xFF10B981), radius = (size.minDimension / 2) * waveScale, alpha = waveAlpha, style = Stroke(2.dp.toPx()))
            }
            Box(Modifier.size(64.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                Text("🔒", fontSize = 32.sp)
            }
        }

        Text("Prêt à recevoir", fontSize = 19.sp, fontWeight = FontWeight.Bold)

        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("IP Locale : $wifiIpAddress", fontWeight = FontWeight.SemiBold)
                Text("Nom : $localDeviceName", fontSize = 12.sp)
                Button(onClick = {
                    clipboard.copyText("IP", wifiIpAddress)
                }, modifier = Modifier.fillMaxWidth()) { Text("Copier l'IP") }
            }
        }

        if (activePort != -1) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Scan pour connexion rapide", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    QrCodeImage("seamless-share://$wifiIpAddress:$activePort", 512, modifier = Modifier.size(140.dp).background(Color.White).padding(8.dp))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("💻")
                    Spacer(Modifier.width(12.dp))
                    Text("Portail Web PC", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Switch(checked = isWebPortalActive, onCheckedChange = { viewModel.toggleWebPortal() })
                }

                    if (isWebPortalActive) {
                        val portalUrl = "http://$wifiIpAddress:$webPortalPort"
                        Text("Code PIN : ${webPortalPin ?: "----"}", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                        Text(portalUrl, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                        
                        val filePicker = rememberPlatformFilePicker()
                        Button(onClick = { 
                            filePicker.pickFile { uri ->
                                // On ajoute le fichier au serveur web
                                // viewModel.addFileToWebPortal(uri) // TODO: Implémenter si besoin
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("Ajouter un fichier au portail")
                        }

                        val webTransfers = historyList.filter { it.peerName.contains("Portail") }.take(3)
                        
                        if (webTransfers.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Fichiers récents du portail :", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                webTransfers.forEach { item ->
                                    HistoryCard(item, { viewModel.deleteHistoryItem(item.id) })
                                }
                            }
                        }

                        if (webPortalClients.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            Text("Navigateurs connectés :", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            webPortalClients.forEach { ip ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🌐")
                                    Spacer(Modifier.width(8.dp))
                                    Text(ip, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Online", color = Color(0xFF10B981), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
            }
        }
    }
}

@Composable
fun HistoryScreen(viewModel: SharedTransferViewModel) {
    val historyList by viewModel.transferHistory.collectAsState()
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("HISTORIQUE", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (historyList.isNotEmpty()) {
                IconButton(onClick = { viewModel.clearAllHistory() }) { Text("🗑️") }
            }
        }
        if (historyList.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Historique vide", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)) }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(historyList) { item -> HistoryCard(item, { viewModel.deleteHistoryItem(item.id) }) }
            }
        }
    }
}

@Composable
fun HistoryCard(item: TransferEntity, onDelete: () -> Unit) {
    val fileOpener = rememberPlatformFileOpener()
    Card(
        modifier = Modifier.fillMaxWidth().clickable { 
            item.localPath?.let { fileOpener.openFile(it) }
        }, 
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (item.direction == "SEND") "📤" else "📥", fontSize = 18.sp)
                Text(
                    text = if (item.peerName.contains("Portail")) "WEB" else if (item.peerName.contains("Stockage")) "DISK" else "P2P",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.fileName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (item.peerName.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                item.peerName, 
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Text("${formatFileSize(item.fileSize)} • ${item.status}", fontSize = 11.sp)
            }
            IconButton(onClick = onDelete) { Text("❌") }
        }
    }
}

@Composable
fun MultiTransferDialog(state: MultiTransferState, viewModel: SharedTransferViewModel) {
    Dialog(onDismissRequest = { viewModel.dismissMultiTransfer() }) {
        Card(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Transfert Multiple", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                state.transfers.values.forEach { ind ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ind.peerName, Modifier.weight(1f), fontSize = 14.sp)
                        Text("${(ind.progress * 100).toInt()}%", fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress = { ind.progress }, modifier = Modifier.fillMaxWidth())
                }
                Button(onClick = { viewModel.dismissMultiTransfer() }, modifier = Modifier.align(Alignment.End)) { Text("Fermer") }
            }
        }
    }
}

@Composable
fun ActiveTransferDialog(state: ActiveTransferState, viewModel: SharedTransferViewModel) {
    Dialog(onDismissRequest = { if (state.status == "COMPLETED" || state.status == "FAILED") viewModel.dismissActiveTransferState() }) {
        Card(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val statusText = when(state.status) {
                    "AWAITING_APPROVAL" -> "Approbation requise"
                    "AWAITING_CODE_CONFIRMATION" -> "Vérifiez le code"
                    "AWAITING_REMOTE_APPROVAL" -> "En attente de l'autre appareil"
                    "CONNECTING" -> "Connexion..."
                    "TRANSFERRING" -> "Transfert en cours"
                    "COMPLETED" -> "Terminé"
                    "FAILED" -> "Échec"
                    else -> state.status
                }
                Text(statusText, fontWeight = FontWeight.Bold)

                if (state.status == "AWAITING_APPROVAL" || state.status == "AWAITING_CODE_CONFIRMATION" || state.status == "AWAITING_REMOTE_APPROVAL") {
                    Text(state.verificationCode ?: "", fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 8.sp, color = MaterialTheme.colorScheme.primary)
                    val hintColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    when (state.status) {
                        "AWAITING_APPROVAL" -> {
                            Text("Demande de ${state.peerName}. N'acceptez que si ce code est le même sur son appareil.", fontSize = 12.sp, textAlign = TextAlign.Center, color = hintColor)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = { viewModel.rejectIncomingTransfer() }) { Text("Refuser") }
                                Button(onClick = { viewModel.approveIncomingTransfer() }) { Text("Accepter") }
                            }
                        }
                        "AWAITING_CODE_CONFIRMATION" -> {
                            // Rien n'est envoyé tant que l'émetteur n'a pas confirmé le code.
                            Text("Ce code doit être identique sur ${state.peerName.ifEmpty { "l'autre appareil" }}. S'il est différent, annulez.", fontSize = 12.sp, textAlign = TextAlign.Center, color = hintColor)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = { viewModel.cancelOutgoingTransfer() }) { Text("Annuler") }
                                Button(onClick = { viewModel.confirmOutgoingCode() }) { Text("Le code correspond") }
                            }
                        }
                        else -> {
                            Text("Code confirmé. En attente de l'acceptation sur l'autre appareil…", fontSize = 12.sp, textAlign = TextAlign.Center, color = hintColor)
                        }
                    }
                } else if (state.status == "TRANSFERRING") {
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                    val etaText = if (state.etaSeconds > 0) " • ~${state.etaSeconds}s" else ""
                    Text("${(state.progress * 100).toInt()}% • ${String.format("%.1f Mbps", state.speedMbps)}$etaText")
                } else {
                    val errorMessage = state.errorMessage
                    if (state.status == "FAILED" && !errorMessage.isNullOrBlank()) {
                        Text(errorMessage, fontSize = 13.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = { viewModel.dismissActiveTransferState() }) { Text("Fermer") }
                }
            }
        }
    }
}

private fun formatFileSize(size: Long): String {
    if (size <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format("%.1f %s", size / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}

private fun getLocalWifiIpAddress(): String {
    try {
        val networkInterfaces = NetworkInterface.getNetworkInterfaces()
        for (intf in Collections.list(networkInterfaces)) {
            for (addr in Collections.list(intf.inetAddresses)) {
                if (!addr.isLoopbackAddress) {
                    val sAddr = addr.hostAddress ?: ""
                    if (sAddr.indexOf(':') < 0) return sAddr
                }
            }
        }
    } catch (ex: Exception) {}
    return "192.168.1.1"
}

@Composable
fun ConnectivityDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("📡")
                }
                
                Text(
                    "Aucune connexion détectée",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center
                )
                
                Text(
                    "Pour transférer des fichiers, vous devez être connecté à un réseau Wi-Fi ou activer votre partage de connexion.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
                
                Spacer(Modifier.height(8.dp))
                
                TextButton(onClick = onDismiss) {
                    Text("Ignorer", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
fun ThemeSelectionDialog(currentTheme: String, onThemeSelected: (String) -> Unit, onDismiss: () -> Unit) {
    val platformName = getPlatformName()
    val isAndroid = platformName == "Android"
    
    val themes = if (isAndroid) {
        listOf(
            ThemeOption("System", "Automatique", Color.Gray, Color.LightGray, Color.Transparent),
            ThemeOption("Deep Ocean", "Sombre - Bleu profond", Color(0xFF3B82F6), Color(0xFF60A5FA), Color(0xFF0F172A)),
            ThemeOption("Sunset Glow", "Sombre - Chaud", Color(0xFFF4511E), Color(0xFFFF8A65), Color(0xFF1A1C1E)),
            ThemeOption("Pure Snow", "Clair - Épuré", Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFFF8FAFC)),
            ThemeOption("Warm Amber", "Clair - Chaud", Color(0xFFFFB300), Color(0xFFFFD54F), Color(0xFFFFF8E1))
        )
    } else {
        listOf(
            ThemeOption("System", "Automatique (Windows)", Color.Gray, Color.LightGray, Color.Transparent),
            ThemeOption("Deep Ocean", "Windows - Deep Ocean", Color(0xFF3B82F6), Color(0xFF60A5FA), Color(0xFF0F172A)),
            ThemeOption("Pure Snow", "Windows - Pure Snow", Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFFF8FAFC))
        )
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Choisir un thème ($platformName)", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                themes.forEach { theme ->
                    val isSelected = theme.name == currentTheme
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent).clickable { onThemeSelected(theme.name) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(16.dp).background(theme.primary, CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(theme.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(theme.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                        if (isSelected) Text("✅")
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Fermer") }
            }
        }
    }
}

data class ThemeOption(val name: String, val description: String, val primary: Color, val secondary: Color, val bg: Color)
