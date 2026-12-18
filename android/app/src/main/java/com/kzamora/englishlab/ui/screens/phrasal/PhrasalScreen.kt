package com.kzamora.englishlab.ui.screens.phrasal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.TtsManager
import com.kzamora.englishlab.ui.components.ExampleDisclosure
import com.kzamora.englishlab.ui.components.LocalWebpGuideImage
import com.kzamora.englishlab.ui.components.ScrambledLetterPad
import com.kzamora.englishlab.ui.components.TtsActionButton
import com.kzamora.englishlab.ui.components.WordSlotsRow
import com.kzamora.englishlab.ui.screens.irregular.MissingEngineNotice
import uniffi.englishlab_core.Formality
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.LetterTile
import uniffi.englishlab_core.PhrasalVerb
import uniffi.englishlab_core.Separability
import java.io.File

private enum class PhrasalGrouping(val label: String) {
    LEVEL("Por nivel"),
    BASE_VERB("Por verbo base"),
    PARTICLE("Por particula")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhrasalScreen(
    rustBridge: RustBridge?,
    tts: TtsManager,
    imagesDir: File,
    onBack: () -> Unit
) {
    if (rustBridge == null) {
        MissingEngineNotice("Phrasal Verbs", onBack)
        return
    }

    var grouping by remember { mutableStateOf(PhrasalGrouping.BASE_VERB) }
    val baseVerbs = remember { rustBridge.baseVerbs() }
    val particles = remember { rustBridge.particles() }
    val levels = remember { rustBridge.levelStatuses(ItemType.PHRASAL) }

    var selectedBase by remember { mutableStateOf(baseVerbs.firstOrNull().orEmpty()) }
    var selectedParticle by remember { mutableStateOf(particles.firstOrNull().orEmpty()) }
    var selectedLevel by remember { mutableIntStateOf(levels.firstOrNull()?.level?.id ?: 1) }

    val items = remember(grouping, selectedBase, selectedParticle, selectedLevel) {
        when (grouping) {
            PhrasalGrouping.LEVEL -> rustBridge.phrasalVerbsByLevel(selectedLevel)
            PhrasalGrouping.BASE_VERB -> rustBridge.phrasalVerbsByBase(selectedBase)
            PhrasalGrouping.PARTICLE -> rustBridge.phrasalVerbsByParticle(selectedParticle)
        }
    }
    var itemIndex by remember(grouping, selectedBase, selectedParticle, selectedLevel) {
        mutableIntStateOf(0)
    }
    val current = items.getOrNull(itemIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Phrasal Verbs",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onBack) { Text("Inicio") }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (mode in PhrasalGrouping.entries) {
                FilterChip(
                    selected = grouping == mode,
                    onClick = { grouping = mode },
                    label = { Text(mode.label) }
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            when (grouping) {
                PhrasalGrouping.LEVEL -> {
                    for (status in levels) {
                        FilterChip(
                            selected = selectedLevel == status.level.id,
                            enabled = status.isUnlocked,
                            onClick = { selectedLevel = status.level.id },
                            label = { Text("N${status.level.id}") }
                        )
                    }
                }
                PhrasalGrouping.BASE_VERB -> {
                    for (base in baseVerbs) {
                        FilterChip(
                            selected = selectedBase == base,
                            onClick = { selectedBase = base },
                            label = { Text(base) }
                        )
                    }
                }
                PhrasalGrouping.PARTICLE -> {
                    for (particle in particles) {
                        FilterChip(
                            selected = selectedParticle == particle,
                            onClick = { selectedParticle = particle },
                            label = { Text(particle) }
                        )
                    }
                }
            }
        }

        if (current != null) {
            PhrasalGameCard(
                verb = current,
                positionText = "${itemIndex + 1} / ${items.size}",
                rustBridge = rustBridge,
                tts = tts,
                imagesDir = imagesDir,
                onNext = {
                    if (items.isNotEmpty()) {
                        itemIndex = (itemIndex + 1) % items.size
                    }
                }
            )
        } else {
            Text("No hay phrasal verbs en este filtro.")
        }
    }
}

@Composable
private fun PhrasalGameCard(
    verb: PhrasalVerb,
    positionText: String,
    rustBridge: RustBridge,
    tts: TtsManager,
    imagesDir: File,
    onNext: () -> Unit
) {
    var chosenTiles by remember(verb.id) { mutableStateOf<List<LetterTile>>(emptyList()) }
    var validationResult by remember(verb.id) { mutableStateOf<Boolean?>(null) }
    var showExample by remember(verb.id) { mutableStateOf(false) }
    var isFavorite by remember(verb.id) {
        mutableStateOf(
            rustBridge.favorites(ItemType.PHRASAL).any { it.itemId == verb.id }
        )
    }

    val scrambled = remember(verb.id) {
        rustBridge.scramble(verb.fullForm, verb.extraLetters, verb.id.hashCode().toLong().toULong())
    }
    val totalSlots = remember(scrambled) { scrambled.wordLengths.sumOf { it.toInt() } }
    val selectedLetters = remember(chosenTiles) { chosenTiles.map { it.ch } }
    val usedIndices = remember(chosenTiles) { chosenTiles.map { it.index }.toSet() }

    val separabilityLabel = when (verb.separability) {
        Separability.SEPARABLE -> "Separable"
        Separability.INSEPARABLE -> "Inseparable"
        Separability.BOTH -> "Separable / inseparable"
    }
    val formalityLabel = when (verb.formality) {
        Formality.INFORMAL -> "Informal"
        Formality.NEUTRAL -> "Neutral"
        Formality.FORMAL -> "Formal"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = positionText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = { isFavorite = rustBridge.toggleFavorite(ItemType.PHRASAL, verb.id) }
            ) {
                Text(if (isFavorite) "En favoritos" else "Guardar favorito")
            }
        }

