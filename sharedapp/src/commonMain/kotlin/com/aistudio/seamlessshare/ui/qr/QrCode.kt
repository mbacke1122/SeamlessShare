package com.aistudio.seamlessshare.ui.qr

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun QrCodeImage(text: String, size: Int, modifier: Modifier = Modifier)
