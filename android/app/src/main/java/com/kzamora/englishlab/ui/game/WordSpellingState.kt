package com.kzamora.englishlab.ui.game

import uniffi.englishlab_core.LetterTile
import uniffi.englishlab_core.ScrambledWord

data class WordSpellingState(
    val expectedCompact: String,
    val wordLengths: List<UInt>,
    val tiles: List<LetterTile>,
    val chosenTiles: List<LetterTile> = emptyList(),
    val mistakes: Int = 0,
    val wrongFlashCount: Int = 0
) {
    val totalSlots: Int = wordLengths.sumOf { it.toInt() }
    val selectedLetters: List<String> = chosenTiles.map { it.ch }
    val usedIndices: Set<UInt> = chosenTiles.mapTo(HashSet()) { it.index }
    val isComplete: Boolean = totalSlots > 0 && chosenTiles.size == totalSlots

    fun tapTile(tile: LetterTile): WordSpellingState {
        if (isComplete || usedIndices.contains(tile.index) || chosenTiles.size >= totalSlots) {
            return this
        }
        val expectedChar = expectedCompact.getOrNull(chosenTiles.size)?.toString()
        return if (expectedChar != null && tile.ch.equals(expectedChar, ignoreCase = true)) {
            copy(chosenTiles = chosenTiles + tile)
        } else {
            copy(mistakes = mistakes + 1, wrongFlashCount = wrongFlashCount + 1)
        }
    }

    companion object {
        fun fromScrambled(targetWord: String, scrambled: ScrambledWord): WordSpellingState =
            WordSpellingState(
                expectedCompact = targetWord.replace(" ", "").lowercase(),
                wordLengths = scrambled.wordLengths,
                tiles = scrambled.tiles
            )
    }
}