        LocalWebpGuideImage(
            imagesDir = imagesDir,
            relativePath = verb.imagePath,
            hintLabel = verb.meaningEs
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Ficha tecnica",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Separabilidad: $separabilityLabel  |  Registro: $formalityLabel",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Equivalente simple: ${verb.simpleEquivalent}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WordSlotsRow(
                    wordLengths = scrambled.wordLengths,
                    selectedLetters = selectedLetters,
                    isCorrect = validationResult,
                    onSlotTap = { slotIndex ->
                        if (slotIndex < chosenTiles.size) {
                            chosenTiles = chosenTiles.take(slotIndex)
                            validationResult = null
                        }
                    }
                )

                ScrambledLetterPad(
                    tiles = scrambled.tiles,
                    usedIndices = usedIndices,
                    onTileClick = { tile ->
                        if (chosenTiles.size < totalSlots) {
                            chosenTiles = chosenTiles + tile
                            validationResult = null
                        }
                    },
                    onUndo = {
                        if (chosenTiles.isNotEmpty()) {
                            chosenTiles = chosenTiles.dropLast(1)
                            validationResult = null
                        }
                    },
                    onClear = {
                        chosenTiles = emptyList()
                        validationResult = null
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TtsActionButton(
                        label = "Audio",
                        onClick = { tts.speak(verb.fullForm) },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val expectedCompact = verb.fullForm.replace(" ", "")
                            val attemptCompact = selectedLetters.joinToString("")
                            val ok = rustBridge.checkAnswer(expectedCompact, attemptCompact)
                            validationResult = ok
                            if (ok) {
                                tts.speak(verb.fullForm)
                                rustBridge.recordReview(ItemType.PHRASAL, verb.id, 4u, 0L)
                            } else {
                                rustBridge.recordReview(ItemType.PHRASAL, verb.id, 1u, 0L)
                            }
                        },
                        enabled = selectedLetters.size == totalSlots,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Comprobar")
                    }
                }

                if (validationResult == true) {
                    Button(
                        onClick = onNext,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Correcto: siguiente phrasal verb")
                    }
                } else if (validationResult == false) {
                    Text(
                        text = "Revisa la combinacion de verbo y particula.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                ExampleDisclosure(
                    label = "uso real",
                    sentenceEn = verb.exampleEn,
                    sentenceEs = verb.exampleEs,
                    expanded = showExample,
                    onToggle = { showExample = !showExample },
                    onSpeak = { tts.speak(verb.exampleEn) }
                )
            }
        }
    }
}
