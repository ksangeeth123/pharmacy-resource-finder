package com.example.data

import kotlinx.coroutines.flow.Flow

class PharmacyRepository(private val dao: PharmacyDao) {
    val searchHistory: Flow<List<SearchHistory>> = dao.getSearchHistory()
    val bookmarks: Flow<List<BookmarkedResource>> = dao.getBookmarks()

    suspend fun addSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            dao.insertSearch(SearchHistory(query = trimmed, timestamp = System.currentTimeMillis()))
        }
    }

    suspend fun deleteSearchQuery(query: String) {
        dao.deleteSearch(query)
    }

    suspend fun clearSearchHistory() {
        dao.clearHistory()
    }

    suspend fun addBookmark(bookmark: BookmarkedResource) {
        dao.insertBookmark(bookmark)
    }

    suspend fun removeBookmarkByUrl(url: String) {
        dao.deleteBookmarkByUrl(url)
    }

    suspend fun isBookmarked(url: String): Boolean {
        return dao.isBookmarked(url)
    }
}
