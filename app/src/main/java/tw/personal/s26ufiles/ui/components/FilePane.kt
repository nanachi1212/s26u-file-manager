package tw.personal.s26ufiles.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tw.personal.s26ufiles.data.StorageHelper
import tw.personal.s26ufiles.domain.FileEntry
import tw.personal.s26ufiles.domain.ViewMode
import tw.personal.s26ufiles.ui.BrowserTab
import java.io.File

@Composable
fun FilePane(
    tab: BrowserTab,
    viewMode: ViewMode,
    isFocused: Boolean,
    isSplitMode: Boolean,
    isBookmarked: Boolean,
    paneLabel: String?,
    onFocusPane: () -> Unit,
    onNavigateUp: () -> Unit,
    onNavigateTo: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleRecursiveSearch: () -> Unit,
    onEntryClick: (FileEntry) -> Unit,
    onEntryLongClick: (FileEntry) -> Unit,
    onShowProperties: (FileEntry) -> Unit,
    onSingleRename: (FileEntry) -> Unit,
    onSingleExtractZip: (FileEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val border = if (isSplitMode && isFocused) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else if (isSplitMode) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = if (isSplitMode) RoundedCornerShape(10.dp) else RoundedCornerShape(0.dp),
        border = border,
        tonalElevation = if (isSplitMode && isFocused) 2.dp else 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Breadcrumb & Quick Actions Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (paneLabel != null) {
                    Surface(
                        color = if (isFocused) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (isFocused) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Text(
                            text = paneLabel,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                IconButton(
                    onClick = {
                        onFocusPane()
                        onNavigateUp()
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "回上一層",
                        modifier = Modifier.size(18.dp),
                    )
                }

                BreadcrumbStrip(
                    currentPath = tab.currentPath,
                    onSegmentClick = { path ->
                        onFocusPane()
                        onNavigateTo(path)
                    },
                    modifier = Modifier.weight(1f),
                )

                IconButton(
                    onClick = {
                        onFocusPane()
                        onToggleBookmark(tab.currentPath)
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "釘選書籤",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Compact Search Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = tab.searchQuery,
                    onValueChange = {
                        onFocusPane()
                        onSearchQueryChange(it)
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    placeholder = {
                        Text(
                            text = if (tab.recursiveSearch) "搜尋含子資料夾…" else "篩選目前資料夾…",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        if (tab.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onFocusPane()
                                    onSearchQueryChange("")
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "清除",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                )

                FilterChip(
                    selected = tab.recursiveSearch,
                    onClick = {
                        onFocusPane()
                        onToggleRecursiveSearch()
                    },
                    label = { Text("子目錄", style = MaterialTheme.typography.labelSmall) },
                )
            }

            HorizontalDivider()

            val selectionMode = tab.selectedPaths.isNotEmpty()
            when {
                tab.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    }
                }
                tab.visibleEntries.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (tab.searchQuery.isNotBlank()) "找不到符合條件的項目" else "此資料夾是空的",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                viewMode == ViewMode.LIST -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(
                            items = tab.visibleEntries,
                            key = { it.path },
                        ) { entry ->
                            FileListRow(
                                entry = entry,
                                isSelected = entry.path in tab.selectedPaths,
                                selectionMode = selectionMode,
                                onClick = {
                                    onFocusPane()
                                    onEntryClick(entry)
                                },
                                onLongClick = {
                                    onFocusPane()
                                    onEntryLongClick(entry)
                                },
                                onShowProperties = {
                                    onFocusPane()
                                    onShowProperties(entry)
                                },
                                onSingleRename = {
                                    onFocusPane()
                                    onSingleRename(entry)
                                },
                                onSingleExtractZip = {
                                    onFocusPane()
                                    onSingleExtractZip(entry)
                                },
                            )
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 104.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(
                            items = tab.visibleEntries,
                            key = { it.path },
                        ) { entry ->
                            FileGridTile(
                                entry = entry,
                                isSelected = entry.path in tab.selectedPaths,
                                selectionMode = selectionMode,
                                onClick = {
                                    onFocusPane()
                                    onEntryClick(entry)
                                },
                                onLongClick = {
                                    onFocusPane()
                                    onEntryLongClick(entry)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreadcrumbStrip(
    currentPath: String,
    onSegmentClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryRoot = remember { StorageHelper.getPrimaryStoragePath() }
    val segments = remember(currentPath, primaryRoot) {
        buildBreadcrumbSegments(currentPath, primaryRoot)
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(currentPath) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Row(
        modifier = modifier.horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEachIndexed { index, (label, path) ->
            if (index > 0) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (index == segments.lastIndex) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .clickable { onSegmentClick(path) }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }
}

private fun buildBreadcrumbSegments(currentPath: String, primaryRoot: String): List<Pair<String, String>> {
    if (currentPath == primaryRoot) return listOf("內部儲存" to primaryRoot)
    if (currentPath.startsWith("$primaryRoot/")) {
        val relative = currentPath.removePrefix("$primaryRoot/")
        val parts = relative.split('/').filter { it.isNotEmpty() }
        val result = mutableListOf("內部儲存" to primaryRoot)
        var acc = primaryRoot
        for (part in parts) {
            acc = "$acc/$part"
            result.add(part to acc)
        }
        return result
    }

    val parts = currentPath.split('/').filter { it.isNotEmpty() }
    val result = mutableListOf<Pair<String, String>>()
    var acc = ""
    for (part in parts) {
        acc = "$acc/$part"
        result.add(part to acc)
    }
    return result.ifEmpty { listOf("/" to File.separator) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    entry: FileEntry,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShowProperties: () -> Unit,
    onSingleRename: () -> Unit,
    onSingleExtractZip: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onLongClick() },
                )
                Spacer(modifier = Modifier.width(4.dp))
            }

            FileThumbnail(entry = entry, size = 42.dp)
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaText = if (entry.isDirectory) {
                    "${entry.childCount} 個項目 · ${formatTimestamp(entry.lastModified)}"
                } else {
                    "${formatByteSize(entry.sizeBytes)} · ${formatTimestamp(entry.lastModified)}"
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "更多動作",
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isSelected) "取消選取" else "選取") },
                        onClick = {
                            showMenu = false
                            onLongClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("重新命名") },
                        onClick = {
                            showMenu = false
                            onSingleRename()
                        },
                    )
                    if (!entry.isDirectory && entry.extension == "zip") {
                        DropdownMenuItem(
                            text = { Text("預覽 / 解壓縮 ZIP") },
                            onClick = {
                                showMenu = false
                                onSingleExtractZip()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("內容與詳細資訊") },
                        onClick = {
                            showMenu = false
                            onShowProperties()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridTile(
    entry: FileEntry,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                FileThumbnail(
                    entry = entry,
                    size = 56.dp,
                    modifier = Modifier.align(Alignment.Center),
                )
                if (selectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onLongClick() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (entry.isDirectory) "${entry.childCount} 項" else formatByteSize(entry.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
