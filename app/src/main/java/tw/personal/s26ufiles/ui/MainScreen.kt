package tw.personal.s26ufiles.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tw.personal.s26ufiles.domain.FileEntry
import tw.personal.s26ufiles.domain.FileSortField
import tw.personal.s26ufiles.domain.SortOrder
import tw.personal.s26ufiles.domain.ViewMode
import tw.personal.s26ufiles.ui.components.BatchRenameDialog
import tw.personal.s26ufiles.ui.components.BookmarksDrawerSheet
import tw.personal.s26ufiles.ui.components.BottomActionBar
import tw.personal.s26ufiles.ui.components.DeleteConfirmDialog
import tw.personal.s26ufiles.ui.components.FilePane
import tw.personal.s26ufiles.ui.components.FilePropertiesDialog
import tw.personal.s26ufiles.ui.components.NameInputDialog
import tw.personal.s26ufiles.ui.components.OperationProgressDialog
import tw.personal.s26ufiles.ui.components.PermissionGateCard
import tw.personal.s26ufiles.ui.components.RecycleBinSheet
import tw.personal.s26ufiles.ui.components.TabStripBar
import tw.personal.s26ufiles.ui.components.TextViewerDialog
import tw.personal.s26ufiles.ui.components.ZipPreviewDialog
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: FileManagerUiState,
    onRequestStoragePermission: () -> Unit,
    onSelectTab: (String) -> Unit,
    onAddTab: () -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleSplitMode: () -> Unit,
    onFocusPane: (PaneTarget) -> Unit,
    onToggleViewMode: () -> Unit,
    onSetSort: (FileSortField, SortOrder) -> Unit,
    onToggleShowHidden: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateUp: (String) -> Unit,
    onNavigateTo: (String, String) -> Unit,
    onNavigateFocusedTo: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    isBookmarked: (String) -> Boolean,
    onSearchQueryChange: (String, String) -> Unit,
    onToggleRecursiveSearch: (String) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    onOpenExternalFile: (File) -> Unit,
    onToggleSelection: (String, String) -> Unit,
    onSelectAll: (String) -> Unit,
    onInvertSelection: (String) -> Unit,
    onClearSelection: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onCopyToClipboard: () -> Unit,
    onCutToClipboard: () -> Unit,
    onPasteClipboard: () -> Unit,
    onCopyToOtherPane: () -> Unit,
    onMoveToOtherPane: () -> Unit,
    onSingleRename: (String, String) -> Unit,
    onBatchRename: (List<File>, tw.personal.s26ufiles.domain.BatchRenameConfig) -> Unit,
    onCompressZip: (String) -> Unit,
    onDeleteSelected: (Boolean) -> Unit,
    onShareSelected: (List<File>) -> Unit,
    onInspectZip: (File) -> Unit,
    onDismissZipPreview: () -> Unit,
    onExtractZip: (File, Boolean) -> Unit,
    onDismissTextViewer: () -> Unit,
    onShowProperties: (FileEntry) -> Unit,
    onDismissProperties: () -> Unit,
    onRefreshTrash: () -> Unit,
    onRestoreTrash: (String) -> Unit,
    onDeleteTrashPermanently: (String) -> Unit,
    onEmptyTrash: () -> Unit,
    onCancelOperation: () -> Unit,
    onPostMessage: (String) -> Unit,
    onClearSnackbar: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearSnackbar()
    }

    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showRecycleBinSheet by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var singleRenameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var showBatchRenameDialog by remember { mutableStateOf(false) }
    var showCompressZipDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val focusedTab = uiState.focusedTab
    val selectedEntries = remember(focusedTab?.visibleEntries, focusedTab?.selectedPaths) {
        focusedTab?.visibleEntries?.filter { it.path in focusedTab.selectedPaths }.orEmpty()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { showBookmarksSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.Bookmarks,
                            contentDescription = "書籤與儲存空間",
                        )
                    }
                },
                title = {
                    val count = focusedTab?.selectedPaths?.size ?: 0
                    Text(if (count > 0) "已選 $count 個項目" else "極速檔案")
                },
                actions = {
                    IconButton(onClick = onToggleSplitMode) {
                        Icon(
                            imageVector = Icons.Default.Splitscreen,
                            contentDescription = "上下雙視窗模式",
                            tint = if (uiState.isSplitMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                    IconButton(onClick = onToggleViewMode) {
                        Icon(
                            imageVector = if (uiState.viewMode == ViewMode.LIST) {
                                Icons.Default.GridView
                            } else {
                                Icons.AutoMirrored.Filled.ViewList
                            },
                            contentDescription = "切換清單／網格",
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "排序",
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            FileSortField.entries.forEach { field ->
                                val selected = uiState.sortField == field
                                val orderTag = if (selected) {
                                    if (uiState.sortOrder == SortOrder.ASC) " (↑)" else " (↓)"
                                } else {
                                    ""
                                }
                                DropdownMenuItem(
                                    text = { Text("${field.label}$orderTag") },
                                    trailingIcon = if (selected) {
                                        { Icon(Icons.Default.Check, contentDescription = null) }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        val nextOrder = if (selected) {
                                            if (uiState.sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
                                        } else {
                                            SortOrder.ASC
                                        }
                                        onSetSort(field, nextOrder)
                                    },
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多設定")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("顯示隱藏檔案 (.開頭)") },
                                trailingIcon = if (uiState.showHidden) {
                                    { Icon(Icons.Default.Check, contentDescription = null) }
                                } else {
                                    null
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleShowHidden()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("安全資源回收桶 (${uiState.trashedItems.size})") },
                                onClick = {
                                    showOverflowMenu = false
                                    onRefreshTrash()
                                    showRecycleBinSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("重新整理") },
                                onClick = {
                                    showOverflowMenu = false
                                    onRefresh()
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (uiState.hasAllFilesAccess && focusedTab != null) {
                BottomActionBar(
                    selectedCount = focusedTab.selectedPaths.size,
                    isSplitMode = uiState.isSplitMode,
                    clipboard = uiState.clipboard,
                    trashCount = uiState.trashedItems.size,
                    onCreateFolder = { showCreateFolderDialog = true },
                    onCreateFile = { showCreateFileDialog = true },
                    onPaste = onPasteClipboard,
                    onSelectAll = { onSelectAll(focusedTab.id) },
                    onInvertSelection = { onInvertSelection(focusedTab.id) },
                    onClearSelection = { onClearSelection(focusedTab.id) },
                    onOpenTrash = {
                        onRefreshTrash()
                        showRecycleBinSheet = true
                    },
                    onCopyToClipboard = onCopyToClipboard,
                    onCutToClipboard = onCutToClipboard,
                    onCopyToOtherPane = onCopyToOtherPane,
                    onMoveToOtherPane = onMoveToOtherPane,
                    onBatchRename = {
                        if (selectedEntries.size == 1) {
                            singleRenameTarget = selectedEntries.first()
                        } else if (selectedEntries.size > 1) {
                            showBatchRenameDialog = true
                        }
                    },
                    onCompressZip = { showCompressZipDialog = true },
                    onDelete = { showDeleteDialog = true },
                    onShare = { onShareSelected(selectedEntries.map { File(it.path) }) },
                )
            }
        },
    ) { innerPadding ->
        if (!uiState.hasAllFilesAccess) {
            PermissionGateCard(
                onGrantClick = onRequestStoragePermission,
                modifier = Modifier.padding(innerPadding),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                TabStripBar(
                    tabs = uiState.tabs,
                    focusedTabId = focusedTab?.id.orEmpty(),
                    secondaryTabId = uiState.secondaryTab?.id.orEmpty(),
                    isSplitMode = uiState.isSplitMode,
                    onSelectTab = onSelectTab,
                    onAddTab = onAddTab,
                    onCloseTab = onCloseTab,
                )

                val primaryTab = uiState.activeTab
                val secondaryTab = uiState.secondaryTab

                if (!uiState.isSplitMode) {
                    if (primaryTab != null) {
                        FilePane(
                            tab = primaryTab,
                            viewMode = uiState.viewMode,
                            isFocused = true,
                            isSplitMode = false,
                            isBookmarked = isBookmarked(primaryTab.currentPath),
                            paneLabel = null,
                            onFocusPane = { onFocusPane(PaneTarget.PRIMARY) },
                            onNavigateUp = { onNavigateUp(primaryTab.id) },
                            onNavigateTo = { path -> onNavigateTo(primaryTab.id, path) },
                            onToggleBookmark = onToggleBookmark,
                            onSearchQueryChange = { q -> onSearchQueryChange(primaryTab.id, q) },
                            onToggleRecursiveSearch = { onToggleRecursiveSearch(primaryTab.id) },
                            onEntryClick = { entry ->
                                handleEntryClick(
                                    tab = primaryTab,
                                    entry = entry,
                                    onNavigateTo = onNavigateTo,
                                    onToggleSelection = onToggleSelection,
                                    onOpenFile = onOpenFile,
                                )
                            },
                            onEntryLongClick = { entry -> onToggleSelection(primaryTab.id, entry.path) },
                            onShowProperties = onShowProperties,
                            onSingleRename = { entry -> singleRenameTarget = entry },
                            onSingleExtractZip = { entry -> onInspectZip(File(entry.path)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (primaryTab != null) {
                            FilePane(
                                tab = primaryTab,
                                viewMode = uiState.viewMode,
                                isFocused = uiState.focusedPane == PaneTarget.PRIMARY,
                                isSplitMode = true,
                                isBookmarked = isBookmarked(primaryTab.currentPath),
                                paneLabel = "上",
                                onFocusPane = { onFocusPane(PaneTarget.PRIMARY) },
                                onNavigateUp = { onNavigateUp(primaryTab.id) },
                                onNavigateTo = { path -> onNavigateTo(primaryTab.id, path) },
                                onToggleBookmark = onToggleBookmark,
                                onSearchQueryChange = { q -> onSearchQueryChange(primaryTab.id, q) },
                                onToggleRecursiveSearch = { onToggleRecursiveSearch(primaryTab.id) },
                                onEntryClick = { entry ->
                                    handleEntryClick(
                                        tab = primaryTab,
                                        entry = entry,
                                        onNavigateTo = onNavigateTo,
                                        onToggleSelection = onToggleSelection,
                                        onOpenFile = onOpenFile,
                                    )
                                },
                                onEntryLongClick = { entry -> onToggleSelection(primaryTab.id, entry.path) },
                                onShowProperties = onShowProperties,
                                onSingleRename = { entry -> singleRenameTarget = entry },
                                onSingleExtractZip = { entry -> onInspectZip(File(entry.path)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (secondaryTab != null) {
                            FilePane(
                                tab = secondaryTab,
                                viewMode = uiState.viewMode,
                                isFocused = uiState.focusedPane == PaneTarget.SECONDARY,
                                isSplitMode = true,
                                isBookmarked = isBookmarked(secondaryTab.currentPath),
                                paneLabel = "下",
                                onFocusPane = { onFocusPane(PaneTarget.SECONDARY) },
                                onNavigateUp = { onNavigateUp(secondaryTab.id) },
                                onNavigateTo = { path -> onNavigateTo(secondaryTab.id, path) },
                                onToggleBookmark = onToggleBookmark,
                                onSearchQueryChange = { q -> onSearchQueryChange(secondaryTab.id, q) },
                                onToggleRecursiveSearch = { onToggleRecursiveSearch(secondaryTab.id) },
                                onEntryClick = { entry ->
                                    handleEntryClick(
                                        tab = secondaryTab,
                                        entry = entry,
                                        onNavigateTo = onNavigateTo,
                                        onToggleSelection = onToggleSelection,
                                        onOpenFile = onOpenFile,
                                    )
                                },
                                onEntryLongClick = { entry -> onToggleSelection(secondaryTab.id, entry.path) },
                                onShowProperties = onShowProperties,
                                onSingleRename = { entry -> singleRenameTarget = entry },
                                onSingleExtractZip = { entry -> onInspectZip(File(entry.path)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        NameInputDialog(
            title = "新增資料夾",
            label = "資料夾名稱",
            onConfirm = { name ->
                showCreateFolderDialog = false
                onCreateFolder(name)
            },
            onDismiss = { showCreateFolderDialog = false },
        )
    }

    if (showCreateFileDialog) {
        NameInputDialog(
            title = "新增空白檔案",
            label = "檔案名稱（含副檔名，例如 note.txt）",
            initialValue = "note.txt",
            onConfirm = { name ->
                showCreateFileDialog = false
                onCreateFile(name)
            },
            onDismiss = { showCreateFileDialog = false },
        )
    }

    singleRenameTarget?.let { entry ->
        NameInputDialog(
            title = "重新命名",
            label = "新名稱",
            initialValue = entry.name,
            onConfirm = { newName ->
                singleRenameTarget = null
                onSingleRename(entry.path, newName)
            },
            onDismiss = { singleRenameTarget = null },
        )
    }

    if (showBatchRenameDialog) {
        BatchRenameDialog(
            files = selectedEntries.map { File(it.path) },
            onConfirm = { cfg ->
                showBatchRenameDialog = false
                onBatchRename(selectedEntries.map { File(it.path) }, cfg)
            },
            onDismiss = { showBatchRenameDialog = false },
        )
    }

    if (showCompressZipDialog) {
        val defaultZipName = if (selectedEntries.size == 1) {
            "${File(selectedEntries.first().path).nameWithoutExtension}.zip"
        } else {
            "封存檔.zip"
        }
        NameInputDialog(
            title = "壓縮為 ZIP（${selectedEntries.size} 個項目）",
            label = "ZIP 檔名",
            initialValue = defaultZipName,
            confirmLabel = "開始壓縮",
            onConfirm = { zipName ->
                showCompressZipDialog = false
                onCompressZip(zipName)
            },
            onDismiss = { showCompressZipDialog = false },
        )
    }

    if (showDeleteDialog) {
        val totalBytes = selectedEntries.sumOf { it.sizeBytes }
        DeleteConfirmDialog(
            selectedCount = selectedEntries.size,
            totalSizeBytes = totalBytes,
            onMoveToTrash = {
                showDeleteDialog = false
                onDeleteSelected(true)
            },
            onDeletePermanently = {
                showDeleteDialog = false
                onDeleteSelected(false)
            },
            onDismiss = { showDeleteDialog = false },
        )
    }

    if (showRecycleBinSheet) {
        RecycleBinSheet(
            items = uiState.trashedItems,
            onRestore = onRestoreTrash,
            onDeletePermanently = onDeleteTrashPermanently,
            onEmptyTrash = onEmptyTrash,
            onDismiss = { showRecycleBinSheet = false },
        )
    }

    if (showBookmarksSheet) {
        BookmarksDrawerSheet(
            volumes = uiState.storageVolumes,
            bookmarks = uiState.bookmarks,
            onSelectPath = onNavigateFocusedTo,
            onRemoveBookmark = onRemoveBookmark,
            onDismiss = { showBookmarksSheet = false },
        )
    }

    uiState.zipPreview?.let { zipState ->
        ZipPreviewDialog(
            state = zipState,
            onExtractSubfolder = { onExtractZip(zipState.zipFile, true) },
            onExtractHere = { onExtractZip(zipState.zipFile, false) },
            onDismiss = onDismissZipPreview,
        )
    }

    uiState.textViewer?.let { textState ->
        TextViewerDialog(
            state = textState,
            onOpenExternal = {
                onDismissTextViewer()
                onOpenExternalFile(textState.file)
            },
            onCopied = { onPostMessage("已複製文字內容") },
            onDismiss = onDismissTextViewer,
        )
    }

    uiState.propertiesDialog?.let { props ->
        FilePropertiesDialog(
            state = props,
            onPathCopied = { onPostMessage("已複製路徑") },
            onDismiss = onDismissProperties,
        )
    }

    uiState.operationProgress?.let { progress ->
        OperationProgressDialog(
            progress = progress,
            onCancel = onCancelOperation,
        )
    }
}

private fun handleEntryClick(
    tab: BrowserTab,
    entry: FileEntry,
    onNavigateTo: (String, String) -> Unit,
    onToggleSelection: (String, String) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
) {
    if (tab.selectedPaths.isNotEmpty()) {
        onToggleSelection(tab.id, entry.path)
    } else if (entry.isDirectory) {
        onNavigateTo(tab.id, entry.path)
    } else {
        onOpenFile(entry)
    }
}
