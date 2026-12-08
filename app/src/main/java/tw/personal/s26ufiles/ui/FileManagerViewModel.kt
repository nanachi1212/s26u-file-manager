package tw.personal.s26ufiles.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tw.personal.s26ufiles.data.BookmarkStore
import tw.personal.s26ufiles.data.StorageHelper
import tw.personal.s26ufiles.domain.ArchiveEngine
import tw.personal.s26ufiles.domain.BatchRenameConfig
import tw.personal.s26ufiles.domain.BatchRenameEngine
import tw.personal.s26ufiles.domain.ConflictPolicy
import tw.personal.s26ufiles.domain.FileEntry
import tw.personal.s26ufiles.domain.FileFilterAndSort
import tw.personal.s26ufiles.domain.FileOperationsEngine
import tw.personal.s26ufiles.domain.FileSortField
import tw.personal.s26ufiles.domain.FolderBookmark
import tw.personal.s26ufiles.domain.OperationProgress
import tw.personal.s26ufiles.domain.OperationSummary
import tw.personal.s26ufiles.domain.RecycleBinManager
import tw.personal.s26ufiles.domain.RenamePreviewItem
import tw.personal.s26ufiles.domain.SortOrder
import tw.personal.s26ufiles.domain.StorageVolumeInfo
import tw.personal.s26ufiles.domain.TrashedItem
import tw.personal.s26ufiles.domain.ViewMode
import tw.personal.s26ufiles.domain.ZipEntryPreview
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

enum class PaneTarget {
    PRIMARY,
    SECONDARY,
}

enum class ClipboardMode {
    COPY,
    CUT,
}

data class ClipboardState(
    val mode: ClipboardMode,
    val paths: List<String>,
)

data class BrowserTab(
    val id: String,
    val title: String,
    val currentPath: String,
    val rawEntries: List<FileEntry> = emptyList(),
    val visibleEntries: List<FileEntry> = emptyList(),
    val searchQuery: String = "",
    val recursiveSearch: Boolean = false,
    val isLoading: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),
)

data class ZipPreviewState(
    val zipFile: File,
    val entries: List<ZipEntryPreview>,
)

data class TextViewerState(
    val file: File,
    val content: String,
    val truncated: Boolean,
)

data class PropertiesDialogState(
    val entry: FileEntry,
    val computedSizeBytes: Long,
    val mimeType: String,
    val permissions: String,
)

data class FileManagerUiState(
    val hasAllFilesAccess: Boolean = false,
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String = "",
    val secondaryTabId: String = "",
    val isSplitMode: Boolean = false,
    val focusedPane: PaneTarget = PaneTarget.PRIMARY,
    val viewMode: ViewMode = ViewMode.LIST,
    val sortField: FileSortField = FileSortField.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val showHidden: Boolean = false,
    val clipboard: ClipboardState? = null,
    val operationProgress: OperationProgress? = null,
    val trashedItems: List<TrashedItem> = emptyList(),
    val bookmarks: List<FolderBookmark> = emptyList(),
    val storageVolumes: List<StorageVolumeInfo> = emptyList(),
    val zipPreview: ZipPreviewState? = null,
    val textViewer: TextViewerState? = null,
    val propertiesDialog: PropertiesDialogState? = null,
    val snackbarMessage: String? = null,
) {
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    val secondaryTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == secondaryTabId }
            ?: tabs.firstOrNull { it.id != activeTabId }
            ?: activeTab

    val focusedTab: BrowserTab?
        get() = if (isSplitMode && focusedPane == PaneTarget.SECONDARY) secondaryTab else activeTab
}

class FileManagerViewModel(application: Application) : AndroidViewModel(application) {
    private val bookmarkStore = BookmarkStore(application)
    private val recycleBinManager by lazy { RecycleBinManager(StorageHelper.getTrashDir()) }

    private val _uiState = MutableStateFlow(FileManagerUiState())
    val uiState: StateFlow<FileManagerUiState> = _uiState.asStateFlow()

    private val operationCancelled = AtomicBoolean(false)
    private var activeOperationJob: Job? = null
    private val searchJobs = mutableMapOf<String, Job>()

    init {
        initializeTabsAndEnvironment()
    }

