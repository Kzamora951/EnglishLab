package com.kzamora.englishlab.ui.screens.irregular

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.kzamora.englishlab.ui.components.LocalWebpGuideImage
import com.kzamora.englishlab.ui.components.MissingEngineNotice
import com.kzamora.englishlab.ui.components.PracticeStepper
import com.kzamora.englishlab.ui.components.ScrambledLetterPad
import com.kzamora.englishlab.ui.components.SegmentedProgressBar
import com.kzamora.englishlab.ui.components.SoftPillButton
import com.kzamora.englishlab.ui.components.TealFilterChip
import com.kzamora.englishlab.ui.components.TtsActionButton
import com.kzamora.englishlab.ui.components.WordSlotsRow
import com.kzamora.englishlab.ui.game.WordSpellingState
import com.kzamora.englishlab.ui.navigation.simpleViewModelFactory
import com.kzamora.englishlab.ui.theme.LabColors
import kotlinx.coroutines.delay
import uniffi.englishlab_core.IrregularVerb
import java.io.File

private enum class TriadStage(val label: String, val shortLabel: String) {
    BASE("Simple Present", "Present"),
    PAST("Simple Past", "Past"),
    PARTICIPLE("Past Participle", "Perfect")
}

@Composable
fun IrregularScreen(
    repository: StudyRepository?,
    tts: TtsManager,
    imagesDir: File,
    onBack: () -> Unit
) {
    if (repository == null) {
        MissingEngineNotice("Irregular Verbs", onBack)
        return
    }

    val viewModel: IrregularViewModel = viewModel(
        factory = simpleViewModelFactory { IrregularViewModel(repository) }
    )
    val uiState by viewModel.uiState.collectAsState()

    if (uiState.isLoading) {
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

    val currentVerb = uiState.verbs.getOrNull(uiState.verbIndex)

    if (currentVerb == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LabColors.Canvas)
                .statusBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Back",
                onClick = onBack
            )
            Text(
                text = "No verbs are available for this level.",
                style = MaterialTheme.typography.bodyLarge,
                color = LabColors.InkSecondary
            )
        }
        return
    }

    IrregularTriadContent(
        verb = currentVerb,
        verbIndex = uiState.verbIndex,
        totalVerbs = uiState.verbs.size,
        levels = uiState.levels.map { it.level.id to it.isUnlocked },
        selectedLevelId = uiState.selectedLevelId,
        onSelectLevel = { viewModel.selectLevel(it) },
        isFavorite = uiState.favoriteIds.contains(currentVerb.id),
        onToggleFavorite = { viewModel.toggleFavorite(currentVerb.id) },
        onRecordReview = { quality -> viewModel.recordReview(currentVerb.id, quality) },
        scramble = { target, extra, seed -> viewModel.scramble(target, extra, seed) },
        tts = tts,
        imagesDir = imagesDir,
        onBack = onBack,
        onNextVerb = { viewModel.nextVerb() }
    )
}

