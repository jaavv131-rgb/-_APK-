package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SearchHistoryEntity
import com.example.domain.model.SearchCategory
import com.example.domain.model.SearchResultItem
import com.example.domain.model.UiState
import com.example.repository.SearchRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SearchViewModel(
    private val repository: SearchRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selectedCategory = MutableStateFlow(SearchCategory.ALL)
    val selectedCategory: StateFlow<SearchCategory> = _selectedCategory.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _resultsState = MutableStateFlow<UiState<List<SearchResultItem>>>(UiState.Success(emptyList()))
    val resultsState: StateFlow<UiState<List<SearchResultItem>>> = _resultsState.asStateFlow()

    private val _hasSearchedOnce = MutableStateFlow(false)
    val hasSearchedOnce: StateFlow<Boolean> = _hasSearchedOnce.asStateFlow()

    val history: StateFlow<List<SearchHistoryEntity>> = repository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private var suggestionJob: Job? = null

    fun onQueryChanged(newQuery: String, preferArabic: Boolean) {
        _query.value = newQuery
        suggestionJob?.cancel()
        if (newQuery.trim().length < 2) {
            _suggestions.value = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(280L)
            _suggestions.value = repository.fetchSuggestions(newQuery, preferArabic)
        }
    }

    fun selectCategory(category: SearchCategory, preferArabic: Boolean) {
        _selectedCategory.value = category
        if (_query.value.isNotBlank() && _hasSearchedOnce.value) {
            performSearch(_query.value, preferArabic)
        }
    }

    fun performSearch(rawQuery: String = _query.value, preferArabic: Boolean) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        _query.value = clean
        _suggestions.value = emptyList()
        _hasSearchedOnce.value = true
        _resultsState.value = UiState.Loading

        viewModelScope.launch {
            repository.recordSearch(clean, _selectedCategory.value)
            val result = repository.search(clean, _selectedCategory.value, preferArabic)
            _resultsState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { err ->
                    UiState.Error(
                        if (preferArabic) "تعذر جلب نتائج البحث: ${err.localizedMessage ?: "تحقق من الإنترنت"}"
                        else "Search failed: ${err.localizedMessage ?: "Check network connection"}"
                    )
                }
            )
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun resetToStart() {
        _hasSearchedOnce.value = false
        _resultsState.value = UiState.Success(emptyList())
        _suggestions.value = emptyList()
    }
}
