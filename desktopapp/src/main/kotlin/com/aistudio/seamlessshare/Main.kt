package com.aistudio.seamlessshare

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import com.aistudio.seamlessshare.ui.desktop.DesktopMainScreen
import com.aistudio.seamlessshare.ui.desktop.DesktopUiState
import com.aistudio.seamlessshare.ui.theme.MyApplicationTheme
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import com.aistudio.seamlessshare.viewmodel.DesktopTransferViewModel
import java.awt.Dimension
import java.awt.SystemTray
import java.awt.Taskbar
import java.awt.Window
import java.util.prefs.Preferences
import javax.imageio.ImageIO
import javax.swing.UIManager

private const val APP_NAME = "Seamless Share"
private val prefs: Preferences = Preferences.userRoot().node("com/aistudio/seamlessshare")

fun main() {
    // Sélecteurs de dossiers Swing avec l'apparence de Windows plutôt que celle de Java.
    try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) } catch (_: Exception) {}

    val viewModel = DesktopTransferViewModel()
    val appIcon = loadAppIcon()
    // Sans zone de notification, fermer la fenêtre doit quitter : sinon l'app deviendrait inaccessible.
    val trayAvailable = SystemTray.isSupported()

    application {
        val ui = remember { DesktopUiState(viewModel) }
        val windowState = rememberWindowState(
            size = DpSize(prefs.getFloat("window.width", 1040f).dp, prefs.getFloat("window.height", 700f).dp),
            position = WindowPosition(androidx.compose.ui.Alignment.Center)
        )
        var isVisible by remember { mutableStateOf(true) }
        var trayHintShown by remember { mutableStateOf(false) }
        val trayState = rememberTrayState()
        val transfer by viewModel.activeTransfer.collectAsState()
        val theme by viewModel.currentTheme.collectAsState()

        fun saveWindowSize() {
            try {
                prefs.putFloat("window.width", windowState.size.width.value)
                prefs.putFloat("window.height", windowState.size.height.value)
            } catch (_: Exception) {}
        }

        fun quit() {
            saveWindowSize()
            viewModel.close()
            exitApplication()
        }

        if (trayAvailable) {
            Tray(
                icon = appIcon,
                state = trayState,
                tooltip = APP_NAME,
                onAction = { isVisible = true },
                menu = {
                    Item("Ouvrir $APP_NAME", onClick = { isVisible = true })
                    Separator()
                    Item("Quitter", onClick = { quit() })
                }
            )
        }

        Window(
            onCloseRequest = {
                saveWindowSize()
                if (trayAvailable) {
                    // La fenêtre se cache, mais l'app reste joignable par les autres appareils.
                    isVisible = false
                    if (!trayHintShown) {
                        trayHintShown = true
                        trayState.sendNotification(
                            Notification(APP_NAME, "La réception continue en arrière-plan. Pour quitter, utilisez l'icône de la zone de notification.")
                        )
                    }
                } else {
                    quit()
                }
            },
            visible = isVisible,
            title = APP_NAME,
            icon = appIcon,
            state = windowState,
            onKeyEvent = { ui.handleKey(it) }
        ) {
            LaunchedEffect(Unit) {
                window.minimumSize = Dimension(820, 560)
                ui.window = window
            }

            // Progression visible sur l'icône de la barre des tâches.
            LaunchedEffect(transfer.status, (transfer.progress * 100).toInt()) {
                updateTaskbarProgress(window, transfer)
            }

            // Une demande entrante doit être vue même si la fenêtre est cachée ou en arrière-plan.
            LaunchedEffect(transfer.status) {
                val inBackground = !isVisible || !window.isFocused
                when (transfer.status) {
                    "AWAITING_APPROVAL" -> {
                        isVisible = true
                        window.toFront()
                        if (inBackground) {
                            trayState.sendNotification(Notification("Demande de transfert", "${transfer.peerName} veut vous envoyer un fichier."))
                        }
                    }
                    "COMPLETED" -> if (inBackground && transfer.direction == "RECEIVE") {
                        trayState.sendNotification(Notification("Fichier reçu", transfer.fileName.ifEmpty { "Transfert terminé" }))
                    }
                    "FAILED" -> if (inBackground) {
                        trayState.sendNotification(Notification("Échec du transfert", transfer.errorMessage ?: "", Notification.Type.Error))
                    }
                }
            }

            // Fichier déposé depuis le navigateur d'un autre appareil (portail web).
            val portalReception by viewModel.lastPortalReception.collectAsState()
            LaunchedEffect(portalReception) {
                val received = portalReception ?: return@LaunchedEffect
                if (!isVisible || !window.isFocused) {
                    trayState.sendNotification(Notification("Fichier reçu par le portail web", received.fileName))
                }
            }

            MyApplicationTheme(themeName = theme) {
                DesktopMainScreen(ui)
            }
        }
    }
}

private fun loadAppIcon(): Painter {
    val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")
        ?: error("Ressource icon.png introuvable")
    return stream.use { BitmapPainter(ImageIO.read(it).toComposeImageBitmap()) }
}

private fun updateTaskbarProgress(window: Window, state: ActiveTransferState) {
    try {
        if (!Taskbar.isTaskbarSupported()) return
        val taskbar = Taskbar.getTaskbar()
        if (!taskbar.isSupported(Taskbar.Feature.PROGRESS_STATE_WINDOW)) return
        when (state.status) {
            "TRANSFERRING" -> {
                taskbar.setWindowProgressState(window, Taskbar.State.NORMAL)
                taskbar.setWindowProgressValue(window, (state.progress * 100).toInt().coerceIn(0, 100))
            }
            "CONNECTING", "ZIPPING", "AWAITING_REMOTE_APPROVAL" -> taskbar.setWindowProgressState(window, Taskbar.State.INDETERMINATE)
            "FAILED" -> taskbar.setWindowProgressState(window, Taskbar.State.ERROR)
            else -> taskbar.setWindowProgressState(window, Taskbar.State.OFF)
        }
    } catch (_: Exception) {
        // Barre des tâches indisponible : la progression reste affichée dans la fenêtre.
    }
}
