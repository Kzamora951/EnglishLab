package com.kzamora.englishlab.ui.screens.dictionary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kzamora.englishlab.data.StudyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.SearchResult

enum class DictionaryFilter(val label: String) {
    ALL("All"),
    IRREGULAR("Irregulars"),
    PHRASAL("Phrasal verbs")
}

data class DictionaryUiState(
    val query: String = "",
    val filter: DictionaryFilter = DictionaryFilter.ALL,
    val results: List<SearchResult> = emptyList()
) {
    val filteredResults: List<SearchResult>
        get() = when (filter) {
            DictionaryFilter.ALL -> results
            DictionaryFilter.IRREGULAR -> results.filter { it.itemType == ItemType.IRREGULAR }
            DictionaryFilter.PHRASAL -> results.filter { it.itemType == ItemType.PHRASAL }
        }
}

class DictionaryViewModel(private val repository: StudyRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(DictionaryUiState())
    val uiState: StateFlow<DictionaryUiState> = _uiState.asStateFlow()
    private var searchJob: Job? = null

    init {
        runSearch("")
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        runSearch(newQuery)
    }

    fun onFilterChange(newFilter: DictionaryFilter) {
        _uiState.update { it.copy(filter = newFilter) }
    }

    private fun runSearch(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (query.isNotBlank()) delay(120L)
            val results = repository.search(query, 80u)
            _uiState.update { it.copy(results = results) }
        }
    }
}
