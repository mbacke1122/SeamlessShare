package com.aistudio.seamlessshare.ui

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()

internal actual fun formatShortDate(timestamp: Long): String {
    val formatter = NSDateFormatter().apply { dateFormat = "dd/MM/yyyy" }
    return formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(timestamp / 1000.0))
}