    private fun initializeTabsAndEnvironment() {
        val rootPath = StorageHelper.getPrimaryStoragePath()
        val downloadPath = "$rootPath/Download"
        val tab1 = BrowserTab(
            id = UUID.randomUUID().toString(),
            title = formatFolderTitle(rootPath),
            currentPath = rootPath,
        )
        val secondPath = if (File(downloadPath).exists()) downloadPath else rootPath
        val tab2 = BrowserTab(
            id = UUID.randomUUID().toString(),
            title = formatFolderTitle(secondPath),
            currentPath = secondPath,
        )
        _uiState.update {
            it.copy(
                tabs = listOf(tab1, tab2),
                activeTabId = tab1.id,
                secondaryTabId = tab2.id,
            )
        }
        refreshEnvironmentAndVisibleTabs()
    }

    fun refreshEnvironmentAndVisibleTabs() {
        val ctx = getApplication<Application>()
        val hasPermission = StorageHelper.hasAllFilesAccess()
        val volumes = StorageHelper.discoverStorageVolumes(ctx)
        val bookmarks = bookmarkStore.loadAllBookmarks()
        val trashed = if (hasPermission) recycleBinManager.listTrashedItems() else emptyList()

        _uiState.update {
            it.copy(
                hasAllFilesAccess = hasPermission,
                storageVolumes = volumes,
                bookmarks = bookmarks,
                trashedItems = trashed,
            )
        }

        if (hasPermission) {
            refreshVisibleTabs()
        }
    }

    fun refreshVisibleTabs() {
        val state = _uiState.value
        state.activeTab?.let { loadTabDirectory(it.id, it.currentPath) }
        if (state.isSplitMode) {
            state.secondaryTab?.takeIf { it.id != state.activeTabId }?.let {
                loadTabDirectory(it.id, it.currentPath)
            }
        }
    }

    fun focusPane(pane: PaneTarget) {
        _uiState.update { it.copy(focusedPane = pane) }
    }

    fun toggleSplitMode() {
        val current = _uiState.value
        val nextSplit = !current.isSplitMode
        if (!nextSplit) {
            _uiState.update { it.copy(isSplitMode = false, focusedPane = PaneTarget.PRIMARY) }
            return
        }

        val tabs = current.tabs.toMutableList()
        var secondaryId = current.secondaryTabId
        if (tabs.size < 2 || secondaryId == current.activeTabId || tabs.none { it.id == secondaryId }) {
            val existingOther = tabs.firstOrNull { it.id != current.activeTabId }
            if (existingOther != null) {
                secondaryId = existingOther.id
            } else {
                val root = StorageHelper.getPrimaryStoragePath()
                val dl = "$root/Download"
                val initialPath = if (File(dl).exists()) dl else root
                val newTab = BrowserTab(
                    id = UUID.randomUUID().toString(),
                    title = formatFolderTitle(initialPath),
                    currentPath = initialPath,
                )
                tabs.add(newTab)
                secondaryId = newTab.id
            }
        }

        _uiState.update {
            it.copy(
                tabs = tabs,
                secondaryTabId = secondaryId,
                isSplitMode = true,
            )
        }
        loadTabDirectory(secondaryId, _uiState.value.tabs.first { it.id == secondaryId }.currentPath)
    }

    fun selectTab(tabId: String) {
        val state = _uiState.value
        if (state.tabs.none { it.id == tabId }) return
        if (state.isSplitMode && state.focusedPane == PaneTarget.SECONDARY) {
            _uiState.update { it.copy(secondaryTabId = tabId) }
        } else {
            _uiState.update { it.copy(activeTabId = tabId) }
        }
        val tab = _uiState.value.tabs.first { it.id == tabId }
        loadTabDirectory(tabId, tab.currentPath)
    }

    fun addNewTab(path: String = StorageHelper.getPrimaryStoragePath()) {
        val newTab = BrowserTab(
            id = UUID.randomUUID().toString(),
            title = formatFolderTitle(path),
            currentPath = path,
        )
        _uiState.update { state ->
            val updatedTabs = state.tabs + newTab
            if (state.isSplitMode && state.focusedPane == PaneTarget.SECONDARY) {
                state.copy(tabs = updatedTabs, secondaryTabId = newTab.id)
            } else {
                state.copy(tabs = updatedTabs, activeTabId = newTab.id)
            }
        }
        loadTabDirectory(newTab.id, path)
    }

