package com.kzamora.englishlab.ui.screens.irregular

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import uniffi.englishlab_core.IrregularVerb
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.LetterTile
import java.io.File

private enum class TriadStage(val label: String) {
    BASE("Presente simple"),
    PAST("Pasado simple"),
    PARTICIPLE("Participio")
}

@Composable
fun IrregularScreen(
    rustBridge: RustBridge?,
    tts: TtsManager,
    imagesDir: File,
    onBack: () -> Unit
) {
    if (rustBridge == null) {
        MissingEngineNotice("Verbos Irregulares", onBack)
        return
    }

    val levels = remember { rustBridge.levelStatuses(ItemType.IRREGULAR) }
    var selectedLevelId by remember { mutableIntStateOf(levels.firstOrNull()?.level?.id ?: 1) }
    val verbs = remember(selectedLevelId) { rustBridge.irregularVerbsByLevel(selectedLevelId) }
    var verbIndex by remember(selectedLevelId) { mutableIntStateOf(0) }
    val currentVerb = verbs.getOrNull(verbIndex)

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
                text = "Verbos Irregulares",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onBack) { Text("Inicio") }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (status in levels) {
                FilterChip(
                    selected = selectedLevelId == status.level.id,
                    enabled = status.isUnlocked,
                    onClick = { selectedLevelId = status.level.id },
                    label = { Text("N${status.level.id}") }
                )
            }
        }

        if (currentVerb != null) {
            IrregularTriadCard(
                verb = currentVerb,
                positionText = "${verbIndex + 1} / ${verbs.size}",
                rustBridge = rustBridge,
                tts = tts,
                imagesDir = imagesDir,
                onNextVerb = {
                    if (verbs.isNotEmpty()) {
                        verbIndex = (verbIndex + 1) % verbs.size
                    }
                }
            )
        } else {
            Text("No hay verbos disponibles para este nivel.")
        }
    }
}

@Composable
private fun IrregularTriadCard(
    verb: IrregularVerb,
    positionText: String,
    rustBridge: RustBridge,
    tts: TtsManager,
    imagesDir: File,
    onNextVerb: () -> Unit
) {
    var stage by remember(verb.id) { mutableStateOf(TriadStage.BASE) }
    var chosenTiles by remember(verb.id, stage) { mutableStateOf<List<LetterTile>>(emptyList()) }
    var validationResult by remember(verb.id, stage) { mutableStateOf<Boolean?>(null) }
    var showExample by remember(verb.id, stage) { mutableStateOf(false) }
    var isFavorite by remember(verb.id) {
        mutableStateOf(
            rustBridge.favorites(ItemType.IRREGULAR).any { it.itemId == verb.id }
        )
    }
    var mistakes by remember(verb.id) { mutableIntStateOf(0) }

    val targetWord = when (stage) {
        TriadStage.BASE -> verb.baseForm
        TriadStage.PAST -> verb.pastSimple
        TriadStage.PARTICIPLE -> verb.pastParticiple
    }
    val exampleEn = when (stage) {
        TriadStage.BASE -> verb.exampleBase
        TriadStage.PAST -> verb.examplePast
        TriadStage.PARTICIPLE -> verb.exampleParticiple
    }
    val exampleEs = when (stage) {
        TriadStage.BASE -> verb.exampleBaseEs
        TriadStage.PAST -> verb.examplePastEs
        TriadStage.PARTICIPLE -> verb.examplePartEs
    }

    val scrambled = remember(verb.id, stage) {
        val seed = (verb.id.hashCode().toLong() * 31L + stage.ordinal.toLong()).toULong()
        rustBridge.scramble(targetWord, verb.extraLetters, seed)
    }
    val totalSlots = remember(scrambled) { scrambled.wordLengths.sumOf { it.toInt() } }
    val selectedLetters = remember(chosenTiles) { chosenTiles.map { it.ch } }
    val usedIndices = remember(chosenTiles) { chosenTiles.map { it.index }.toSet() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$positionText  |  ${stage.label}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = { isFavorite = rustBridge.toggleFavorite(ItemType.IRREGULAR, verb.id) }
            ) {
                Text(if (isFavorite) "En favoritos" else "Guardar favorito")
            }
        }

        LocalWebpGuideImage(
            imagesDir = imagesDir,
            relativePath = verb.imagePath,
            hintLabel = verb.meaningEs
        )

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
                        onClick = { tts.speak(targetWord) },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val attempt = selectedLetters.joinToString("")
                            val ok = rustBridge.checkAnswer(targetWord, attempt)
                            validationResult = ok
                            if (ok) {
                                tts.speak(targetWord)
                                if (stage == TriadStage.PARTICIPLE) {
                                    val quality: UByte = if (mistakes == 0) 5u else 3u
                                    rustBridge.recordReview(
                                        ItemType.IRREGULAR,
                                        verb.id,
                                        quality,
                                        0L
                                    )
                                }
                            } else {
                                mistakes += 1
                            }
                        },
                        enabled = selectedLetters.size == totalSlots,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Comprobar")
                    }
                }

                if (validationResult == true) {
                    if (stage != TriadStage.PARTICIPLE) {
                        OutlinedButton(
                            onClick = {
                                stage = when (stage) {
                                    TriadStage.BASE -> TriadStage.PAST
                                    TriadStage.PAST -> TriadStage.PARTICIPLE
                                    TriadStage.PARTICIPLE -> TriadStage.PARTICIPLE
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Siguiente tiempo")
                        }
                    } else {
                        Button(
                            onClick = onNextVerb,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Triada completada: siguiente verbo")
                        }
                    }
                } else if (validationResult == false) {
                    Text(
                        text = "Revisa las letras e intentalo de nuevo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                ExampleDisclosure(
                    label = stage.label.lowercase(),
                    sentenceEn = exampleEn,
                    sentenceEs = exampleEs,
                    expanded = showExample,
                    onToggle = { showExample = !showExample },
                    onSpeak = { tts.speak(exampleEn) }
                )
            }
        }
    }
}

@Composable
internal fun MissingEngineNotice(title: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Compila primero la libreria Rust con tools/build_android_rust.ps1 para cargar los datos locales.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onBack) { Text("Volver") }
    }
}
