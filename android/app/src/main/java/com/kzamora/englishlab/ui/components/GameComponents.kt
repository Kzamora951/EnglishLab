package com.kzamora.englishlab.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.kzamora.englishlab.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kzamora.englishlab.ui.theme.LabColors
import uniffi.englishlab_core.LetterTile
import java.io.File

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LabColors.InkPrimary,
    containerColor: Color = LabColors.CardWhite
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, LabColors.BorderSubtle),
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun SoftPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = LabColors.PillSurface,
            contentColor = LabColors.InkPrimary
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun PracticeStepper(
    steps: List<String>,
    activeIndex: Int,
    completedIndices: Set<Int>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.Center
    ) {
        steps.forEachIndexed { index, label ->
            val isActive = index == activeIndex
            val isDone = completedIndices.contains(index) && !isActive
            val bgColor = when {
                isActive -> LabColors.Purple
                isDone -> LabColors.LimeStep
                else -> LabColors.BorderSubtle
            }
            val fgColor = when {
                isActive -> Color.White
                isDone -> LabColors.InkPrimary
                else -> LabColors.InkSecondary
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fgColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) LabColors.InkPrimary else LabColors.InkSecondary,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }

            if (index < steps.lastIndex) {
                Box(
                    modifier = Modifier
                        .padding(top = 13.dp, start = 6.dp, end = 6.dp)
                        .width(22.dp)
                        .height(2.dp)
                        .background(LabColors.BorderSubtle, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
fun SegmentedProgressBar(
    total: Int,
    currentIndex: Int,
    modifier: Modifier = Modifier
) {
    val safeTotal = total.coerceAtLeast(1)
    val segmentCount = safeTotal.coerceAtMost(12)
    val filledSegments = if (safeTotal <= 12) {
        (currentIndex + 1).coerceIn(1, segmentCount)
    } else {
        (((currentIndex + 1).toFloat() / safeTotal.toFloat()) * segmentCount)
            .toInt()
            .coerceIn(1, segmentCount)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (i in 0 until segmentCount) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (i < filledSegments) LabColors.Purple else LabColors.PillSurface)
            )
        }
    }
}

@Composable
fun TealFilterChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = when {
        !enabled -> LabColors.PillSurface.copy(alpha = 0.6f)
        selected -> LabColors.TealSoft
        else -> LabColors.CardWhite
    }
    val borderColor = when {
        !enabled -> LabColors.BorderSubtle.copy(alpha = 0.5f)
        selected -> LabColors.Teal
        else -> LabColors.BorderSubtle
    }
    val textColor = when {
        !enabled -> LabColors.InkSecondary.copy(alpha = 0.5f)
        selected -> LabColors.Teal
        else -> LabColors.InkPrimary
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(50),
        color = container,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PracticeFeedbackBanner(
    isCorrect: Boolean,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isCorrect) LabColors.LimeBg else LabColors.CoralBg
    val titleColor = if (isCorrect) LabColors.InkPrimary else LabColors.CoralText
    val buttonColor = if (isCorrect) LabColors.LimeButton else LabColors.CoralBorder
    val buttonTextColor = if (isCorrect) LabColors.InkPrimary else Color.White

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = bgColor,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                ),
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isCorrect) LabColors.InkPrimary else LabColors.CoralText
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = buttonTextColor
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private val guideImageCache = LruCache<String, ImageBitmap>(24)

