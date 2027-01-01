package com.kzamora.englishlab.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kzamora.englishlab.data.StudyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val catalogVersion: String? = null,
    val dueCount: Int = 0,
    val favoritesCount: Int = 0
)

class HomeViewModel(private val repository: StudyRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            repository.progressChanges.collect {
                refresh()
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val version = runCatching { repository.catalogVersion().toString() }.getOrNull()
            val counts = runCatching { repository.homeCounts() }.getOrNull()
            _uiState.value = HomeUiState(
                catalogVersion = version,
                dueCount = counts?.dueCount?.toInt() ?: 0,
                favoritesCount = counts?.favoritesCount?.toInt() ?: 0
            )
        }
    }
}
