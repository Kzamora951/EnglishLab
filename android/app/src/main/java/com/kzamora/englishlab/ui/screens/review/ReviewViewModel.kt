package com.kzamora.englishlab.ui.screens.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kzamora.englishlab.data.StudyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.englishlab_core.ItemProgress
import uniffi.englishlab_core.ItemType

data class ReviewUiState(
    val isLoading: Boolean = true,
    val dueItems: List<ItemProgress> = emptyList(),
    val favorites: List<ItemProgress> = emptyList(),
    val selectedTab: Int = 0,
    val showTip: Boolean = true
)

class ReviewViewModel(private val repository: StudyRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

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
            val favs = repository.favorites()
            val due = repository.dueItems(ItemType.IRREGULAR, 30u) +
                repository.dueItems(ItemType.PHRASAL, 30u)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    dueItems = due,
                    favorites = favs
                )
            }
        }
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun dismissTip() {
        _uiState.update { it.copy(showTip = false) }
    }
}
