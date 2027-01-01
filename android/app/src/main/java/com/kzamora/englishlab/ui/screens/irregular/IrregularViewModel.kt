package com.kzamora.englishlab.ui.screens.irregular

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kzamora.englishlab.data.StudyRepository
import com.kzamora.englishlab.ui.components.DAKOTA_MIN_LOADING_MS
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.englishlab_core.IrregularVerb
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.LevelStatus
import uniffi.englishlab_core.ScrambledWord

data class IrregularUiState(
    val isLoading: Boolean = true,
    val levels: List<LevelStatus> = emptyList(),
    val selectedLevelId: Int = 1,
    val verbs: List<IrregularVerb> = emptyList(),
    val verbIndex: Int = 0,
    val favoriteIds: Set<String> = emptySet()
)

class IrregularViewModel(private val repository: StudyRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(IrregularUiState())
    val uiState: StateFlow<IrregularUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val startMs = SystemClock.elapsedRealtime()
            val levels = repository.levelStatuses(ItemType.IRREGULAR)
            val initialLevelId = levels.firstOrNull()?.level?.id ?: 1
            val verbs = repository.irregularVerbsByLevel(initialLevelId).shuffled()
            val favs = repository.favoriteIds(ItemType.IRREGULAR)
            val remaining = DAKOTA_MIN_LOADING_MS - (SystemClock.elapsedRealtime() - startMs)
            if (remaining > 0L) delay(remaining)
            _uiState.value = IrregularUiState(
                isLoading = false,
                levels = levels,
                selectedLevelId = initialLevelId,
                verbs = verbs,
                verbIndex = 0,
                favoriteIds = favs
            )
        }
    }

    fun selectLevel(levelId: Int) {
        if (_uiState.value.selectedLevelId == levelId) return
        _uiState.update { it.copy(selectedLevelId = levelId, isLoading = true, verbIndex = 0) }
        viewModelScope.launch {
            val verbs = repository.irregularVerbsByLevel(levelId).shuffled()
            _uiState.update { it.copy(isLoading = false, verbs = verbs, verbIndex = 0) }
        }
    }

    fun nextVerb() {
        _uiState.update { state ->
            if (state.verbs.isEmpty()) return@update state
            if (state.verbIndex + 1 >= state.verbs.size) {
                state.copy(verbs = state.verbs.shuffled(), verbIndex = 0)
            } else {
                state.copy(verbIndex = state.verbIndex + 1)
            }
        }
    }

    fun toggleFavorite(verbId: String) {
        _uiState.update { state ->
            val next = if (state.favoriteIds.contains(verbId)) {
                state.favoriteIds - verbId
            } else {
                state.favoriteIds + verbId
            }
            state.copy(favoriteIds = next)
        }
        viewModelScope.launch {
            val actual = repository.toggleFavorite(ItemType.IRREGULAR, verbId)
            _uiState.update { state ->
                state.copy(
                    favoriteIds = if (actual) state.favoriteIds + verbId else state.favoriteIds - verbId
                )
            }
        }
    }

    fun recordReview(verbId: String, quality: UByte) {
        viewModelScope.launch {
            repository.recordReview(ItemType.IRREGULAR, verbId, quality, 0L)
        }
    }

    fun scramble(target: String, extraLetters: String, seed: ULong): ScrambledWord =
        repository.scramble(target, extraLetters, seed)
}
