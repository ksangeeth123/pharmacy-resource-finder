package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SearchUiState {
    object Idle : SearchUiState
    object Loading : SearchUiState
    data class Success(val result: SearchResult) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

class PharmacyViewModel(private val repository: PharmacyRepository) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val uiState = _uiState.asStateFlow()

    val searchHistory: StateFlow<List<SearchHistory>> = repository.searchHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val bookmarks: StateFlow<List<BookmarkedResource>> = repository.bookmarks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _bookmarkedUrls = MutableStateFlow<Set<String>>(emptySet())
    val bookmarkedUrls = _bookmarkedUrls.asStateFlow()

    init {
        viewModelScope.launch {
            repository.bookmarks.collect { list ->
                _bookmarkedUrls.value = list.map { it.url }.toSet()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun search(keyword: String) {
        val query = keyword.trim()
        if (query.isEmpty()) return

        _searchQuery.value = query
        _uiState.value = SearchUiState.Loading

        viewModelScope.launch {
            // Save search to local Room history reactively
            launch {
                repository.addSearchQuery(query)
            }

            try {
                val apiKey = com.example.BuildConfig.GEMINI_API_KEY
                if (apiKey == "MY_GEMINI_API_KEY" || apiKey.isEmpty()) {
                    _uiState.value = SearchUiState.Error(
                        "Gemini API key is not configured. Please use the AI Studio Secrets panel to configure GEMINI_API_KEY."
                    )
                    return@launch
                }

                val systemInstruction = """
                    You are an expert Clinical Pharmacy Assistant designed specifically to help a pharmacy student study and prepare for classes, clinical rotations, and examinations. 
                    For any drug name, molecule class, medical keyword, disease state, or pharmacology topic provided, you must provide a detailed structured monograph response in JSON.
                    You must only respond with valid JSON matching the exact requested layout format.
                """.trimIndent()

                val prompt = """
                    Search keyword: "$query"

                    Provide a detailed pharmacotherapy summary, curated links, and educational videos. 
                    Your response MUST be a single, valid JSON object with the following schema:
                    {
                      "description": "A thorough clinical summary (150-250 words) targeted for a pharmacy student. Include key therapeutic indications, detailed pharmacodynamics/mechanism of action, primary pharmacokinetic considerations, high-yield clinical pearls, critical warnings or side effects, and student exam study tips.",
                      "links": [
                        {
                          "title": "A precise human-readable title of a textbook, database, or journal resource (e.g. PubMed Search, DailyMed Prescribing Info, FDA Drug Profile)",
                          "url": "A realistic working search URL or reference link (e.g., https://pubmed.ncbi.nlm.nih.gov/?term=${query.replace(" ", "+")}, https://dailymed.nlm.nih.gov/dailymed/search.cfm?query=${query.replace(" ", "+")}, https://www.medscape.com/search?q=${query.replace(" ", "+")}, or similar official domains)",
                          "sourceName": "Name of the medical database/agency (e.g., PubMed, FDA, DailyMed, RxList, Medscape, PMC, WHO)",
                          "description": "Short explanation of the learning value of this link for the student"
                        }
                      ],
                      "videos": [
                        {
                          "title": "A precise video title appropriate for pharmacy study (e.g. Osmosis - Diabetes Physiology, Speed Pharmacology - Antibiotics)",
                          "channel": "Name of the clinical YouTube channel (e.g. Speed Pharmacology, Osmosis, Ninja Nerd, Armando Hasudungan, Khan Academy Medicine)",
                          "searchQuery": "Strict search query for YouTube (e.g. 'Speed Pharmacology Metformin Mechanism of Action' or similar)",
                          "description": "Brief description of the pharmacotherapy animations or tutorials shown in the video"
                        }
                      ]
                    }

                    Ensure links and videos are highly relevant of official professional quality.
                    DO NOT include any markdown markup language or ```json markers. Output only valid raw JSON.
                """.trimIndent()

                val request = GeminiRequest(
                    contents = listOf(Content(parts = listOf(Part(text = prompt)))),
                    generationConfig = GenerationConfig(
                        responseMimeType = "application/json",
                        temperature = 0.2
                    ),
                    systemInstruction = Content(parts = listOf(Part(text = systemInstruction)))
                )

                val response = withContext(Dispatchers.IO) {
                    GeminiClient.apiService.generateContent(apiKey, request)
                }

                val rawText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                if (rawText != null) {
                    val parsedResult = withContext(Dispatchers.Default) {
                        GeminiClient.parseSearchResult(rawText)
                    }
                    if (parsedResult != null) {
                        _uiState.value = SearchUiState.Success(parsedResult)
                    } else {
                        _uiState.value = SearchUiState.Error("Failed to parse resource data from service response. Please try again.")
                    }
                } else {
                    _uiState.value = SearchUiState.Error("Received empty clinical response from search service.")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _uiState.value = SearchUiState.Error("Service connection failed: ${e.localizedMessage ?: "Unknown network error"}")
            }
        }
    }

    fun toggleBookmark(keyword: String, title: String, url: String, type: String, sourceOrChannel: String, description: String) {
        viewModelScope.launch {
            if (_bookmarkedUrls.value.contains(url)) {
                repository.removeBookmarkByUrl(url)
            } else {
                repository.addBookmark(
                    BookmarkedResource(
                        keyword = keyword,
                        title = title,
                        url = url,
                        type = type,
                        sourceOrChannel = sourceOrChannel,
                        description = description,
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun deleteHistory(query: String) {
        viewModelScope.launch {
            repository.deleteSearchQuery(query)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
        }
    }
}

class PharmacyViewModelFactory(private val repository: PharmacyRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PharmacyViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PharmacyViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
