package com.kzamora.englishlab.ui.screens.phrasal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.TtsManager
import com.kzamora.englishlab.ui.components.CircleIconButton
import com.kzamora.englishlab.ui.components.DAKOTA_MIN_LOADING_MS
import com.kzamora.englishlab.ui.components.DakotaLoadingIndicator
import com.kzamora.englishlab.ui.components.ExampleDisclosure
import com.kzamora.englishlab.ui.components.LocalWebpGuideImage
import com.kzamora.englishlab.ui.components.ScrambledLetterPad
import com.kzamora.englishlab.ui.components.SegmentedProgressBar
import com.kzamora.englishlab.ui.components.TealFilterChip
import com.kzamora.englishlab.ui.components.WordSlotsRow
import com.kzamora.englishlab.ui.screens.irregular.MissingEngineNotice
import com.kzamora.englishlab.ui.theme.LabColors
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.englishlab_core.Formality
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.LetterTile
import uniffi.englishlab_core.LevelStatus
import uniffi.englishlab_core.PhrasalVerb
import uniffi.englishlab_core.Separability
import java.io.File

private enum class PhrasalGrouping(val label: String, val description: String) {
    LEVEL("By level", "Practice step by step from beginner to advanced levels."),
    BASE_VERB("All mixed", "Practice all phrasal verbs in random order without filters."),
    PARTICLE("By particle", "Group by particles like up, out, or off to learn their patterns.")
}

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

    var selectedGrouping by remember { mutableStateOf<PhrasalGrouping?>(null) }
    var baseVerbs by remember { mutableStateOf<List<String>>(emptyList()) }
    var particles by remember { mutableStateOf<List<String>>(emptyList()) }
    var levels by remember { mutableStateOf<List<LevelStatus>>(emptyList()) }

    var selectedParticle by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableIntStateOf(1) }
    var items by remember { mutableStateOf<List<PhrasalVerb>?>(null) }
    var itemIndex by remember(selectedGrouping, selectedParticle, selectedLevel) {
        mutableIntStateOf(0)
    }

    BackHandler(enabled = selectedGrouping != null) {
        selectedGrouping = null
    }

    LaunchedEffect(rustBridge) {
        val loaded = withContext(Dispatchers.IO) {
            Triple(
                rustBridge.baseVerbs(),
                rustBridge.particles(),
                rustBridge.levelStatuses(ItemType.PHRASAL)
            )
        }
        baseVerbs = loaded.first
        particles = loaded.second
        levels = loaded.third
        selectedParticle = loaded.second.randomOrNull().orEmpty()
        loaded.third.firstOrNull()?.level?.id?.let { selectedLevel = it }
    }

    LaunchedEffect(rustBridge, selectedGrouping, selectedParticle, selectedLevel) {
        val grouping = selectedGrouping
        if (grouping == null) {
            items = null
            return@LaunchedEffect
        }
        items = null
        val startMs = android.os.SystemClock.elapsedRealtime()
        val loadedItems = withContext(Dispatchers.IO) {
            when (grouping) {
                PhrasalGrouping.LEVEL -> rustBridge.phrasalVerbsByLevel(selectedLevel)
                PhrasalGrouping.BASE_VERB -> {
                    val bases = baseVerbs.ifEmpty { rustBridge.baseVerbs() }
                    bases.flatMap { rustBridge.phrasalVerbsByBase(it) }.distinctBy { it.id }
                }
                PhrasalGrouping.PARTICLE -> if (selectedParticle.isEmpty()) emptyList() else rustBridge.phrasalVerbsByParticle(selectedParticle)
            }.shuffled()
        }
        val remaining = DAKOTA_MIN_LOADING_MS - (android.os.SystemClock.elapsedRealtime() - startMs)
        if (remaining > 0L) delay(remaining)
        items = loadedItems
    }

    val grouping = selectedGrouping
    if (grouping == null) {
        PhrasalModeMenu(
            onSelect = { selectedGrouping = it },
            onBack = onBack
        )
        return
    }

    val loadedItems = items
    if (loadedItems == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LabColors.Canvas),
            contentAlignment = Alignment.Center
        ) {
            DakotaLoadingIndicator(speed = 1.5f)
        }
        return
    }
    val current = loadedItems.getOrNull(itemIndex)
    val scope = rememberCoroutineScope()

    var isFavorite by remember(current?.id) { mutableStateOf(false) }
    LaunchedEffect(current?.id, rustBridge) {
        val verbId = current?.id ?: return@LaunchedEffect
        isFavorite = withContext(Dispatchers.IO) {
            rustBridge.favorites(ItemType.PHRASAL).any { it.itemId == verbId }
        }
    }
    var isCompleted by remember(current?.id, itemIndex) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    onClick = { selectedGrouping = null }
                )
                Text(
                    text = grouping.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LabColors.InkPrimary
                )
                CircleIconButton(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) LabColors.Purple else LabColors.InkPrimary,
                    onClick = {
                        current?.let { verb ->
                            isFavorite = !isFavorite
                            scope.launch(Dispatchers.IO) {
                                val actual = rustBridge.toggleFavorite(ItemType.PHRASAL, verb.id)
                                withContext(Dispatchers.Main) { isFavorite = actual }
                            }
                        }
                    }
                )
            }

            if (grouping == PhrasalGrouping.LEVEL || grouping == PhrasalGrouping.PARTICLE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (grouping) {
                        PhrasalGrouping.LEVEL -> {
                            for (status in levels) {
                                TealFilterChip(
                                    label = "L${status.level.id}",
                                    selected = selectedLevel == status.level.id,
                                    enabled = status.isUnlocked,
                                    onClick = { selectedLevel = status.level.id }
                                )
                            }
                        }
                        PhrasalGrouping.PARTICLE -> {
                            for (particle in particles) {
                                TealFilterChip(
                                    label = particle,
                                    selected = selectedParticle == particle,
                                    onClick = { selectedParticle = particle }
                                )
                            }
                        }
                        PhrasalGrouping.BASE_VERB -> Unit
                    }
                }
            }

            if (current != null) {
                PhrasalGameCard(
                    verb = current,
                    itemIndex = itemIndex,
                    totalItems = loadedItems.size,
                    isCompleted = isCompleted,
                    onCompletedChange = { isCompleted = it },
                    onNextVerb = {
                        if (loadedItems.isNotEmpty()) {
                            if (itemIndex + 1 >= loadedItems.size) {
                                items = loadedItems.shuffled()
                                itemIndex = 0
                                isCompleted = false
                            } else {
                                itemIndex += 1
                            }
                        }
                    },
                    rustBridge = rustBridge,
                    tts = tts,
                    imagesDir = imagesDir
                )
            } else {
                Text(
                    text = "No phrasal verbs match this filter.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = LabColors.InkSecondary
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun PhrasalModeMenu(
    onSelect: (PhrasalGrouping) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Canvas)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Back",
                onClick = onBack
            )
            Text(
                text = "Phrasal Verbs",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LabColors.InkPrimary
            )
        }

        Text(
            text = "Choose how you want to practice",
            style = MaterialTheme.typography.bodyMedium,
            color = LabColors.InkSecondary
        )

        for (mode in PhrasalGrouping.entries) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = LabColors.CardWhite,
                border = BorderStroke(1.dp, LabColors.BorderSubtle),
                onClick = { onSelect(mode) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LabColors.InkPrimary
                        )
                        Text(
                            text = mode.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabColors.InkSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = LabColors.InkSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhrasalGameCard(
    verb: PhrasalVerb,
    itemIndex: Int,
    totalItems: Int,
    isCompleted: Boolean,
    onCompletedChange: (Boolean) -> Unit,
    onNextVerb: () -> Unit,
    rustBridge: RustBridge,
    tts: TtsManager,
    imagesDir: File
) {
    var chosenTiles by remember(verb.id, itemIndex) { mutableStateOf<List<LetterTile>>(emptyList()) }
    var mistakes by remember(verb.id, itemIndex) { mutableIntStateOf(0) }
    var wrongFlashCount by remember(verb.id, itemIndex) { mutableIntStateOf(0) }
    var isWrongFlash by remember(verb.id, itemIndex) { mutableStateOf(false) }
    var showExample by remember(verb.id, itemIndex) { mutableStateOf(false) }

    val expectedCompact = remember(verb.fullForm) { verb.fullForm.replace(" ", "").lowercase() }
    val scrambled = remember(verb.id, itemIndex) {
        rustBridge.scramble(verb.fullForm, verb.extraLetters, verb.id.hashCode().toLong().toULong())
    }
    val totalSlots = remember(scrambled) { scrambled.wordLengths.sumOf { it.toInt() } }
    val selectedLetters = remember(chosenTiles) { chosenTiles.map { it.ch } }
    val usedIndices = remember(chosenTiles) { chosenTiles.map { it.index }.toSet() }
    val isComplete = chosenTiles.size == totalSlots && totalSlots > 0

    LaunchedEffect(wrongFlashCount) {
        if (wrongFlashCount > 0) {
            isWrongFlash = true
            delay(320L)
            isWrongFlash = false
        }
    }

    LaunchedEffect(verb.id, itemIndex, isComplete) {
        if (isComplete && !isCompleted) {
            tts.speak(verb.fullForm)
            val quality: UByte = if (mistakes == 0) 4u else 3u
            withContext(Dispatchers.IO) {
                rustBridge.recordReview(ItemType.PHRASAL, verb.id, quality, 0L)
            }
            onCompletedChange(true)
        }
    }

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

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = LabColors.CardWhite,
        border = BorderStroke(1.dp, LabColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SegmentedProgressBar(
                    total = totalItems,
                    currentIndex = itemIndex,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${itemIndex + 1}/$totalItems",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LabColors.InkSecondary
                )
            }

            LocalWebpGuideImage(
                imagesDir = imagesDir,
                relativePath = verb.imagePath,
                hintLabel = verb.meaningEs
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LabColors.PillSurface, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Quick reference",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = LabColors.InkPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetaTag(separabilityLabel)
                        MetaTag(formalityLabel)
                    }
                    Text(
                        text = "Simple equivalent: ${verb.simpleEquivalent}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabColors.InkSecondary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LabColors.CardWhite,
                    border = BorderStroke(1.dp, LabColors.BorderSubtle),
                    onClick = { tts.speak(verb.fullForm) }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Audio",
                            tint = LabColors.InkPrimary
                        )
                        Text(
                            text = "Audio",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = LabColors.InkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            WordSlotsRow(
                wordLengths = scrambled.wordLengths,
                selectedLetters = selectedLetters,
                isComplete = isComplete,
                isWrongFlash = isWrongFlash
            )

            ScrambledLetterPad(
                tiles = scrambled.tiles,
                usedIndices = usedIndices,
                enabled = !isComplete,
                onTileClick = { tile ->
                    if (!isComplete && chosenTiles.size < totalSlots) {
                        val expectedChar = expectedCompact.getOrNull(chosenTiles.size)?.toString()
                        if (expectedChar != null && tile.ch.equals(expectedChar, ignoreCase = true)) {
                            chosenTiles = chosenTiles + tile
                            isWrongFlash = false
                        } else {
                            mistakes += 1
                            wrongFlashCount += 1
                        }
                    }
                }
            )

            ExampleDisclosure(
                label = "usage",
                sentenceEn = verb.exampleEn,
                expanded = showExample,
                onToggle = { showExample = !showExample },
                onSpeak = { tts.speak(verb.exampleEn) }
            )

            if (isCompleted) {
                Button(
                    onClick = onNextVerb,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LabColors.LimeButton,
                        contentColor = LabColors.InkPrimary
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Continue",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaTag(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = LabColors.CardWhite
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = LabColors.InkPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
