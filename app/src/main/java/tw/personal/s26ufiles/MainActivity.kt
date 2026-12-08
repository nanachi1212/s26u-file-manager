package tw.personal.s26ufiles

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tw.personal.s26ufiles.data.StorageHelper
import tw.personal.s26ufiles.domain.FileEntry
import tw.personal.s26ufiles.ui.FileManagerViewModel
import tw.personal.s26ufiles.ui.MainScreen
import tw.personal.s26ufiles.ui.theme.S26UFilesTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: FileManagerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            S26UFilesTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                BackHandler(
                    enabled = uiState.hasAllFilesAccess && (
                        (uiState.focusedTab?.selectedPaths?.isNotEmpty() == true) ||
                            (uiState.focusedTab?.searchQuery?.isNotEmpty() == true) ||
                            canNavigateUp(uiState)
                        ),
                ) {
                    viewModel.handleBackPress()
                }

                MainScreen(
                    uiState = uiState,
                    onRequestStoragePermission = ::openAllFilesPermissionSettings,
                    onSelectTab = viewModel::selectTab,
                    onAddTab = { viewModel.addNewTab() },
                    onCloseTab = viewModel::closeTab,
                    onToggleSplitMode = viewModel::toggleSplitMode,
                    onFocusPane = viewModel::focusPane,
                    onToggleViewMode = viewModel::toggleViewMode,
                    onSetSort = viewModel::setSort,
                    onToggleShowHidden = viewModel::toggleShowHidden,
                    onRefresh = viewModel::refreshVisibleTabs,
                    onNavigateUp = { tabId -> viewModel.navigateUp(tabId) },
                    onNavigateTo = viewModel::navigateTo,
                    onNavigateFocusedTo = viewModel::navigateFocusedTo,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onRemoveBookmark = viewModel::removeCustomBookmark,
                    isBookmarked = viewModel::isCustomBookmarked,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onToggleRecursiveSearch = viewModel::toggleRecursiveSearch,
                    onOpenFile = ::handleOpenEntry,
                    onOpenExternalFile = ::openExternalFile,
                    onToggleSelection = viewModel::toggleSelection,
                    onSelectAll = viewModel::selectAll,
                    onInvertSelection = viewModel::invertSelection,
                    onClearSelection = viewModel::clearSelection,
                    onCreateFolder = viewModel::createFolder,
                    onCreateFile = viewModel::createEmptyFile,
                    onCopyToClipboard = { viewModel.setClipboard(tw.personal.s26ufiles.ui.ClipboardMode.COPY) },
                    onCutToClipboard = { viewModel.setClipboard(tw.personal.s26ufiles.ui.ClipboardMode.CUT) },
                    onPasteClipboard = { viewModel.pasteClipboard() },
                    onCopyToOtherPane = { viewModel.transferSelectionToOtherPane(isMove = false) },
                    onMoveToOtherPane = { viewModel.transferSelectionToOtherPane(isMove = true) },
                    onSingleRename = viewModel::renameSingle,
                    onBatchRename = viewModel::executeBatchRename,
                    onCompressZip = viewModel::compressSelectionToZip,
                    onDeleteSelected = viewModel::deleteSelected,
                    onShareSelected = ::shareFiles,
                    onInspectZip = viewModel::inspectZip,
                    onDismissZipPreview = viewModel::dismissZipPreview,
                    onExtractZip = viewModel::extractZip,
                    onDismissTextViewer = viewModel::dismissTextViewer,
                    onShowProperties = viewModel::showProperties,
                    onDismissProperties = viewModel::dismissProperties,
                    onRefreshTrash = viewModel::refreshTrash,
                    onRestoreTrash = viewModel::restoreFromTrash,
                    onDeleteTrashPermanently = viewModel::deleteFromTrashPermanently,
                    onEmptyTrash = viewModel::emptyTrash,
                    onCancelOperation = viewModel::cancelCurrentOperation,
                    onPostMessage = viewModel::postMessage,
                    onClearSnackbar = viewModel::clearSnackbar,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshEnvironmentAndVisibleTabs()
    }

    private fun canNavigateUp(uiState: tw.personal.s26ufiles.ui.FileManagerUiState): Boolean {
        val currentPath = uiState.focusedTab?.currentPath ?: return false
        val rootPaths = uiState.storageVolumes.map { it.path }.toSet() +
            StorageHelper.getPrimaryStoragePath()
        return currentPath !in rootPaths
    }

    private fun handleOpenEntry(entry: FileEntry) {
        val file = File(entry.path)
        if (!file.exists()) {
            viewModel.postMessage("找不到檔案")
            return
        }
        when {
            entry.extension == "zip" -> viewModel.inspectZip(file)
            StorageHelper.isTextLikeFile(file) -> viewModel.openTextViewer(file)
            else -> openExternalFile(file)
        }
    }

    private fun openExternalFile(file: File) {
        try {
            val intent = StorageHelper.buildOpenFileIntent(this, file)
            startActivity(Intent.createChooser(intent, "選擇開啟方式"))
        } catch (_: Throwable) {
            Toast.makeText(this, "找不到可開啟此檔案類型的應用程式", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareFiles(files: List<File>) {
        val intent = StorageHelper.buildShareFilesIntent(this, files)
        if (intent == null) {
            viewModel.postMessage("目前僅支援分享檔案（請勿僅選取資料夾）")
            return
        }
        try {
            startActivity(Intent.createChooser(intent, "分享檔案"))
        } catch (_: Throwable) {
            Toast.makeText(this, "無法開啟分享選單", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAllFilesPermissionSettings() {
        val specificIntent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        try {
            startActivity(specificIntent)
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (_: Throwable) {
                Toast.makeText(this, "請至系統設定開啟所有檔案存取權", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
