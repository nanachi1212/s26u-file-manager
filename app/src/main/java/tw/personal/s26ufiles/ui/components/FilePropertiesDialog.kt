package tw.personal.s26ufiles.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import tw.personal.s26ufiles.ui.PropertiesDialogState

@Composable
fun FilePropertiesDialog(
    state: PropertiesDialogState,
    onPathCopied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val entry = state.entry

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("詳細資訊") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PropRow("名稱", entry.name)
                PropRow("完整路徑", entry.path)
                PropRow("類型", state.mimeType)
                PropRow("實際大小", "${formatByteSize(state.computedSizeBytes)} (${state.computedSizeBytes} B)")
                if (entry.isDirectory) {
                    PropRow("直接子項目數", "${entry.childCount} 個")
                }
                PropRow("最後修改", formatTimestamp(entry.lastModified))
                PropRow("讀寫權限", state.permissions)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("關閉")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = {
                clipboard.setText(AnnotatedString(entry.path))
                onPathCopied()
            }) {
                Text("複製路徑")
            }
        },
    )
}

@Composable
private fun PropRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
