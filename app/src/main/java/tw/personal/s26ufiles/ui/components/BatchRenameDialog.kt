package tw.personal.s26ufiles.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tw.personal.s26ufiles.domain.BatchRenameConfig
import tw.personal.s26ufiles.domain.BatchRenameEngine
import tw.personal.s26ufiles.domain.BatchRenameMode
import java.io.File

@Composable
fun BatchRenameDialog(
    files: List<File>,
    onConfirm: (BatchRenameConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf(BatchRenameMode.FIND_REPLACE) }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var useRegex by remember { mutableStateOf(false) }
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var baseName by remember { mutableStateOf("檔案_") }
    var startNumberText by remember { mutableStateOf("1") }
    var padWidthText by remember { mutableStateOf("3") }
    var preserveExt by remember { mutableStateOf(true) }

    val config = remember(
        mode, findText, replaceText, useRegex, prefix, suffix, baseName, startNumberText, padWidthText, preserveExt,
    ) {
        BatchRenameConfig(
            mode = mode,
            findText = findText,
            replaceText = replaceText,
            useRegex = useRegex,
            prefix = prefix,
            suffix = suffix,
            baseName = baseName,
            startNumber = startNumberText.toIntOrNull() ?: 1,
            padWidth = (padWidthText.toIntOrNull() ?: 3).coerceIn(1, 8),
            preserveExtension = preserveExt,
        )
    }

    val previewItems = remember(files, config) {
        BatchRenameEngine.preview(files, config)
    }
    val hasErrors = previewItems.any { it.error != null }
    val hasChanges = previewItems.any { !it.unchanged }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批次重新命名（${files.size} 個項目）") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BatchRenameMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                when (mode) {
                    BatchRenameMode.FIND_REPLACE -> {
                        OutlinedTextField(
                            value = findText,
                            onValueChange = { findText = it },
                            label = { Text("尋找文字") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = replaceText,
                            onValueChange = { replaceText = it },
                            label = { Text("取代為") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = useRegex, onCheckedChange = { useRegex = it })
                            Text("使用正規表示式 (Regex)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    BatchRenameMode.PREFIX_SUFFIX -> {
                        OutlinedTextField(
                            value = prefix,
                            onValueChange = { prefix = it },
                            label = { Text("前綴文字") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = suffix,
                            onValueChange = { suffix = it },
                            label = { Text("後綴文字") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    BatchRenameMode.SEQUENTIAL -> {
                        OutlinedTextField(
                            value = baseName,
                            onValueChange = { baseName = it },
                            label = { Text("基礎名稱") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = startNumberText,
                                onValueChange = { startNumberText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("起始編號") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = padWidthText,
                                onValueChange = { padWidthText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("補零位數") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = preserveExt, onCheckedChange = { preserveExt = it })
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("保留副檔名", style = MaterialTheme.typography.bodySmall)
                }

                HorizontalDivider()
                Text("即時預覽：", style = MaterialTheme.typography.labelMedium)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(previewItems) { item ->
                        Column(modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(
                                text = item.originalName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "→ ${item.newName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.error != null) {
                                    MaterialTheme.colorScheme.error
                                } else if (item.unchanged) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                            item.error?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(config) },
                enabled = hasChanges && !hasErrors,
            ) {
                Text("套用改名")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}
