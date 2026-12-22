package com.trysomethingdifferent.app.update

import java.util.Locale

/** Use the same decimal units for the offered APK and the active transfer. */
internal fun downloadSize(bytes: Long): String = when {
    bytes >= 1_000_000 -> String.format(Locale.ROOT, "%.1f MB", bytes / 1_000_000.0)
    bytes >= 1_000 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1_000.0)
    else -> "$bytes B"
}
