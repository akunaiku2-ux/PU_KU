package com.example.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.designsystem.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "rama_settings")

@Immutable
data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val reduceMotion: Boolean = false,
    val myDepartmentFilter: String = "",
    val myDepartmentLabel: String = "",
    val maxPdfCacheMb: Int = 150
)

@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val MY_DEPT_FILTER = stringPreferencesKey("my_dept_filter")
        val MY_DEPT_LABEL = stringPreferencesKey("my_dept_label")
        val MAX_PDF_CACHE_MB = intPreferencesKey("max_pdf_cache_mb")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val mode = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.SYSTEM
        UserSettings(
            themeMode = mode,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            myDepartmentFilter = prefs[Keys.MY_DEPT_FILTER].orEmpty(),
            myDepartmentLabel = prefs[Keys.MY_DEPT_LABEL].orEmpty(),
            maxPdfCacheMb = (prefs[Keys.MAX_PDF_CACHE_MB] ?: 150).coerceIn(50, 1000)
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setReduceMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCE_MOTION] = enabled }
    }

    suspend fun setMyDepartment(filterValue: String, label: String) {
        context.dataStore.edit {
            it[Keys.MY_DEPT_FILTER] = filterValue
            it[Keys.MY_DEPT_LABEL] = label
        }
    }

    suspend fun setMaxPdfCacheMb(limitMb: Int) {
        context.dataStore.edit { it[Keys.MAX_PDF_CACHE_MB] = limitMb.coerceIn(50, 1000) }
    }
}

/**
 * Pure LRU cache eviction helper for temporary PDF cache files without ever deleting pinned offline PDFs or bookmarks.
 */
object PdfCacheEviction {
    fun evictToLimit(cacheDir: File, maxBytes: Long): Int {
        if (!cacheDir.exists()) return 0
        val files = cacheDir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() } ?: return 0
        var total = files.sumOf { it.length() }
        var removed = 0
        for (file in files) {
            if (total <= maxBytes) break
            val len = file.length()
            if (file.delete()) {
                total -= len
                removed++
            }
        }
        return removed
    }

    fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}

@Singleton
class PdfStorageManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val offlineDir: File
        get() = File(context.filesDir, "pdfs").apply { mkdirs() }

    val tempCacheDir: File
        get() = File(context.cacheDir, "pdf_cache").apply { mkdirs() }

    fun offlineFileFor(eprintId: Int, docId: Int, filename: String): File {
        val safeName = filename.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(offlineDir, "${eprintId}_${docId}_$safeName")
    }

    fun tempCacheFileFor(eprintId: Int, docId: Int, filename: String): File {
        val safeName = filename.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(tempCacheDir, "${eprintId}_${docId}_$safeName")
    }

    suspend fun enforceCacheLimit(maxMb: Int) = withContext(Dispatchers.IO) {
        PdfCacheEviction.evictToLimit(tempCacheDir, maxMb.toLong() * 1024L * 1024L)
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        val freed = PdfCacheEviction.directorySizeBytes(tempCacheDir)
        tempCacheDir.listFiles()?.forEach { it.deleteRecursively() }
        freed
    }

    suspend fun getTempCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        PdfCacheEviction.directorySizeBytes(tempCacheDir)
    }

    suspend fun getOfflineVaultSizeBytes(): Long = withContext(Dispatchers.IO) {
        PdfCacheEviction.directorySizeBytes(offlineDir)
    }
}