    fun closeTab(tabId: String) {
        val state = _uiState.value
        if (state.tabs.size <= 1) return
        val remaining = state.tabs.filterNot { it.id == tabId }
        val newActive = if (state.activeTabId == tabId) remaining.first().id else state.activeTabId
        val newSecondary = if (state.secondaryTabId == tabId) {
            remaining.firstOrNull { it.id != newActive }?.id ?: remaining.first().id
        } else {
            state.secondaryTabId
        }
        val keepSplit = state.isSplitMode && remaining.size >= 2
        _uiState.update {
            it.copy(
                tabs = remaining,
                activeTabId = newActive,
                secondaryTabId = newSecondary,
                isSplitMode = keepSplit,
                focusedPane = if (!keepSplit) PaneTarget.PRIMARY else it.focusedPane,
            )
        }
        refreshVisibleTabs()
    }

    fun navigateTo(tabId: String, path: String) {
        val target = File(path)
        if (!target.exists() || !target.isDirectory) {
            postMessage("無法開啟資料夾：$path")
            return
        }
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            currentPath = target.absolutePath,
                            title = formatFolderTitle(target.absolutePath),
                            searchQuery = "",
                            recursiveSearch = false,
                            selectedPaths = emptySet(),
                        )
                    } else {
                        tab
                    }
                },
            )
        }
        loadTabDirectory(tabId, target.absolutePath)
    }

    fun navigateFocusedTo(path: String) {
        val tab = _uiState.value.focusedTab ?: return
        navigateTo(tab.id, path)
    }

    fun navigateUp(tabId: String): Boolean {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return false
        if (tab.selectedPaths.isNotEmpty()) {
            clearSelection(tabId)
            return true
        }
        if (tab.searchQuery.isNotEmpty()) {
            updateSearchQuery(tabId, "")
            return true
        }
        val current = File(tab.currentPath)
        val rootPaths = _uiState.value.storageVolumes.map { it.path }.toSet() +
            StorageHelper.getPrimaryStoragePath()
        if (current.absolutePath in rootPaths) {
            return false
        }
        val parent = current.parentFile ?: return false
        if (!parent.canRead()) return false
        navigateTo(tabId, parent.absolutePath)
        return true
    }

    fun handleBackPress(): Boolean {
        val tab = _uiState.value.focusedTab ?: return false
        return navigateUp(tab.id)
    }

    fun toggleViewMode() {
        _uiState.update {
            it.copy(viewMode = if (it.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
        }
    }

    fun setSort(field: FileSortField, order: SortOrder) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.map { tab ->
                tab.copy(
                    visibleEntries = applyFilterAndSort(
                        entries = tab.rawEntries,
                        query = if (tab.recursiveSearch) "" else tab.searchQuery,
                        showHidden = state.showHidden,
                        sortField = field,
                        sortOrder = order,
                    ),
                )
            }
            state.copy(sortField = field, sortOrder = order, tabs = updatedTabs)
        }
    }

    fun toggleShowHidden() {
        _uiState.update { state ->
            val nextHidden = !state.showHidden
            val updatedTabs = state.tabs.map { tab ->
                tab.copy(
                    visibleEntries = applyFilterAndSort(
                        entries = tab.rawEntries,
                        query = if (tab.recursiveSearch) "" else tab.searchQuery,
                        showHidden = nextHidden,
                        sortField = state.sortField,
                        sortOrder = state.sortOrder,
                    ),
                )
            }
            state.copy(showHidden = nextHidden, tabs = updatedTabs)
        }
    }

    fun updateSearchQuery(tabId: String, query: String) {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id != tabId) t
                    else if (!t.recursiveSearch) {
                        t.copy(
                            searchQuery = query,
                            visibleEntries = applyFilterAndSort(
                                entries = t.rawEntries,
                                query = query,
                                showHidden = state.showHidden,
                                sortField = state.sortField,
                                sortOrder = state.sortOrder,
                            ),
                        )
                    } else {
                        t.copy(searchQuery = query)
                    }
                },
            )
        }
        if (tab.recursiveSearch) {
            triggerRecursiveSearch(tabId, tab.currentPath, query)
        }
    }

    fun toggleRecursiveSearch(tabId: String) {
        val currentTab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        val nextRecursive = !currentTab.recursiveSearch
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(recursiveSearch = nextRecursive) else t
                },
            )
        }
        if (nextRecursive && currentTab.searchQuery.isNotBlank()) {
            triggerRecursiveSearch(tabId, currentTab.currentPath, currentTab.searchQuery)
        } else {
            loadTabDirectory(tabId, currentTab.currentPath)
        }
    }

    private fun triggerRecursiveSearch(tabId: String, rootPath: String, query: String) {
        searchJobs[tabId]?.cancel()
        if (query.isBlank()) {
            loadTabDirectory(tabId, rootPath)
            return
        }
        searchJobs[tabId] = viewModelScope.launch {
            updateTabLoading(tabId, true)
            val state = _uiState.value
            val results = withContext(Dispatchers.IO) {
                FileOperationsEngine.searchRecursive(
                    rootDir = File(rootPath),
                    query = query,
                    includeHidden = state.showHidden,
                    maxResults = 500,
                )
            }
            val sorted = applyFilterAndSort(
                entries = results,
                query = "",
                showHidden = state.showHidden,
                sortField = state.sortField,
                sortOrder = state.sortOrder,
            )
            _uiState.update { latest ->
                latest.copy(
                    tabs = latest.tabs.map { t ->
                        if (t.id == tabId) {
                            t.copy(rawEntries = results, visibleEntries = sorted, isLoading = false)
                        } else {
                            t
                        }
                    },
                )
            }
        }
    }

    private fun loadTabDirectory(tabId: String, path: String) {
        searchJobs[tabId]?.cancel()
        viewModelScope.launch {
            updateTabLoading(tabId, true)
            val raw = withContext(Dispatchers.IO) {
                FileOperationsEngine.listDirectory(File(path))
            }
            _uiState.update { state ->
                state.copy(
                    tabs = state.tabs.map { tab ->
                        if (tab.id != tabId) return@map tab
                        val visible = applyFilterAndSort(
                            entries = raw,
                            query = tab.searchQuery,
                            showHidden = state.showHidden,
                            sortField = state.sortField,
                            sortOrder = state.sortOrder,
                        )
                        val validPaths = raw.map { it.path }.toSet()
                        tab.copy(
                            rawEntries = raw,
                            visibleEntries = visible,
                            selectedPaths = tab.selectedPaths.intersect(validPaths),
                            isLoading = false,
                        )
                    },
                )
            }
        }
    }

    private fun updateTabLoading(tabId: String, loading: Boolean) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t -> if (t.id == tabId) t.copy(isLoading = loading) else t },
            )
        }
    }

    fun toggleSelection(tabId: String, path: String) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id != tabId) tab
                    else {
                        val next = if (path in tab.selectedPaths) {
                            tab.selectedPaths - path
                        } else {
                            tab.selectedPaths + path
                        }
                        tab.copy(selectedPaths = next)
                    }
                },
            )
        }
    }

    fun selectAll(tabId: String) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(selectedPaths = tab.visibleEntries.map { it.path }.toSet())
                    } else {
                        tab
                    }
                },
            )
        }
    }

    fun invertSelection(tabId: String) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        val visible = tab.visibleEntries.map { it.path }.toSet()
                        tab.copy(selectedPaths = visible - tab.selectedPaths)
                    } else {
                        tab
                    }
                },
            )
        }
    }

    fun clearSelection(tabId: String) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) tab.copy(selectedPaths = emptySet()) else tab
                },
            )
        }
    }

    fun setClipboard(mode: ClipboardMode) {
        val tab = _uiState.value.focusedTab ?: return
        if (tab.selectedPaths.isEmpty()) return
        val count = tab.selectedPaths.size
        _uiState.update {
            it.copy(
                clipboard = ClipboardState(mode = mode, paths = tab.selectedPaths.toList()),
            )
        }
        clearSelection(tab.id)
        val label = if (mode == ClipboardMode.COPY) "已複製 $count 個項目，請至目標資料夾貼上"
        else "已剪下 $count 個項目，請至目標資料夾貼上"
        postMessage(label)
    }

    fun pasteClipboard(conflictPolicy: ConflictPolicy = ConflictPolicy.RENAME_AUTO) {
        val state = _uiState.value
        val clip = state.clipboard ?: return
        val destTab = state.focusedTab ?: return
        runCopyOrMove(
            sources = clip.paths.map { File(it) },
            targetDir = File(destTab.currentPath),
            isMove = clip.mode == ClipboardMode.CUT,
            conflictPolicy = conflictPolicy,
            clearClipboardOnSuccess = clip.mode == ClipboardMode.CUT,
        )
    }

    fun transferSelectionToOtherPane(
        isMove: Boolean,
        conflictPolicy: ConflictPolicy = ConflictPolicy.RENAME_AUTO,
    ) {
        val state = _uiState.value
        if (!state.isSplitMode) return
        val srcTab = state.focusedTab ?: return
        val destTab = if (state.focusedPane == PaneTarget.PRIMARY) state.secondaryTab else state.activeTab
        if (destTab == null || srcTab.selectedPaths.isEmpty()) return

        val sources = srcTab.selectedPaths.map { File(it) }
        clearSelection(srcTab.id)
        runCopyOrMove(
            sources = sources,
            targetDir = File(destTab.currentPath),
            isMove = isMove,
            conflictPolicy = conflictPolicy,
            clearClipboardOnSuccess = false,
        )
    }

    private fun runCopyOrMove(
        sources: List<File>,
        targetDir: File,
        isMove: Boolean,
        conflictPolicy: ConflictPolicy,
        clearClipboardOnSuccess: Boolean,
    ) {
        if (activeOperationJob?.isActive == true) return
        operationCancelled.set(false)

        activeOperationJob = viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                FileOperationsEngine.copyOrMove(
                    sources = sources,
                    targetDir = targetDir,
                    isMove = isMove,
                    conflictPolicy = conflictPolicy,
                    isCancelled = { operationCancelled.get() },
                    onProgress = { progress ->
                        _uiState.update { it.copy(operationProgress = progress) }
                    },
                )
            }
            if (clearClipboardOnSuccess && summary.failed == 0) {
                _uiState.update { it.copy(clipboard = null) }
            }
            _uiState.update { it.copy(operationProgress = null) }
            notifyMediaScan(sources.map { it.absolutePath } + targetDir.absolutePath)
            refreshVisibleTabs()
            postSummaryMessage(if (isMove) "搬移" else "複製", summary)
        }
    }

    fun cancelCurrentOperation() {
        operationCancelled.set(true)
    }

    fun createFolder(name: String) {
        val tab = _uiState.value.focusedTab ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileOperationsEngine.createFolder(File(tab.currentPath), name)
            }
            res.onSuccess {
                refreshVisibleTabs()
                postMessage("已建立資料夾：${it.name}")
            }.onFailure {
                postMessage(it.message ?: "建立資料夾失敗")
            }
        }
    }

    fun createEmptyFile(name: String) {
        val tab = _uiState.value.focusedTab ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileOperationsEngine.createEmptyFile(File(tab.currentPath), name)
            }
            res.onSuccess {
                refreshVisibleTabs()
                postMessage("已建立檔案：${it.name}")
            }.onFailure {
                postMessage(it.message ?: "建立檔案失敗")
            }
        }
    }

    fun renameSingle(path: String, newName: String) {
        val tab = _uiState.value.focusedTab
        viewModelScope.launch {
            val source = File(path)
            val res = withContext(Dispatchers.IO) {
                FileOperationsEngine.renameSingle(source, newName)
            }
            res.onSuccess { renamed ->
                tab?.let { clearSelection(it.id) }
                notifyMediaScan(listOf(source.absolutePath, renamed.absolutePath))
                refreshVisibleTabs()
                postMessage("已重新命名為：${renamed.name}")
            }.onFailure {
                postMessage(it.message ?: "重新命名失敗")
            }
        }
    }

    fun previewBatchRename(files: List<File>, config: BatchRenameConfig): List<RenamePreviewItem> =
        BatchRenameEngine.preview(files, config)

    fun executeBatchRename(files: List<File>, config: BatchRenameConfig) {
        val tab = _uiState.value.focusedTab
        viewModelScope.launch {
            val preview = BatchRenameEngine.preview(files, config)
            val summary = withContext(Dispatchers.IO) {
                BatchRenameEngine.execute(preview)
            }
            tab?.let { clearSelection(it.id) }
            val scanPaths = preview.flatMap {
                listOf(it.source.absolutePath, File(it.source.parentFile, it.newName).absolutePath)
            }
            notifyMediaScan(scanPaths)
            refreshVisibleTabs()
            postSummaryMessage("批次改名", summary)
        }
    }

    fun deleteSelected(moveToTrash: Boolean) {
        val tab = _uiState.value.focusedTab ?: return
        val targets = tab.selectedPaths.map { File(it) }
        if (targets.isEmpty()) return
        clearSelection(tab.id)

        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                if (moveToTrash) {
                    recycleBinManager.moveToTrash(targets)
                } else {
                    FileOperationsEngine.deletePermanently(targets)
                }
            }
            val trashed = withContext(Dispatchers.IO) { recycleBinManager.listTrashedItems() }
            _uiState.update { it.copy(trashedItems = trashed) }
            notifyMediaScan(targets.map { it.absolutePath })
            refreshVisibleTabs()
            postSummaryMessage(if (moveToTrash) "移至回收桶" else "永久刪除", summary)
        }
    }

    fun refreshTrash() {
        viewModelScope.launch {
            val trashed = withContext(Dispatchers.IO) { recycleBinManager.listTrashedItems() }
            _uiState.update { it.copy(trashedItems = trashed) }
        }
    }

    fun restoreFromTrash(id: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { recycleBinManager.restoreItem(id) }
            val trashed = withContext(Dispatchers.IO) { recycleBinManager.listTrashedItems() }
            _uiState.update { it.copy(trashedItems = trashed) }
            res.onSuccess { restored ->
                notifyMediaScan(listOf(restored.absolutePath))
                refreshVisibleTabs()
                postMessage("已還原：${restored.name}")
            }.onFailure {
                postMessage(it.message ?: "還原失敗")
            }
        }
    }

    fun deleteFromTrashPermanently(id: String) {
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) { recycleBinManager.deletePermanently(id) }
            val trashed = withContext(Dispatchers.IO) { recycleBinManager.listTrashedItems() }
            _uiState.update { it.copy(trashedItems = trashed) }
            postMessage(if (deleted) "已永久刪除" else "刪除失敗")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { recycleBinManager.emptyTrash() }
            val trashed = withContext(Dispatchers.IO) { recycleBinManager.listTrashedItems() }
            _uiState.update { it.copy(trashedItems = trashed) }
            postMessage("已清空回收桶（共刪除 $count 個項目）")
        }
    }

    fun compressSelectionToZip(zipNameInput: String) {
        val tab = _uiState.value.focusedTab ?: return
        val sources = tab.selectedPaths.map { File(it) }
        if (sources.isEmpty()) return

        val cleanName = zipNameInput.trim().let { raw ->
            val base = if (raw.isBlank()) "封存檔" else raw
            if (base.lowercase().endsWith(".zip")) base else "$base.zip"
        }
        if (!FileOperationsEngine.isValidFileName(cleanName)) {
            postMessage("壓縮檔名稱無效")
            return
        }

        val outputZip = FileOperationsEngine.resolveAvailableTarget(File(tab.currentPath), cleanName)
        clearSelection(tab.id)
        if (activeOperationJob?.isActive == true) return
        operationCancelled.set(false)

        activeOperationJob = viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                ArchiveEngine.compressToZip(
                    sources = sources,
                    outputZip = outputZip,
                    isCancelled = { operationCancelled.get() },
                    onProgress = { progress ->
                        _uiState.update { it.copy(operationProgress = progress) }
                    },
                )
            }
            _uiState.update { it.copy(operationProgress = null) }
            notifyMediaScan(listOf(outputZip.absolutePath))
            refreshVisibleTabs()
            postSummaryMessage("壓縮 ZIP", summary)
        }
    }

    fun inspectZip(file: File) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { ArchiveEngine.listZipEntries(file) }
            res.onSuccess { entries ->
                _uiState.update { it.copy(zipPreview = ZipPreviewState(file, entries)) }
            }.onFailure {
                postMessage("無法讀取 ZIP：${it.message ?: "格式錯誤"}")
            }
        }
    }

    fun dismissZipPreview() {
        _uiState.update { it.copy(zipPreview = null) }
    }

    fun extractZip(zipFile: File, intoSubfolder: Boolean) {
        val parentDir = zipFile.parentFile ?: return
        val targetDir = if (intoSubfolder) {
            FileOperationsEngine.resolveAvailableTarget(parentDir, zipFile.nameWithoutExtension)
        } else {
            parentDir
        }
        dismissZipPreview()
        if (activeOperationJob?.isActive == true) return
        operationCancelled.set(false)

        activeOperationJob = viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                ArchiveEngine.extractZip(
                    zipFile = zipFile,
                    targetDir = targetDir,
                    conflictPolicy = ConflictPolicy.RENAME_AUTO,
                    isCancelled = { operationCancelled.get() },
                    onProgress = { progress ->
                        _uiState.update { it.copy(operationProgress = progress) }
                    },
                )
            }
            _uiState.update { it.copy(operationProgress = null) }
            notifyMediaScan(listOf(targetDir.absolutePath))
            refreshVisibleTabs()
            postSummaryMessage("解壓縮", summary)
        }
    }

    fun openTextViewer(file: File) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val maxBytes = 512 * 1024
                    val bytes = file.inputStream().use { input ->
                        val buffer = ByteArray(maxBytes + 1)
                        val read = input.read(buffer)
                        if (read <= 0) ByteArray(0) else buffer.copyOf(read)
                    }
                    val truncated = bytes.size > maxBytes
                    val displayBytes = if (truncated) bytes.copyOf(maxBytes) else bytes
                    TextViewerState(
                        file = file,
                        content = String(displayBytes, Charsets.UTF_8),
                        truncated = truncated,
                    )
                } catch (t: Throwable) {
                    null
                }
            }
            if (result != null) {
                _uiState.update { it.copy(textViewer = result) }
            } else {
                postMessage("無法讀取文字內容")
            }
        }
    }

    fun dismissTextViewer() {
        _uiState.update { it.copy(textViewer = null) }
    }

    fun showProperties(entry: FileEntry) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val file = File(entry.path)
            val computedSize = withContext(Dispatchers.IO) {
                if (entry.isDirectory) FileOperationsEngine.computeTotalBytes(file) else entry.sizeBytes
            }
            val perms = buildString {
                append(if (file.canRead()) 'r' else '-')
                append(if (file.canWrite()) 'w' else '-')
                append(if (file.canExecute()) 'x' else '-')
            }
            val mime = if (entry.isDirectory) "資料夾" else StorageHelper.getMimeType(file)
            _uiState.update {
                it.copy(
                    propertiesDialog = PropertiesDialogState(
                        entry = entry,
                        computedSizeBytes = computedSize,
                        mimeType = mime,
                        permissions = perms,
                    ),
                )
            }
        }
        // Keep ctx reference clean if unused otherwise
        ctx.packageName
    }

    fun dismissProperties() {
        _uiState.update { it.copy(propertiesDialog = null) }
    }

    fun toggleBookmark(path: String) {
        val updated = bookmarkStore.toggleBookmark(path)
        val pinned = bookmarkStore.isCustomBookmarked(path)
        _uiState.update { it.copy(bookmarks = updated) }
        postMessage(if (pinned) "已釘選書籤" else "已移除書籤")
    }

    fun removeCustomBookmark(id: String) {
        val updated = bookmarkStore.removeCustomBookmark(id)
        _uiState.update { it.copy(bookmarks = updated) }
    }

    fun isCustomBookmarked(path: String): Boolean = bookmarkStore.isCustomBookmarked(path)

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun postMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    private fun postSummaryMessage(actionName: String, summary: OperationSummary) {
        val msg = buildString {
            append("${actionName}完成：成功 ${summary.succeeded} 個")
            if (summary.skipped > 0) append("、略過 ${summary.skipped} 個")
            if (summary.failed > 0) append("、失敗 ${summary.failed} 個")
            summary.errors.firstOrNull()?.let { firstErr ->
                append("（$firstErr）")
            }
        }
        postMessage(msg)
    }

    private fun notifyMediaScan(paths: List<String>) {
        StorageHelper.scanMediaPaths(getApplication(), paths)
    }

    private fun applyFilterAndSort(
        entries: List<FileEntry>,
        query: String,
        showHidden: Boolean,
        sortField: FileSortField,
        sortOrder: SortOrder,
    ): List<FileEntry> {
        return FileFilterAndSort.filterAndSort(
            entries = entries,
            query = query,
            showHidden = showHidden,
            sortField = sortField,
            sortOrder = sortOrder,
        )
    }

    private fun formatFolderTitle(path: String): String {
        val primary = StorageHelper.getPrimaryStoragePath()
        return if (path == primary) "內部儲存" else File(path).name.ifBlank { path }
    }
}
