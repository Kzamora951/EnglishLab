package com.kzamora.englishlab.ui.screens.phrasal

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
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.LevelStatus
import uniffi.englishlab_core.PhrasalVerb
import uniffi.englishlab_core.ScrambledWord

enum class PhrasalGrouping(val label: String, val description: String) {
    LEVEL("By level", "Practice step by step from beginner to advanced levels."),
    BASE_VERB("All mixed", "Practice all phrasal verbs in random order without filters."),
    PARTICLE("By particle", "Group by particles like up, out, or off to learn their patterns.")
}

data class PhrasalUiState(
    val selectedGrouping: PhrasalGrouping? = null,
    val particles: List<String> = emptyList(),
    val levels: List<LevelStatus> = emptyList(),
    val selectedParticle: String = "",
    val selectedLevel: Int = 1,
    val isLoadingItems: Boolean = false,
    val items: List<PhrasalVerb> = emptyList(),
    val itemIndex: Int = 0,
    val favoriteIds: Set<String> = emptySet()
)

class PhrasalViewModel(private val repository: StudyRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(PhrasalUiState())
    val uiState: StateFlow<PhrasalUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val particles = repository.particles()
            val levels = repository.levelStatuses(ItemType.PHRASAL)
            val favs = repository.favoriteIds(ItemType.PHRASAL)
            _uiState.update { state ->
                state.copy(
                    particles = particles,
                    levels = levels,
                    favoriteIds = favs,
                    selectedParticle = state.selectedParticle.ifEmpty { particles.randomOrNull().orEmpty() },
                    selectedLevel = levels.firstOrNull()?.level?.id ?: state.selectedLevel
                )
            }
        }
    }

    fun selectGrouping(grouping: PhrasalGrouping?) {
        _uiState.update { it.copy(selectedGrouping = grouping, itemIndex = 0) }
        if (grouping != null) {
            loadItems(grouping, _uiState.value.selectedLevel, _uiState.value.selectedParticle)
        } else {
            _uiState.update { it.copy(items = emptyList(), isLoadingItems = false) }
        }
    }

    fun selectLevel(levelId: Int) {
        _uiState.update { it.copy(selectedLevel = levelId, itemIndex = 0) }
        val grouping = _uiState.value.selectedGrouping ?: return
        loadItems(grouping, levelId, _uiState.value.selectedParticle)
    }

    fun selectParticle(particle: String) {
        _uiState.update { it.copy(selectedParticle = particle, itemIndex = 0) }
        val grouping = _uiState.value.selectedGrouping ?: return
        loadItems(grouping, _uiState.value.selectedLevel, particle)
    }

    private fun loadItems(grouping: PhrasalGrouping, levelId: Int, particle: String) {
        _uiState.update { it.copy(isLoadingItems = true, items = emptyList(), itemIndex = 0) }
        viewModelScope.launch {
            val startMs = SystemClock.elapsedRealtime()
            val loaded = when (grouping) {
                PhrasalGrouping.LEVEL -> repository.phrasalVerbsByLevel(levelId)
                PhrasalGrouping.BASE_VERB -> repository.allPhrasalVerbs()
                PhrasalGrouping.PARTICLE -> if (particle.isEmpty()) emptyList() else repository.phrasalVerbsByParticle(particle)
            }.shuffled()
            val remaining = DAKOTA_MIN_LOADING_MS - (SystemClock.elapsedRealtime() - startMs)
            if (remaining > 0L) delay(remaining)
            _uiState.update { it.copy(isLoadingItems = false, items = loaded, itemIndex = 0) }
        }
    }

    fun nextItem() {
        _uiState.update { state ->
            if (state.items.isEmpty()) return@update state
            if (state.itemIndex + 1 >= state.items.size) {
                state.copy(items = state.items.shuffled(), itemIndex = 0)
            } else {
                state.copy(itemIndex = state.itemIndex + 1)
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
            val actual = repository.toggleFavorite(ItemType.PHRASAL, verbId)
            _uiState.update { state ->
                state.copy(
                    favoriteIds = if (actual) state.favoriteIds + verbId else state.favoriteIds - verbId
                )
            }
        }
    }

    fun recordReview(verbId: String, quality: UByte) {
        viewModelScope.launch {
            repository.recordReview(ItemType.PHRASAL, verbId, quality, 0L)
        }
    }

    fun scramble(target: String, extraLetters: String, seed: ULong): ScrambledWord =
        repository.scramble(target, extraLetters, seed)
}
