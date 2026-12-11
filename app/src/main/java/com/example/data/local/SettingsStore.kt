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
import java.io.RandomAccessFile
import java.nio.channels.OverlappingFileLockException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "rama_settings")

private const val ACTIVE_DOWNLOAD_PART_WINDOW_MS = 5 * 60 * 1000L

private fun File.isActiveDownloadPart(now: Long = System.currentTimeMillis()): Boolean {
    if (!name.endsWith(".part", ignoreCase = true)) return false
    if (now - lastModified() < ACTIVE_DOWNLOAD_PART_WINDOW_MS) return true

    // Long downloads can outlive the freshness window. The downloader holds an exclusive file lock;
    // check it before treating an older .part as stale so cache maintenance cannot unlink live data.
    return try {
        RandomAccessFile(this, "rw").use { file ->
            val lock = try {
                file.channel.tryLock()
            } catch (_: OverlappingFileLockException) {
                null
            }
            if (lock == null) {
                true
            } else {
                lock.release()
                false
            }
        }
    } catch (_: Exception) {
        true
    }
}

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
    /**
     * Evicts least-recently-used cache files until the limit is met. [preserve] and active download
     * temp files are excluded so the reader/current download is not broken by cache maintenance.
     */
    fun evictToLimit(cacheDir: File, maxBytes: Long, preserve: File? = null): Int {
        if (!cacheDir.exists()) return 0
        val files = cacheDir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() } ?: return 0
        val preservedPath = preserve?.absolutePath
        var total = files.sumOf { it.length() }
        var removed = 0
        val now = System.currentTimeMillis()
        for (file in files) {
            if (total <= maxBytes) break
            if (file.absolutePath == preservedPath || file.isActiveDownloadPart(now)) continue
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
        get() = File(context.cacheDir, "pdf_cache").apply {
            mkdirs()
            val now = System.currentTimeMillis()
            listFiles()?.filter { it.isFile && it.name.endsWith(".part", ignoreCase = true) }
                ?.filterNot { it.isActiveDownloadPart(now) }
                ?.forEach { it.delete() }
        }

    fun offlineFileFor(eprintId: Int, docId: Int, filename: String): File {
        val safeName = filename.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(offlineDir, "${eprintId}_${docId}_$safeName")
    }

    fun tempCacheFileFor(eprintId: Int, docId: Int, filename: String): File {
        val safeName = filename.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(tempCacheDir, "${eprintId}_${docId}_$safeName")
    }

    suspend fun enforceCacheLimit(maxMb: Int, preserve: File? = null) = withContext(Dispatchers.IO) {
        PdfCacheEviction.evictToLimit(
            cacheDir = tempCacheDir,
            maxBytes = maxMb.toLong() * 1024L * 1024L,
            preserve = preserve
        )
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        val cacheDir = tempCacheDir
        val now = System.currentTimeMillis()
        var freed = 0L
        cacheDir.listFiles()?.forEach { file ->
            if (file.isActiveDownloadPart(now)) return@forEach
            val bytes = if (file.isDirectory) PdfCacheEviction.directorySizeBytes(file) else file.length()
            if (file.deleteRecursively()) freed += bytes
        }
        freed
    }

    suspend fun getTempCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        PdfCacheEviction.directorySizeBytes(tempCacheDir)
    }

    suspend fun getOfflineVaultSizeBytes(): Long = withContext(Dispatchers.IO) {
        PdfCacheEviction.directorySizeBytes(offlineDir)
    }
}
