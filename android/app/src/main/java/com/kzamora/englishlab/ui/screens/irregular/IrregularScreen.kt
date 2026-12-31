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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.TtsManager
import com.kzamora.englishlab.ui.components.CircleIconButton
import com.kzamora.englishlab.ui.components.DAKOTA_MIN_LOADING_MS
import com.kzamora.englishlab.ui.components.DakotaLoadingIndicator
import com.kzamora.englishlab.ui.components.LocalWebpGuideImage
import com.kzamora.englishlab.ui.components.PracticeStepper
import com.kzamora.englishlab.ui.components.ScrambledLetterPad
import com.kzamora.englishlab.ui.components.SegmentedProgressBar
import com.kzamora.englishlab.ui.components.SoftPillButton
import com.kzamora.englishlab.ui.components.TealFilterChip
import com.kzamora.englishlab.ui.components.TtsActionButton
import com.kzamora.englishlab.ui.components.WordSlotsRow
import com.kzamora.englishlab.ui.theme.LabColors
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.englishlab_core.IrregularVerb
import uniffi.englishlab_core.ItemType
import uniffi.englishlab_core.LetterTile
import uniffi.englishlab_core.LevelStatus
import java.io.File

private enum class TriadStage(val label: String, val shortLabel: String) {
    BASE("Simple Present", "Present"),
    PAST("Simple Past", "Past"),
    PARTICIPLE("Past Participle", "Perfect")
}

