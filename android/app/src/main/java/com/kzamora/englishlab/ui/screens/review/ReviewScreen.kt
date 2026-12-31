package com.kzamora.englishlab.ui.screens.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import uniffi.englishlab_core.ItemProgress
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.ui.components.DAKOTA_MIN_LOADING_MS
import com.kzamora.englishlab.ui.components.DakotaLoadingIndicator
import com.kzamora.englishlab.ui.screens.irregular.MissingEngineNotice
import com.kzamora.englishlab.ui.theme.LabColors
import uniffi.englishlab_core.ItemType

@Composable
fun ReviewScreen(
    rustBridge: RustBridge?,
    onBack: () -> Unit
) {
    if (rustBridge == null) {
        MissingEngineNotice("Review & Favorites", onBack)
        return
    }

    var favorites by remember { mutableStateOf<List<ItemProgress>>(emptyList()) }
    var dueAll by remember { mutableStateOf<List<ItemProgress>>(emptyList()) }
    var isLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(rustBridge) {
        val startMs = android.os.SystemClock.elapsedRealtime()
        val loaded = withContext(Dispatchers.IO) {
            val favs = rustBridge.favorites()
            val due = rustBridge.dueItems(ItemType.IRREGULAR, 30u) +
                rustBridge.dueItems(ItemType.PHRASAL, 30u)
            favs to due
        }
        val remaining = DAKOTA_MIN_LOADING_MS - (android.os.SystemClock.elapsedRealtime() - startMs)
        if (remaining > 0L) delay(remaining)
        favorites = loaded.first
        dueAll = loaded.second
        isLoaded = true
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showTip by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Canvas)
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Review & Favorites",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = LabColors.InkPrimary
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = LabColors.PillSurface
            ) {
                Text(
                    text = "Due: ${dueAll.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LabColors.InkPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        if (showTip) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = LabColors.CardWhite,
                border = BorderStroke(1.dp, LabColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = LabColors.Purple,
                                    fontWeight = FontWeight.Bold
                                )
                            ) {
                                append("Study Tip: ")
                            }
                            append("Reviewing due verbs regularly strengthens long-term memory.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LabColors.InkPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp)
                    )
                    IconButton(
                        onClick = { showTip = false },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close tip",
                            tint = LabColors.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            UnderlineTab(
                label = "Due (${dueAll.size})",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f)
            )
            UnderlineTab(
                label = "Favorites (${favorites.size})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (!isLoaded) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        DakotaLoadingIndicator(speed = 1.5f)
                    }
                }
            } else if (selectedTab == 0) {
                if (dueAll.isEmpty()) {
                    item {
                        EmptyStateCard("No SRS reviews due right now.")
                    }
                } else {
                    items(dueAll, key = { "due_${it.itemType}_${it.itemId}" }) { prog ->
                        ExpandableReviewCard(
                            title = prog.itemId,
                            typeLabel = if (prog.itemType == ItemType.IRREGULAR) "Irregular" else "Phrasal verb",
                            details = "Correct: ${prog.correctCount}  •  Wrong: ${prog.wrongCount}  •  Interval: ${prog.intervalDays}d"
                        )
                    }
                }
            } else {
                if (favorites.isEmpty()) {
                    item {
                        EmptyStateCard("You have not saved any favorites yet.")
                    }
                } else {
                    items(favorites, key = { "fav_${it.itemType}_${it.itemId}" }) { fav ->
                        ExpandableReviewCard(
                            title = fav.itemId,
                            typeLabel = if (fav.itemType == ItemType.IRREGULAR) "Irregular" else "Phrasal verb",
                            details = "Saved in your quick practice list."
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnderlineTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) LabColors.InkPrimary else LabColors.InkSecondary,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) LabColors.Purple else LabColors.BorderSubtle)
        )
    }
}

@Composable
private fun ExpandableReviewCard(
    title: String,
    typeLabel: String,
    details: String
) {
    var expanded by remember(title, typeLabel) { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(20.dp),
        color = LabColors.CardWhite,
        border = BorderStroke(1.dp, LabColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LabColors.InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = LabColors.PillSurface
                    ) {
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = LabColors.InkSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = LabColors.InkSecondary
                )
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabColors.InkSecondary
                )
            }
        }
    }
}

@Composable
private fun EmptyStateCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = LabColors.CardWhite,
        border = BorderStroke(1.dp, LabColors.BorderSubtle)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = LabColors.InkSecondary,
            modifier = Modifier.padding(20.dp)
        )
    }
}
