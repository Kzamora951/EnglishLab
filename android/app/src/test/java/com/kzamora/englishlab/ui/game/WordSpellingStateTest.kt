package com.kzamora.englishlab.ui.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.englishlab_core.LetterTile
import uniffi.englishlab_core.ScrambledWord

class WordSpellingStateTest {
    @Test
    fun completesWordOnCorrectSequenceAndTracksMistakes() {
        val scrambled = ScrambledWord(
            wordLengths = listOf(2u),
            tiles = listOf(
                LetterTile(index = 0u, ch = "o", isDistractor = false),
                LetterTile(index = 1u, ch = "g", isDistractor = false),
                LetterTile(index = 2u, ch = "x", isDistractor = true)
            )
        )
        var state = WordSpellingState.fromScrambled("go", scrambled)
        assertFalse(state.isComplete)

        // Wrong letter increments mistakes and flash count
        state = state.tapTile(scrambled.tiles[2])
        assertEquals(1, state.mistakes)
        assertEquals(1, state.wrongFlashCount)
        assertTrue(state.chosenTiles.isEmpty())

        // Correct letters complete the word
        state = state.tapTile(scrambled.tiles[1])
        state = state.tapTile(scrambled.tiles[0])
        assertTrue(state.isComplete)
        assertEquals(listOf("g", "o"), state.selectedLetters)

        // Tapping after completion is a no-op
        val afterComplete = state.tapTile(scrambled.tiles[2])
        assertEquals(state, afterComplete)
    }
}
