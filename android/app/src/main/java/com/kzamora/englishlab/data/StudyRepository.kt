package com.kzamora.englishlab.data

import com.kzamora.englishlab.core.RustBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import uniffi.englishlab_core.HomeCounts
import uniffi.englishlab_core.IrregularVerb
import uniffi.englishlab_core.ItemProgress
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.LevelStatus
import uniffi.englishlab_core.PhrasalVerb
import uniffi.englishlab_core.ScrambledWord
import uniffi.englishlab_core.SearchResult

class StudyRepository(private val bridge: RustBridge) {
    private val _progressChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val progressChanges: SharedFlow<Unit> = _progressChanges.asSharedFlow()

    fun notifyDataChanged() {
        _progressChanges.tryEmit(Unit)
    }

    suspend fun catalogVersion(): UInt = withContext(Dispatchers.IO) {
        bridge.catalogVersion()
    }

    suspend fun homeCounts(): HomeCounts = withContext(Dispatchers.IO) {
        bridge.homeCounts()
    }

    suspend fun levelStatuses(module: ItemType): List<LevelStatus> = withContext(Dispatchers.IO) {
        bridge.levelStatuses(module)
    }

    suspend fun irregularVerbsByLevel(levelId: Int): List<IrregularVerb> = withContext(Dispatchers.IO) {
        bridge.irregularVerbsByLevel(levelId)
    }

    suspend fun irregularVerb(id: String): IrregularVerb? = withContext(Dispatchers.IO) {
        bridge.irregularVerb(id)
    }

    suspend fun allPhrasalVerbs(): List<PhrasalVerb> = withContext(Dispatchers.IO) {
        bridge.allPhrasalVerbs()
    }

    suspend fun phrasalVerb(id: String): PhrasalVerb? = withContext(Dispatchers.IO) {
        bridge.phrasalVerb(id)
    }

    suspend fun phrasalVerbsByLevel(levelId: Int): List<PhrasalVerb> = withContext(Dispatchers.IO) {
        bridge.phrasalVerbsByLevel(levelId)
    }

    suspend fun phrasalVerbsByParticle(particle: String): List<PhrasalVerb> = withContext(Dispatchers.IO) {
        bridge.phrasalVerbsByParticle(particle)
    }

    suspend fun particles(): List<String> = withContext(Dispatchers.IO) {
        bridge.particles()
    }

    suspend fun search(query: String, limit: UInt = 80u): List<SearchResult> = withContext(Dispatchers.IO) {
        bridge.search(query, limit)
    }

    suspend fun favorites(itemType: ItemType? = null): List<ItemProgress> = withContext(Dispatchers.IO) {
        bridge.favorites(itemType)
    }

    suspend fun favoriteIds(itemType: ItemType): Set<String> = withContext(Dispatchers.IO) {
        bridge.favorites(itemType).mapTo(HashSet()) { it.itemId }
    }

    suspend fun dueItems(itemType: ItemType, limit: UInt = 30u): List<ItemProgress> = withContext(Dispatchers.IO) {
        bridge.dueItems(itemType, limit)
    }

    suspend fun toggleFavorite(itemType: ItemType, itemId: String): Boolean = withContext(Dispatchers.IO) {
        val result = bridge.toggleFavorite(itemType, itemId)
        _progressChanges.tryEmit(Unit)
        result
    }

    suspend fun recordReview(
        itemType: ItemType,
        itemId: String,
        quality: UByte,
        durationMs: Long = 0L
    ): ItemProgress = withContext(Dispatchers.IO) {
        val result = bridge.recordReview(itemType, itemId, quality, durationMs)
        _progressChanges.tryEmit(Unit)
        result
    }

    fun scramble(target: String, extraLetters: String, seed: ULong): ScrambledWord =
        bridge.scramble(target, extraLetters, seed)
}
