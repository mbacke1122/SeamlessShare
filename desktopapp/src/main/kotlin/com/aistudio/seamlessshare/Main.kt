package com.aistudio.seamlessshare

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.aistudio.seamlessshare.ui.SeamlessShareApp
import com.aistudio.seamlessshare.ui.theme.MyApplicationTheme
import com.aistudio.seamlessshare.viewmodel.DesktopTransferViewModel

fun main() {
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "SeamlessShare Desktop",
        ) {
            MyApplicationTheme {
                SeamlessShareApp(viewModel = DesktopTransferViewModel())
            }
        }
    }
}
