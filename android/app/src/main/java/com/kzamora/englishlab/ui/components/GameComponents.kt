package com.kzamora.englishlab.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import uniffi.englishlab_core.LetterTile
import java.io.File

@Composable
fun LocalWebpGuideImage(
    imagesDir: File,
    relativePath: String,
    hintLabel: String,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(imagesDir, relativePath) {
        val file = File(imagesDir, relativePath)
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = hintLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = hintLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = relativePath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordSlotsRow(
    wordLengths: List<UInt>,
    selectedLetters: List<String>,
    isCorrect: Boolean?,
    onSlotTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when (isCorrect) {
        true -> MaterialTheme.colorScheme.secondary
        false -> MaterialTheme.colorScheme.error
        null -> MaterialTheme.colorScheme.outline
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        var offset = 0
        for (len in wordLengths) {
            val count = len.toInt()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until count) {
                    val slotIndex = offset + i
                    val letter = selectedLetters.getOrNull(slotIndex).orEmpty()
                    Surface(
                        modifier = Modifier
                            .size(width = 34.dp, height = 42.dp)
                            .clickable(enabled = letter.isNotEmpty()) {
                                onSlotTap(slotIndex)
                            },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, borderColor),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = letter.uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            offset += count
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScrambledLetterPad(
    tiles: List<LetterTile>,
    usedIndices: Set<UInt>,
    onTileClick: (LetterTile) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (tile in tiles) {
                val used = usedIndices.contains(tile.index)
                OutlinedButton(
                    onClick = { onTileClick(tile) },
                    enabled = !used,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                    modifier = Modifier.size(width = 44.dp, height = 44.dp)
                ) {
                    Text(
                        text = tile.ch.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            TextButton(onClick = onUndo, enabled = usedIndices.isNotEmpty()) {
                Text("Deshacer")
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onClear, enabled = usedIndices.isNotEmpty()) {
                Text("Limpiar")
            }
        }
    }
}

@Composable
fun ExampleDisclosure(
    label: String,
    sentenceEn: String,
    sentenceEs: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSpeak: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onToggle) {
            Text(if (expanded) "Ocultar ejemplo ($label)" else "Ver ejemplo ($label)")
        }
        if (expanded) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = sentenceEn,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = sentenceEs,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(onClick = onSpeak) {
                        Text("Escuchar ejemplo")
                    }
                }
            }
        }
    }
}

@Composable
fun TtsActionButton(
    label: String = "Escuchar",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Text(text = label)
    }
}
