package com.aistudio.seamlessshare

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.aistudio.seamlessshare.ui.SeamlessShareApp
import com.aistudio.seamlessshare.ui.theme.MyApplicationTheme
import com.aistudio.seamlessshare.viewmodel.TransferViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: TransferViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    private fun requestRuntimePermissions() {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    // QR code de connexion ouvert depuis l'appareil photo (lien seamlessshare://connect?...).
    private fun handleConnectionLink(intent: Intent?) {
        val link = intent?.data?.toString() ?: return
        viewModel.openConnectionLink(link)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleConnectionLink(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) requestRuntimePermissions()
        if (savedInstanceState == null) handleConnectionLink(intent)
        setContent {
            val currentTheme by viewModel.currentTheme.collectAsState()
            MyApplicationTheme(themeName = if (currentTheme == "Teal Breeze") "Deep Ocean" else currentTheme) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    SeamlessShareApp(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
