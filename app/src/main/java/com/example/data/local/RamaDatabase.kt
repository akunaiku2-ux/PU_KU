package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val eprintId: Int,
    val title: String,
    val authorsJoined: String,
    val year: String,
    val itemType: String,
    val departmentName: String,
    val abstractText: String,
    val keywordsJoined: String,
    val uri: String,
    val documentsJson: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloaded_pdfs")
data class DownloadedPdfEntity(
    @PrimaryKey val docKey: String, // "${eprintId}_${docId}"
    val eprintId: Int,
    val docId: Int,
    val itemTitle: String,
    val filename: String,
    val localPath: String,
    val filesizeBytes: Long,
    val isRestricted: Boolean,
    val isGuide: Boolean = false,
    val downloadedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "read_history")
data class ReadHistoryEntity(
    @PrimaryKey val eprintId: Int,
    val title: String,
    val authorsJoined: String,
    val year: String,
    val lastPage: Int = 0,
    val totalPages: Int = 0,
    val openedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_payloads")
data class CachedPayloadEntity(
    @PrimaryKey val cacheKey: String,
    val payload: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE eprintId = :eprintId)")
    fun observeIsBookmarked(eprintId: Int): Flow<Boolean>

    @Query("SELECT * FROM bookmarks WHERE eprintId = :eprintId LIMIT 1")
    suspend fun getById(eprintId: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE eprintId = :eprintId")
    suspend fun deleteById(eprintId: Int)
}

@Dao
interface DownloadedPdfDao {
    @Query("SELECT * FROM downloaded_pdfs ORDER BY downloadedAt DESC")
    fun observeAll(): Flow<List<DownloadedPdfEntity>>

    @Query("SELECT * FROM downloaded_pdfs WHERE eprintId = :eprintId")
    fun observeForItem(eprintId: Int): Flow<List<DownloadedPdfEntity>>

    @Query("SELECT * FROM downloaded_pdfs WHERE docKey = :docKey LIMIT 1")
    suspend fun getByKey(docKey: String): DownloadedPdfEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadedPdfEntity)

    @Query("UPDATE downloaded_pdfs SET lastOpenedAt = :timestamp WHERE docKey = :docKey")
    suspend fun touchOpened(docKey: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM downloaded_pdfs WHERE docKey = :docKey")
    suspend fun deleteByKey(docKey: String)
}

@Dao
interface ReadHistoryDao {
    @Query("SELECT * FROM read_history ORDER BY openedAt DESC LIMIT 40")
    fun observeRecent(): Flow<List<ReadHistoryEntity>>

    @Query("SELECT * FROM read_history WHERE eprintId = :eprintId LIMIT 1")
    suspend fun getById(eprintId: Int): ReadHistoryEntity?

    @Query("UPDATE read_history SET lastPage = :lastPage, totalPages = :totalPages, openedAt = :openedAt WHERE eprintId = :eprintId")
    suspend fun updateProgress(
        eprintId: Int,
        lastPage: Int,
        totalPages: Int,
        openedAt: Long = System.currentTimeMillis()
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReadHistoryEntity)

    @Query("DELETE FROM read_history")
    suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 15")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE `query` = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface CachedPayloadDao {
    @Query("SELECT * FROM cached_payloads WHERE cacheKey = :key LIMIT 1")
    suspend fun get(key: String): CachedPayloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: CachedPayloadEntity)

    @Query("DELETE FROM cached_payloads")
    suspend fun clearAll()
}

@Database(
    entities = [
        BookmarkEntity::class,
        DownloadedPdfEntity::class,
        ReadHistoryEntity::class,
        SearchHistoryEntity::class,
        CachedPayloadEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RamaDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun downloadedPdfDao(): DownloadedPdfDao
    abstract fun readHistoryDao(): ReadHistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun cachedPayloadDao(): CachedPayloadDao
}
