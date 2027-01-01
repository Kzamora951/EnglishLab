package com.kzamora.englishlab.ui.screens.review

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
import uniffi.englishlab_core.ItemProgress
import uniffi.englishlab_core.ItemType

data class ReviewItemUi(
    val key: String,
    val title: String,
    val subtitle: String,
    val typeLabel: String,
    val details: String
)

data class ReviewUiState(
    val isLoading: Boolean = true,
    val dueItems: List<ReviewItemUi> = emptyList(),
    val favorites: List<ReviewItemUi> = emptyList(),
    val selectedTab: Int = 0,
    val showTip: Boolean = true
)

class ReviewViewModel(private val repository: StudyRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()
    private var hasCompletedInitialLoad = false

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
            val startMs = SystemClock.elapsedRealtime()
            val favsRaw = repository.favorites()
            val dueRaw = repository.dueItems(ItemType.IRREGULAR, 30u) +
                repository.dueItems(ItemType.PHRASAL, 30u)
            val favs = favsRaw.map { resolveItem("fav", it, "Saved in your quick practice list.") }
            val due = dueRaw.map {
                resolveItem(
                    "due",
                    it,
                    "Correct: ${it.correctCount}  •  Wrong: ${it.wrongCount}  •  Interval: ${it.intervalDays}d"
                )
            }
            if (!hasCompletedInitialLoad) {
                val remaining = DAKOTA_MIN_LOADING_MS - (SystemClock.elapsedRealtime() - startMs)
                if (remaining > 0L) delay(remaining)
                hasCompletedInitialLoad = true
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    dueItems = due,
                    favorites = favs
                )
            }
        }
    }

    private suspend fun resolveItem(
        prefix: String,
        prog: ItemProgress,
        details: String
    ): ReviewItemUi {
        return if (prog.itemType == ItemType.IRREGULAR) {
            val verb = repository.irregularVerb(prog.itemId)
            ReviewItemUi(
                key = "${prefix}_${prog.itemType}_${prog.itemId}",
                title = verb?.let { "${it.baseForm} / ${it.pastSimple} / ${it.pastParticiple}" }
                    ?: prog.itemId,
                subtitle = verb?.meaningEs.orEmpty(),
                typeLabel = "Irregular",
                details = details
            )
        } else {
            val verb = repository.phrasalVerb(prog.itemId)
            ReviewItemUi(
                key = "${prefix}_${prog.itemType}_${prog.itemId}",
                title = verb?.fullForm ?: prog.itemId,
                subtitle = verb?.meaningEs.orEmpty(),
                typeLabel = "Phrasal verb",
                details = details
            )
        }
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun dismissTip() {
        _uiState.update { it.copy(showTip = false) }
    }
}
