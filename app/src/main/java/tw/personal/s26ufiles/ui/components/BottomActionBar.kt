package tw.personal.s26ufiles.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import tw.personal.s26ufiles.ui.ClipboardState

@Composable
fun BottomActionBar(
    selectedCount: Int,
    isSplitMode: Boolean,
    clipboard: ClipboardState?,
    trashCount: Int,
    onCreateFolder: () -> Unit,
    onCreateFile: () -> Unit,
    onPaste: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenTrash: () -> Unit,
    onCopyToClipboard: () -> Unit,
    onCutToClipboard: () -> Unit,
    onCopyToOtherPane: () -> Unit,
    onMoveToOtherPane: () -> Unit,
    onBatchRename: () -> Unit,
    onCompressZip: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMoreMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectedCount == 0) {
                ActionButton(
                    icon = Icons.Default.CreateNewFolder,
                    label = "新資料夾",
                    onClick = onCreateFolder,
                )
                ActionButton(
                    icon = Icons.Default.NoteAdd,
                    label = "新檔案",
                    onClick = onCreateFile,
                )
                if (clipboard != null) {
                    ActionButton(
                        icon = Icons.Default.ContentPaste,
                        label = "貼上(${clipboard.paths.size})",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onPaste,
                    )
                }
                ActionButton(
                    icon = Icons.Default.SelectAll,
                    label = "全選",
                    onClick = onSelectAll,
                )
                ActionButton(
                    icon = Icons.Default.DeleteOutline,
                    label = if (trashCount > 0) "回收桶($trashCount)" else "回收桶",
                    onClick = onOpenTrash,
                )
            } else {
                if (isSplitMode) {
                    ActionButton(
                        icon = Icons.Default.ContentCopy,
                        label = "複製到對窗",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onCopyToOtherPane,
                    )
                    ActionButton(
                        icon = Icons.AutoMirrored.Filled.DriveFileMove,
                        label = "搬移到對窗",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onMoveToOtherPane,
                    )
                } else {
                    ActionButton(
                        icon = Icons.Default.ContentCopy,
                        label = "複製",
                        onClick = onCopyToClipboard,
                    )
                    ActionButton(
                        icon = Icons.Default.ContentCut,
                        label = "剪下",
                        onClick = onCutToClipboard,
                    )
                }

                ActionButton(
                    icon = Icons.Default.DriveFileRenameOutline,
                    label = if (selectedCount > 1) "批次改名" else "改名",
                    onClick = onBatchRename,
                )
                ActionButton(
                    icon = Icons.Default.FolderZip,
                    label = "壓縮",
                    onClick = onCompressZip,
                )
                ActionButton(
                    icon = Icons.Default.Delete,
                    label = "刪除($selectedCount)",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDelete,
                )

                Box {
                    ActionButton(
                        icon = Icons.Default.MoreHoriz,
                        label = "更多",
                        onClick = { showMoreMenu = true },
                    )
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        if (isSplitMode) {
                            DropdownMenuItem(
                                text = { Text("複製到剪貼簿") },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onCopyToClipboard()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("剪下到剪貼簿") },
                                leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onCutToClipboard()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("分享") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onShare()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("全選") },
                            leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onSelectAll()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("反選") },
                            onClick = {
                                showMoreMenu = false
                                onInvertSelection()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("取消選取") },
                            leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onClearSelection()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
        )
    }
}
