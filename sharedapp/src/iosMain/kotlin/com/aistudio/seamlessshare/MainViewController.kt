package com.aistudio.seamlessshare

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.ui.DeviceRadar
import com.aistudio.seamlessshare.ui.ScreenTitle
import com.aistudio.seamlessshare.ui.platformLabel
import com.aistudio.seamlessshare.ui.theme.MyApplicationTheme
import platform.UIKit.UIViewController

/**
 * Découverte des appareils, fournie par le code Swift (Bonjour via Network.framework).
 * Les rappels sont appelés sur le fil principal.
 */
interface DeviceBrowser {
    fun start(onUpdate: (List<DiscoveryDevice>) -> Unit, onError: (String) -> Unit)
    fun stop()
}

/** Point d'entrée appelé par l'app Swift (iosApp). */
fun MainViewController(browser: DeviceBrowser): UIViewController = ComposeUIViewController {
    MyApplicationTheme { PrototypeScreen(browser) }
}

/**
 * Première version iPhone (phase 0) : vérifie, sur un vrai iPhone, la permission « Réseau local »
 * et que les appareils Android et Windows sont bien découverts par Bonjour.
 */
@Composable
fun PrototypeScreen(browser: DeviceBrowser) {
    var devices by remember { mutableStateOf(emptyList<DiscoveryDevice>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<DiscoveryDevice?>(null) }

    DisposableEffect(browser) {
        browser.start(
            onUpdate = { list -> devices = list; error = null },
            onError = { message -> error = message }
        )
        onDispose { browser.stop() }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ScreenTitle(
                "Seamless Share",
                status = when {
                    error != null -> "Recherche impossible"
                    devices.isEmpty() -> "Recherche à proximité…"
                    devices.size == 1 -> "1 appareil à proximité"
                    else -> "${devices.size} appareils à proximité"
                },
                statusDot = error == null,
                style = MaterialTheme.typography.displaySmall,
                wrapWidth = 0.dp
            )

            DeviceRadar(
                devices = devices,
                selectedName = selected?.name,
                isSearching = error == null,
                onSelect = { selected = it },
                avatarSize = 52.dp,
                maxOnRadar = 4,
                modifier = Modifier.fillMaxWidth().height(340.dp),
                emptyHint = "Ouvrez Seamless Share sur un téléphone Android ou un PC Windows connecté au même Wi-Fi."
            )

            error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

            selected?.let { device ->
                Text("${device.name} · ${platformLabel(device.platform)}", style = MaterialTheme.typography.titleMedium)
            }

            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Version de test", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Cette première version vérifie que votre iPhone voit vos appareils Android et Windows sur le Wi-Fi. " +
                            "L'envoi et la réception de fichiers arriveront dans les prochaines versions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