@Composable
fun IrregularScreen(
    rustBridge: RustBridge?,
    tts: TtsManager,
    imagesDir: File,
    onBack: () -> Unit
) {
    if (rustBridge == null) {
        MissingEngineNotice("Irregular Verbs", onBack)
        return
    }

    var levels by remember { mutableStateOf<List<LevelStatus>>(emptyList()) }
    var selectedLevelId by remember { mutableIntStateOf(1) }
    var loadedLevelId by remember { mutableStateOf<Int?>(null) }
    var verbs by remember { mutableStateOf<List<IrregularVerb>?>(null) }
    var verbIndex by remember(selectedLevelId) { mutableIntStateOf(0) }

    LaunchedEffect(rustBridge) {
        val startMs = android.os.SystemClock.elapsedRealtime()
        val loaded = withContext(Dispatchers.IO) {
            val levelStatuses = rustBridge.levelStatuses(ItemType.IRREGULAR)
            val initialLevelId = levelStatuses.firstOrNull()?.level?.id ?: 1
            val initialVerbs = rustBridge.irregularVerbsByLevel(initialLevelId).shuffled()
            Triple(levelStatuses, initialLevelId, initialVerbs)
        }
        val remaining = DAKOTA_MIN_LOADING_MS - (android.os.SystemClock.elapsedRealtime() - startMs)
        if (remaining > 0L) delay(remaining)
        levels = loaded.first
        selectedLevelId = loaded.second
        loadedLevelId = loaded.second
        verbs = loaded.third
    }

    LaunchedEffect(rustBridge, selectedLevelId) {
        if (loadedLevelId == null || loadedLevelId == selectedLevelId) return@LaunchedEffect
        verbs = null
        val loadedVerbs = withContext(Dispatchers.IO) {
            rustBridge.irregularVerbsByLevel(selectedLevelId).shuffled()
        }
        verbs = loadedVerbs
        loadedLevelId = selectedLevelId
    }

    val loadedVerbs = verbs
    if (loadedVerbs == null) {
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

    val currentVerb = loadedVerbs.getOrNull(verbIndex)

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
        verbIndex = verbIndex,
        totalVerbs = loadedVerbs.size,
        levels = levels.map { it.level.id to it.isUnlocked },
        selectedLevelId = selectedLevelId,
        onSelectLevel = { selectedLevelId = it },
        rustBridge = rustBridge,
        tts = tts,
        imagesDir = imagesDir,
        onBack = onBack,
        onNextVerb = {
            if (loadedVerbs.isNotEmpty()) {
                if (verbIndex + 1 >= loadedVerbs.size) {
                    verbs = loadedVerbs.shuffled()
                    verbIndex = 0
                } else {
                    verbIndex += 1
                }
            }
        }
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
    rustBridge: RustBridge,
    tts: TtsManager,
    imagesDir: File,
    onBack: () -> Unit,
    onNextVerb: () -> Unit
) {
    var stage by remember(verb.id, verbIndex) { mutableStateOf(TriadStage.BASE) }
    var triadCompleted by remember(verb.id, verbIndex) { mutableStateOf(false) }
    var mistakes by remember(verb.id, verbIndex) { mutableIntStateOf(0) }
    var chosenTiles by remember(verb.id, verbIndex, stage) { mutableStateOf<List<LetterTile>>(emptyList()) }
    var wrongFlashCount by remember(verb.id, verbIndex, stage) { mutableIntStateOf(0) }
    var isWrongFlash by remember(verb.id, verbIndex, stage) { mutableStateOf(false) }
    var isFavorite by remember(verb.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(verb.id, rustBridge) {
        isFavorite = withContext(Dispatchers.IO) {
            rustBridge.favorites(ItemType.IRREGULAR).any { it.itemId == verb.id }
        }
    }

    val targetWord = when (stage) {
        TriadStage.BASE -> verb.baseForm
        TriadStage.PAST -> verb.pastSimple
        TriadStage.PARTICIPLE -> verb.pastParticiple
    }
    val expectedCompact = remember(targetWord) { targetWord.replace(" ", "").lowercase() }

    val scrambled = remember(verb.id, verbIndex, stage) {
        val seed = (verb.id.hashCode().toLong() * 31L + stage.ordinal.toLong()).toULong()
        rustBridge.scramble(targetWord, verb.extraLetters, seed)
    }
    val totalSlots = remember(scrambled) { scrambled.wordLengths.sumOf { it.toInt() } }
    val selectedLetters = remember(chosenTiles) { chosenTiles.map { it.ch } }
    val usedIndices = remember(chosenTiles) { chosenTiles.map { it.index }.toSet() }
    val isStageComplete = chosenTiles.size == totalSlots && totalSlots > 0

    LaunchedEffect(wrongFlashCount) {
        if (wrongFlashCount > 0) {
            isWrongFlash = true
            delay(320L)
            isWrongFlash = false
        }
    }

    LaunchedEffect(verb.id, verbIndex, stage, isStageComplete) {
        if (isStageComplete && !triadCompleted) {
            tts.speak(targetWord)
            if (stage == TriadStage.PARTICIPLE) {
                val quality: UByte = if (mistakes == 0) 5u else 3u
                scope.launch(Dispatchers.IO) {
                    rustBridge.recordReview(ItemType.IRREGULAR, verb.id, quality, 0L)
                }
            }
            delay(300L)
            when (stage) {
                TriadStage.BASE -> stage = TriadStage.PAST
                TriadStage.PAST -> stage = TriadStage.PARTICIPLE
                TriadStage.PARTICIPLE -> triadCompleted = true
            }
        }
    }

    val completedStages = remember(stage, isStageComplete, triadCompleted) {
        if (triadCompleted) {
            setOf(0, 1, 2)
        } else {
            val set = mutableSetOf<Int>()
            for (i in 0 until stage.ordinal) set.add(i)
            if (isStageComplete) set.add(stage.ordinal)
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
                    onClick = {
                        isFavorite = !isFavorite
                        scope.launch(Dispatchers.IO) {
                            val actual = rustBridge.toggleFavorite(ItemType.IRREGULAR, verb.id)
                            withContext(Dispatchers.Main) { isFavorite = actual }
                        }
                    }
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
                            wordLengths = scrambled.wordLengths,
                            selectedLetters = selectedLetters,
                            isComplete = isStageComplete,
                            isWrongFlash = isWrongFlash
                        )

                        ScrambledLetterPad(
                            tiles = scrambled.tiles,
                            usedIndices = usedIndices,
                            enabled = !isStageComplete,
                            onTileClick = { tile ->
                                if (!isStageComplete && chosenTiles.size < totalSlots) {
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

@Composable
internal fun MissingEngineNotice(title: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Canvas)
            .statusBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = LabColors.CardWhite,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = LabColors.InkPrimary
                )
                Text(
                    text = "Build the Rust library first with tools/build_android_rust.ps1 to load local data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabColors.InkSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LabColors.Purple,
                        contentColor = Color.White
                    )
                ) {
                    Text("Go back")
                }
            }
        }
    }
}
