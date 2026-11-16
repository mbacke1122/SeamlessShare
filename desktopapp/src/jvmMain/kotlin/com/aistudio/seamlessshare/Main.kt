package com.aistudio.seamlessshare

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import com.aistudio.seamlessshare.ui.desktop.DesktopMainScreen
import com.aistudio.seamlessshare.ui.theme.DesktopApplicationTheme
import com.aistudio.seamlessshare.viewmodel.DesktopTransferViewModel

fun main() {
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Seamless Share Pro",
            state = WindowState(width = 1100.dp, height = 750.dp)
        ) {
            DesktopApplicationTheme {
                DesktopMainScreen(viewModel = DesktopTransferViewModel())
            }
        }
    }
}