@Composable
private fun IrregularTriadContent(
    verb: IrregularVerb,
    verbIndex: Int,
    totalVerbs: Int,
    levels: List<Pair<Int, Boolean>>,
    selectedLevelId: Int,
    onSelectLevel: (Int) -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRecordReview: (UByte) -> Unit,
    scramble: (String, String, ULong) -> uniffi.englishlab_core.ScrambledWord,
    tts: TtsManager,
    imagesDir: File,
    onBack: () -> Unit,
    onNextVerb: () -> Unit
) {
    var stage by remember(verb.id, verbIndex) { mutableStateOf(TriadStage.BASE) }
    var triadCompleted by remember(verb.id, verbIndex) { mutableStateOf(false) }
    var totalMistakes by remember(verb.id, verbIndex) { mutableStateOf(0) }
    var isWrongFlash by remember(verb.id, verbIndex, stage) { mutableStateOf(false) }

    val targetWord = when (stage) {
        TriadStage.BASE -> verb.baseForm
        TriadStage.PAST -> verb.pastSimple
        TriadStage.PARTICIPLE -> verb.pastParticiple
    }
    var spelling by remember(verb.id, verbIndex, stage) {
        val seed = (verb.id.hashCode().toLong() * 31L + stage.ordinal.toLong()).toULong()
        mutableStateOf(
            WordSpellingState.fromScrambled(targetWord, scramble(targetWord, verb.extraLetters, seed))
        )
    }

    LaunchedEffect(spelling.wrongFlashCount) {
        if (spelling.wrongFlashCount > 0) {
            isWrongFlash = true
            delay(320L)
            isWrongFlash = false
        }
    }

    LaunchedEffect(verb.id, verbIndex, stage, spelling.isComplete) {
        if (spelling.isComplete && !triadCompleted) {
            tts.speak(targetWord)
            if (stage == TriadStage.PARTICIPLE) {
                val quality: UByte = if (totalMistakes == 0) 5u else 3u
                onRecordReview(quality)
            }
            delay(300L)
            when (stage) {
                TriadStage.BASE -> stage = TriadStage.PAST
                TriadStage.PAST -> stage = TriadStage.PARTICIPLE
                TriadStage.PARTICIPLE -> triadCompleted = true
            }
        }
    }

    val completedStages = remember(stage, spelling.isComplete, triadCompleted) {
        if (triadCompleted) {
            setOf(0, 1, 2)
        } else {
            val set = mutableSetOf<Int>()
            for (i in 0 until stage.ordinal) set.add(i)
            if (spelling.isComplete) set.add(stage.ordinal)
            set
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    onClick = onBack
                )
                PracticeStepper(
                    steps = TriadStage.entries.map { it.shortLabel },
                    activeIndex = if (triadCompleted) -1 else stage.ordinal,
                    completedIndices = completedStages
                )
                CircleIconButton(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) LabColors.Purple else LabColors.InkPrimary,
                    onClick = onToggleFavorite
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for ((levelId, isUnlocked) in levels) {
                    TealFilterChip(
                        label = "Level $levelId",
                        selected = selectedLevelId == levelId,
                        enabled = isUnlocked,
                        onClick = { onSelectLevel(levelId) }
                    )
                }
            }

            if (!triadCompleted) {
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
                                total = totalVerbs,
                                currentIndex = verbIndex,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${verbIndex + 1}/$totalVerbs",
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

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = verb.meaningEs,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = LabColors.InkPrimary
                            )
                            Text(
                                text = "Spell the ${stage.label.lowercase()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabColors.InkSecondary
                            )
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
                                if (next.mistakes > spelling.mistakes) {
                                    totalMistakes += 1
                                } else {
                                    isWrongFlash = false
                                }
                                spelling = next
                            }
                        )

                        TtsActionButton(
                            label = "Audio",
                            onClick = { tts.speak(targetWord) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = LabColors.CardWhite,
                    border = BorderStroke(1.dp, LabColors.BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SegmentedProgressBar(
                                total = totalVerbs,
                                currentIndex = verbIndex,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${verbIndex + 1}/$totalVerbs",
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

                        Text(
                            text = verb.meaningEs,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LabColors.InkPrimary
                        )
                    }
                }

                TenseSummaryCard(
                    tenseLabel = "Simple Present",
                    word = verb.baseForm,
                    exampleEn = verb.exampleBase,
                    onSpeakWord = { tts.speak(verb.baseForm) },
                    onSpeakExample = { tts.speak(verb.exampleBase) }
                )
                TenseSummaryCard(
                    tenseLabel = "Simple Past",
                    word = verb.pastSimple,
                    exampleEn = verb.examplePast,
                    onSpeakWord = { tts.speak(verb.pastSimple) },
                    onSpeakExample = { tts.speak(verb.examplePast) }
                )
                TenseSummaryCard(
                    tenseLabel = "Past Participle",
                    word = verb.pastParticiple,
                    exampleEn = verb.exampleParticiple,
                    onSpeakWord = { tts.speak(verb.pastParticiple) },
                    onSpeakExample = { tts.speak(verb.exampleParticiple) }
                )

                Spacer(modifier = Modifier.height(96.dp))
            }
        }

        if (triadCompleted) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                color = LabColors.Canvas.copy(alpha = 0.96f)
            ) {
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
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .height(52.dp)
                ) {
                    Text(
                        text = "Next word",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TenseSummaryCard(
    tenseLabel: String,
    word: String,
    exampleEn: String,
    onSpeakWord: () -> Unit,
    onSpeakExample: () -> Unit
) {
    var showExample by remember(word, tenseLabel) { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = LabColors.CardWhite,
        border = BorderStroke(1.dp, LabColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onSpeakWord)
                        .padding(end = 10.dp)
                ) {
                    Text(
                        text = tenseLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = LabColors.InkSecondary
                    )
                    Text(
                        text = word,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = LabColors.InkPrimary
                    )
                }
                SoftPillButton(
                    label = if (showExample) "Hide" else "Example",
                    onClick = { showExample = !showExample }
                )
            }

            if (showExample) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LabColors.PillSurface, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = exampleEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabColors.InkPrimary
                    )
                    TtsActionButton(
                        label = "Listen",
                        onClick = onSpeakExample,
                        containerColor = LabColors.CardWhite,
                        contentColor = LabColors.InkPrimary
                    )
                }
            }
        }
    }
}