private fun decodeSampledImageBitmap(file: File, reqWidth: Int = 720): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var inSampleSize = 1
    if (bounds.outWidth > reqWidth) {
        val halfWidth = bounds.outWidth / 2
        while (halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    val opts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
    return BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
}

@Composable
fun LocalWebpGuideImage(
    imagesDir: File,
    relativePath: String,
    hintLabel: String,
    modifier: Modifier = Modifier
) {
    val cached = guideImageCache.get(relativePath)
    val bitmap = produceState<ImageBitmap?>(initialValue = cached, imagesDir, relativePath) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            guideImageCache.get(relativePath) ?: File(imagesDir, relativePath)
                .takeIf { it.exists() }
                ?.let { decodeSampledImageBitmap(it) }
                ?.also { guideImageCache.put(relativePath, it) }
        }
    }.value

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp),
        shape = RoundedCornerShape(18.dp),
        color = LabColors.PillSurface,
        border = BorderStroke(1.dp, LabColors.BorderSubtle)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = hintLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = hintLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LabColors.InkPrimary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordSlotsRow(
    wordLengths: List<UInt>,
    selectedLetters: List<String>,
    isComplete: Boolean,
    isWrongFlash: Boolean,
    modifier: Modifier = Modifier
) {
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
                    val isFilled = letter.isNotEmpty()
                    val bgColor = when {
                        isWrongFlash -> LabColors.CoralBg
                        isComplete -> LabColors.LimeBg
                        isFilled -> LabColors.CardWhite
                        else -> LabColors.PillSurface
                    }
                    val borderColor = when {
                        isWrongFlash -> LabColors.CoralBorder
                        isComplete -> LabColors.LimeBorder
                        isFilled -> LabColors.Purple
                        else -> LabColors.BorderSubtle
                    }
                    val borderWidth = if (isWrongFlash) 2.dp else 1.5.dp

                    Surface(
                        modifier = Modifier.size(width = 36.dp, height = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(borderWidth, borderColor),
                        color = bgColor
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = letter.uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isWrongFlash && !isFilled) LabColors.CoralText else LabColors.InkPrimary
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
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (tile in tiles) {
            val used = usedIndices.contains(tile.index)
            OutlinedButton(
                onClick = { onTileClick(tile) },
                enabled = enabled && !used,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (used) LabColors.BorderSubtle.copy(alpha = 0.4f) else LabColors.BorderSubtle
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (used) LabColors.PillSurface.copy(alpha = 0.5f) else LabColors.CardWhite,
                    contentColor = LabColors.InkPrimary,
                    disabledContainerColor = LabColors.PillSurface.copy(alpha = 0.5f),
                    disabledContentColor = LabColors.InkSecondary.copy(alpha = 0.4f)
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(46.dp)
            ) {
                Text(
                    text = tile.ch.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ExampleDisclosure(
    label: String,
    sentenceEn: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSpeak: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = LabColors.CardWhite,
        border = BorderStroke(1.dp, LabColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Example ($label)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = LabColors.InkPrimary
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Hide" else "Show",
                    tint = LabColors.InkSecondary
                )
            }
            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = sentenceEn,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = LabColors.InkPrimary
                    )
                    TtsActionButton(
                        label = "Listen to example",
                        onClick = onSpeak
                    )
                }
            }
        }
    }
}

@Composable
fun TtsActionButton(
    label: String = "Listen",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = LabColors.PillSurface,
    contentColor: Color = LabColors.InkPrimary
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        modifier = modifier.height(44.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

private const val DAKOTA_SHEET_COLS = 7
private const val DAKOTA_SHEET_ROWS = 2
private const val DAKOTA_FRAME_COUNT = 14
private const val DAKOTA_BASE_FRAME_MS = 100f
// 14 frames * 100ms / 1.5x = ~933ms for one full bark cycle
const val DAKOTA_MIN_LOADING_MS = 940L

private var cachedDakotaSheet: ImageBitmap? = null

suspend fun preloadDakotaLoadingSheet(context: android.content.Context) {
    if (cachedDakotaSheet != null) return
    val decoded = withContext(Dispatchers.IO) {
        BitmapFactory.decodeResource(
            context.resources,
            R.drawable.dakota_barking_sheet
        )?.asImageBitmap()
    }
    if (decoded != null) {
        cachedDakotaSheet = decoded
    }
}

@Composable
fun DakotaLoadingIndicator(
    modifier: Modifier = Modifier,
    speed: Float = 1.5f,
    label: String = "Loading..."
) {
    val context = LocalContext.current.applicationContext
    val sheet = produceState<ImageBitmap?>(initialValue = cachedDakotaSheet) {
        if (value == null) {
            preloadDakotaLoadingSheet(context)
            value = cachedDakotaSheet
        }
    }.value

    if (sheet == null) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(color = LabColors.Teal)
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = LabColors.InkSecondary
                )
            }
        }
        return
    }

    var frameIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(sheet, speed) {
        if (sheet == null) return@LaunchedEffect
        frameIndex = 0
        val frameDurationMs = DAKOTA_BASE_FRAME_MS / speed.coerceAtLeast(0.1f)
        val startNanos = withFrameNanos { it }
        while (true) {
            val nowNanos = withFrameNanos { it }
            val elapsedMs = (nowNanos - startNanos) / 1_000_000f
            frameIndex = (elapsedMs / frameDurationMs).toInt() % DAKOTA_FRAME_COUNT
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width(220.dp)
                .aspectRatio(16f / 9f)
        ) {
            val frameW = sheet.width / DAKOTA_SHEET_COLS
            val frameH = sheet.height / DAKOTA_SHEET_ROWS
            val col = frameIndex % DAKOTA_SHEET_COLS
            val row = frameIndex / DAKOTA_SHEET_COLS
            drawImage(
                image = sheet,
                srcOffset = IntOffset(col * frameW, row * frameH),
                srcSize = IntSize(frameW, frameH),
                dstSize = IntSize(size.width.toInt(), size.height.toInt())
            )
        }
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = LabColors.InkSecondary
            )
        }
    }
}
