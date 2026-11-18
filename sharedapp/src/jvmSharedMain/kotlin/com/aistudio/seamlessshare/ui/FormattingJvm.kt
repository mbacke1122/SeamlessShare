package com.aistudio.seamlessshare.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

internal actual fun formatShortDate(timestamp: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(timestamp))
