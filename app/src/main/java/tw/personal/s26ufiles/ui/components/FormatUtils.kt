package tw.personal.s26ufiles.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "未知時間"
    val formatter = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.TAIWAN)
    return formatter.format(Date(millis))
}
