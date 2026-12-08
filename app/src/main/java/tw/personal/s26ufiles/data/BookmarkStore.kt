package tw.personal.s26ufiles.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import tw.personal.s26ufiles.domain.FolderBookmark
import java.io.File
import java.util.UUID

class BookmarkStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAllBookmarks(): List<FolderBookmark> {
        val defaults = StorageHelper.getDefaultSamsungShortcuts()
        val custom = loadCustomBookmarks()
        return defaults + custom
    }

    fun isCustomBookmarked(path: String): Boolean {
        return loadCustomBookmarks().any { it.path == path }
    }

    fun toggleBookmark(path: String, displayName: String? = null): List<FolderBookmark> {
        val custom = loadCustomBookmarks().toMutableList()
        val existingIndex = custom.indexOfFirst { it.path == path }
        if (existingIndex >= 0) {
            custom.removeAt(existingIndex)
        } else {
            val name = displayName?.takeIf { it.isNotBlank() } ?: File(path).name.ifBlank { path }
            custom.add(
                FolderBookmark(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    path = path,
                    isDefault = false,
                ),
            )
        }
        saveCustomBookmarks(custom)
        return loadAllBookmarks()
    }

    fun removeCustomBookmark(id: String): List<FolderBookmark> {
        val updated = loadCustomBookmarks().filterNot { it.id == id }
        saveCustomBookmarks(updated)
        return loadAllBookmarks()
    }

    private fun loadCustomBookmarks(): List<FolderBookmark> {
        val raw = prefs.getString(KEY_CUSTOM_BOOKMARKS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val path = obj.optString("path")
                if (path.isBlank()) return@mapNotNull null
                FolderBookmark(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    path = path,
                    isDefault = false,
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveCustomBookmarks(bookmarks: List<FolderBookmark>) {
        val arr = JSONArray()
        for (item in bookmarks) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("path", item.path)
                },
            )
        }
        prefs.edit().putString(KEY_CUSTOM_BOOKMARKS, arr.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "s26u_files_bookmarks"
        const val KEY_CUSTOM_BOOKMARKS = "custom_bookmarks"
    }
}
