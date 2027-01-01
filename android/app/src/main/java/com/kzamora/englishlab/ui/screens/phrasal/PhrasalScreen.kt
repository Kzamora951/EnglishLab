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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kzamora.englishlab.core.TtsManager
import com.kzamora.englishlab.data.StudyRepository
import com.kzamora.englishlab.ui.components.CircleIconButton
import com.kzamora.englishlab.ui.components.DakotaLoadingIndicator
import com.kzamora.englishlab.ui.components.ExampleDisclosure
import com.kzamora.englishlab.ui.components.LocalWebpGuideImage
import com.kzamora.englishlab.ui.components.MissingEngineNotice
import com.kzamora.englishlab.ui.components.ScrambledLetterPad
import com.kzamora.englishlab.ui.components.SegmentedProgressBar
import com.kzamora.englishlab.ui.components.TealFilterChip
import com.kzamora.englishlab.ui.components.WordSlotsRow
import com.kzamora.englishlab.ui.game.WordSpellingState
import com.kzamora.englishlab.ui.navigation.simpleViewModelFactory
import com.kzamora.englishlab.ui.theme.LabColors
import kotlinx.coroutines.delay
import uniffi.englishlab_core.Formality
import uniffi.englishlab_core.PhrasalVerb
import uniffi.englishlab_core.ScrambledWord
import uniffi.englishlab_core.Separability
import java.io.File

@Composable
fun PhrasalScreen(
    repository: StudyRepository?,
    tts: TtsManager,
    imagesDir: File,
    onBack: () -> Unit
) {
    if (repository == null) {
        MissingEngineNotice("Phrasal Verbs", onBack)
        return
    }

    val viewModel: PhrasalViewModel = viewModel(
        factory = simpleViewModelFactory { PhrasalViewModel(repository) }
    )
    val uiState by viewModel.uiState.collectAsState()
    val grouping = uiState.selectedGrouping

    BackHandler(enabled = grouping != null) {
        viewModel.selectGrouping(null)
    }

    if (grouping == null) {
        PhrasalModeMenu(
            onSelect = { viewModel.selectGrouping(it) },
            onBack = onBack
        )
        return
    }

    if (uiState.isLoadingItems) {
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

    val current = uiState.items.getOrNull(uiState.itemIndex)
    val isFavorite = current != null && uiState.favoriteIds.contains(current.id)
    var isCompleted by remember(current?.id, uiState.itemIndex) { mutableStateOf(false) }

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
                    onClick = { viewModel.selectGrouping(null) }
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
                    onClick = { current?.let { viewModel.toggleFavorite(it.id) } }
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
                            for (status in uiState.levels) {
                                TealFilterChip(
                                    label = "L${status.level.id}",
                                    selected = uiState.selectedLevel == status.level.id,
                                    enabled = status.isUnlocked,
                                    onClick = { viewModel.selectLevel(status.level.id) }
                                )
                            }
                        }
                        PhrasalGrouping.PARTICLE -> {
                            for (particle in uiState.particles) {
                                TealFilterChip(
                                    label = particle,
                                    selected = uiState.selectedParticle == particle,
                                    onClick = { viewModel.selectParticle(particle) }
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
                    itemIndex = uiState.itemIndex,
                    totalItems = uiState.items.size,
                    isCompleted = isCompleted,
                    onCompletedChange = { isCompleted = it },
                    onNextVerb = {
                        isCompleted = false
                        viewModel.nextItem()
                    },
                    onRecordReview = { quality -> viewModel.recordReview(current.id, quality) },
                    scramble = { target, extra, seed -> viewModel.scramble(target, extra, seed) },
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
    onRecordReview: (UByte) -> Unit,
    scramble: (String, String, ULong) -> ScrambledWord,
    tts: TtsManager,
    imagesDir: File
) {
    var spelling by remember(verb.id, itemIndex) {
        mutableStateOf(
            WordSpellingState.fromScrambled(
                verb.fullForm,
                scramble(verb.fullForm, verb.extraLetters, verb.id.hashCode().toLong().toULong())
            )
        )
    }
    var isWrongFlash by remember(verb.id, itemIndex) { mutableStateOf(false) }
    var showExample by remember(verb.id, itemIndex) { mutableStateOf(false) }

    LaunchedEffect(spelling.wrongFlashCount) {
        if (spelling.wrongFlashCount > 0) {
            isWrongFlash = true
            delay(320L)
            isWrongFlash = false
        }
    }

    LaunchedEffect(verb.id, itemIndex, spelling.isComplete) {
        if (spelling.isComplete && !isCompleted) {
            tts.speak(verb.fullForm)
            val quality: UByte = if (spelling.mistakes == 0) 4u else 3u
            onRecordReview(quality)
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
                wordLengths = spelling.wordLengths,
                selectedLetters = spelling.selectedLetters,
                isComplete = spelling.isComplete,
                isWrongFlash = isWrongFlash
            )

            ScrambledLetterPad(
                tiles = spelling.tiles,
                usedIndices = spelling.usedIndices,
                enabled = !spelling.isComplete,
                onTileClick = { tile ->
                    val next = spelling.tapTile(tile)
                    if (next.mistakes == spelling.mistakes) {
                        isWrongFlash = false
                    }
                    spelling = next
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
