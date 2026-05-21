package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "search_history")
data class SearchHistory(
    @PrimaryKey val query: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarked_resources")
data class BookmarkedResource(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyword: String,
    val title: String,
    val url: String,
    val type: String, // "link" or "video"
    val sourceOrChannel: String,
    val description: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface PharmacyDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 30")
    fun getSearchHistory(): Flow<List<SearchHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearch(search: SearchHistory)

    @Query("DELETE FROM search_history WHERE `query` = :query")
    suspend fun deleteSearch(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM bookmarked_resources ORDER BY timestamp DESC")
    fun getBookmarks(): Flow<List<BookmarkedResource>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkedResource)

    @Query("DELETE FROM bookmarked_resources WHERE url = :url")
    suspend fun deleteBookmarkByUrl(url: String)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarked_resources WHERE url = :url LIMIT 1)")
    suspend fun isBookmarked(url: String): Boolean
}

@Database(entities = [SearchHistory::class, BookmarkedResource::class], version = 1, exportSchema = false)
abstract class PharmacyDatabase : RoomDatabase() {
    abstract fun pharmacyDao(): PharmacyDao
}
