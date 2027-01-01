package com.kzamora.englishlab.core

import uniffi.englishlab_core.EnglishLabEngine
import uniffi.englishlab_core.HomeCounts
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.LevelStatus
import uniffi.englishlab_core.LocalImageState
import uniffi.englishlab_core.OtaPlan
import uniffi.englishlab_core.ScrambledWord
import uniffi.englishlab_core.SearchResult
import uniffi.englishlab_core.TriadValidation
import uniffi.englishlab_core.isNewerAppVersion
import uniffi.englishlab_core.planOtaUpdate
import uniffi.englishlab_core.scrambleWord
import uniffi.englishlab_core.validateAnswer
import uniffi.englishlab_core.validateTriad

/**
 * Wrapper fino sobre los bindings generados por UniFFI (uniffi.englishlab_core).
 * Mantiene desacoplada la UI del detalle de inicializacion nativa.
 */
class RustBridge private constructor(
    private val engine: EnglishLabEngine
) {
    fun catalogVersion(): UInt = engine.getCatalogVersion()

    fun schemaVersion(): UInt = engine.getSchemaVersion()

    fun levelStatuses(module: ItemType): List<LevelStatus> = engine.getLevelStatuses(module)

    fun irregularVerbsByLevel(levelId: Int) = engine.getIrregularVerbsByLevel(levelId)

    fun irregularVerb(id: String) = engine.getIrregularVerb(id)

    fun allPhrasalVerbs() = engine.getAllPhrasalVerbs()

    fun phrasalVerbsByLevel(levelId: Int) = engine.getPhrasalVerbsByLevel(levelId)

    fun phrasalVerb(id: String) = engine.getPhrasalVerb(id)

    fun phrasalVerbsByBase(baseVerb: String) = engine.getPhrasalVerbsByBase(baseVerb)

    fun phrasalVerbsByParticle(particle: String) = engine.getPhrasalVerbsByParticle(particle)

    fun homeCounts(nowEpoch: Long = System.currentTimeMillis() / 1000L): HomeCounts =
        engine.getHomeCounts(nowEpoch)

    fun baseVerbs(): List<String> = engine.listBaseVerbs()

    fun particles(): List<String> = engine.listParticles()

    fun search(query: String, limit: UInt = 30u): List<SearchResult> =
        engine.searchDictionary(query, limit)

    fun toggleFavorite(itemType: ItemType, itemId: String): Boolean =
        engine.toggleFavorite(itemType, itemId)

    fun favorites(itemType: ItemType? = null) = engine.getFavorites(itemType)

    fun recordReview(
        itemType: ItemType,
        itemId: String,
        quality: UByte,
        durationMs: Long,
        nowEpoch: Long = System.currentTimeMillis() / 1000L
    ) = engine.recordReview(itemType, itemId, quality, durationMs, nowEpoch)

    fun dueItems(
        itemType: ItemType,
        limit: UInt = 20u,
        nowEpoch: Long = System.currentTimeMillis() / 1000L
    ) = engine.getDueItems(itemType, nowEpoch, limit)

    fun dailyWidget(dateKey: String, seed: ULong) =
        engine.getOrAssignDailyWidget(dateKey, seed)

    fun reloadCatalog(newCatalogPath: String) = engine.reloadCatalog(newCatalogPath)

    fun scramble(target: String, extraLetters: String, seed: ULong): ScrambledWord =
        scrambleWord(target, extraLetters, seed)

    fun checkAnswer(expected: String, attempt: String): Boolean =
        validateAnswer(expected, attempt)

    fun checkTriad(
        expectedBase: String,
        attemptBase: String,
        expectedPast: String,
        attemptPast: String,
        expectedParticiple: String,
        attemptParticiple: String
    ): TriadValidation = validateTriad(
        expectedBase,
        attemptBase,
        expectedPast,
        attemptPast,
        expectedParticiple,
        attemptParticiple
    )

    fun computeOtaPlan(
        appVersionCode: UInt,
        manifestJson: String,
        localImages: List<LocalImageState>
    ): OtaPlan = planOtaUpdate(
        catalogVersion(),
        schemaVersion(),
        appVersionCode,
        manifestJson,
        localImages
    )

    fun isAppUpdateAvailable(currentVersionName: String, remoteTag: String): Boolean =
        isNewerAppVersion(currentVersionName, remoteTag)

    companion object {
        fun open(paths: StoragePaths): RustBridge {
            val engine = EnglishLabEngine.open(
                catalogDbPath = paths.catalogDb.absolutePath,
                progressDbPath = paths.progressDb.absolutePath
            )
            return RustBridge(engine)
        }
    }
}
