package com.kzamora.englishlab.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.ui.components.SoftPillButton
import com.kzamora.englishlab.ui.theme.LabColors
import uniffi.englishlab_core.ItemType

@Composable
fun HomeScreen(
    rustBridge: RustBridge?,
    onOpenIrregular: () -> Unit,
    onOpenPhrasal: () -> Unit,
    onOpenDictionary: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var catalogVersion by remember { mutableStateOf<String?>(null) }
    var dueCount by remember { mutableIntStateOf(0) }
    var favoritesCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(rustBridge) {
        if (rustBridge != null) {
            val loaded = withContext(Dispatchers.IO) {
                val version = runCatching { rustBridge.catalogVersion().toString() }.getOrNull()
                val due = runCatching {
                    rustBridge.dueItems(ItemType.IRREGULAR, 50u).size +
                        rustBridge.dueItems(ItemType.PHRASAL, 50u).size
                }.getOrDefault(0)
                val favs = runCatching { rustBridge.favorites().size }.getOrDefault(0)
                Triple(version, due, favs)
            }
            catalogVersion = loaded.first
            dueCount = loaded.second
            favoritesCount = loaded.third
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Canvas)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hi there!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = LabColors.InkPrimary
                )
                Text(
                    text = "What would you like to practice today?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabColors.InkSecondary
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = LabColors.CardWhite,
                border = BorderStroke(1.dp, LabColors.BorderSubtle)
            ) {
                Text(
                    text = if (catalogVersion != null) "Catalog v$catalogVersion" else "Engine pending",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (catalogVersion != null) LabColors.Purple else LabColors.InkSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HomeGridCard(
                title = "Irregular\nVerbs",
                actionLabel = "Practice",
                icon = Icons.Rounded.Edit,
                badgeBg = LabColors.PurpleSoft,
                iconTint = LabColors.Purple,
                onClick = onOpenIrregular,
                modifier = Modifier.weight(1f)
            )
            HomeGridCard(
                title = "Phrasal\nVerbs",
                actionLabel = "Explore",
                icon = Icons.AutoMirrored.Rounded.List,
                badgeBg = LabColors.TealSoft,
                iconTint = LabColors.Teal,
                onClick = onOpenPhrasal,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HomeGridCard(
                title = "SRS\nReview",
                actionLabel = "$dueCount due",
                icon = Icons.Rounded.Refresh,
                badgeBg = LabColors.LimeBg,
                iconTint = LabColors.InkPrimary,
                onClick = onOpenReview,
                modifier = Modifier.weight(1f)
            )
            HomeGridCard(
                title = "Offline\nDictionary",
                actionLabel = "Search",
                icon = Icons.Rounded.Search,
                badgeBg = LabColors.PurpleSoft,
                iconTint = LabColors.Purple,
                onClick = onOpenDictionary,
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = LabColors.CardWhite,
            border = BorderStroke(1.dp, LabColors.BorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Keep your progress going",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LabColors.InkPrimary
                    )
                    SoftPillButton(
                        label = "See all",
                        onClick = onOpenReview
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatPill(
                        label = "Due for review",
                        value = "$dueCount",
                        modifier = Modifier.weight(1f)
                    )
                    StatPill(
                        label = "Favorites",
                        value = "$favoritesCount",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenSettings),
            shape = RoundedCornerShape(20.dp),
            color = LabColors.CardWhite,
            border = BorderStroke(1.dp, LabColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LabColors.PillSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = LabColors.InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OTA & APK Updates",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = LabColors.InkPrimary
                    )
                    Text(
                        text = "Manage offline content and app versions",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabColors.InkSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(100.dp))
    }
}

@Composable
private fun HomeGridCard(
    title: String,
    actionLabel: String,
    icon: ImageVector,
    badgeBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = LabColors.CardWhite,
        border = BorderStroke(1.dp, LabColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LabColors.InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            SoftPillButton(
                label = actionLabel,
                onClick = onClick,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(LabColors.PillSurface)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = LabColors.InkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LabColors.InkSecondary
        )
    }
}
