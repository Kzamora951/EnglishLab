package com.kzamora.englishlab.ui.screens.dictionary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import uniffi.englishlab_core.SearchResult
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.TtsManager
import com.kzamora.englishlab.ui.components.TealFilterChip
import com.kzamora.englishlab.ui.components.TtsActionButton
import com.kzamora.englishlab.ui.screens.irregular.MissingEngineNotice
import com.kzamora.englishlab.ui.theme.LabColors
import uniffi.englishlab_core.ItemType

private enum class DictionaryFilter(val label: String) {
    ALL("All"),
    IRREGULAR("Irregulars"),
    PHRASAL("Phrasal verbs")
}

@Composable
fun DictionaryScreen(
    rustBridge: RustBridge?,
    tts: TtsManager,
    onBack: () -> Unit
) {
    if (rustBridge == null) {
        MissingEngineNotice("Offline Dictionary", onBack)
        return
    }

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DictionaryFilter.ALL) }
    var results by remember { mutableStateOf<List<SearchResult>>(emptyList()) }

    LaunchedEffect(query, rustBridge) {
        if (query.isNotBlank()) delay(120L)
        results = withContext(Dispatchers.IO) {
            rustBridge.search(query, 80u)
        }
    }
    val filteredResults = remember(results, filter) {
        when (filter) {
            DictionaryFilter.ALL -> results
            DictionaryFilter.IRREGULAR -> results.filter { it.itemType == ItemType.IRREGULAR }
            DictionaryFilter.PHRASAL -> results.filter { it.itemType == ItemType.PHRASAL }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Canvas)
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Dictionary",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = LabColors.InkPrimary
            )
            Text(
                text = "Search verbs, particles, or definitions offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = LabColors.InkSecondary
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = LabColors.InkSecondary
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = LabColors.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = LabColors.CardWhite,
                unfocusedContainerColor = LabColors.CardWhite,
                focusedBorderColor = LabColors.Teal,
                unfocusedBorderColor = LabColors.BorderSubtle
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (item in DictionaryFilter.entries) {
                TealFilterChip(
                    label = item.label,
                    selected = filter == item,
                    onClick = { filter = item }
                )
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(
                items = filteredResults,
                key = { _, it -> "${it.itemType}_${it.id}" }
            ) { index, item ->
                val isFeatured = index == 0
                val cardBg = if (isFeatured) LabColors.Teal else LabColors.CardWhite
                val titleColor = if (isFeatured) Color.White else LabColors.InkPrimary
                val subtitleColor = if (isFeatured) Color.White.copy(alpha = 0.85f) else LabColors.Teal
                val meaningColor = if (isFeatured) Color.White.copy(alpha = 0.92f) else LabColors.InkPrimary
                val tagColor = if (isFeatured) Color.White.copy(alpha = 0.72f) else LabColors.InkSecondary

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(if (isFeatured) 22.dp else 20.dp),
                    color = cardBg,
                    border = if (isFeatured) null else BorderStroke(1.dp, LabColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.meaningEs,
                                style = MaterialTheme.typography.bodyMedium,
                                color = meaningColor
                            )
                            Text(
                                text = if (item.itemType == ItemType.IRREGULAR) "Irregular" else "Phrasal verb",
                                style = MaterialTheme.typography.labelSmall,
                                color = tagColor
                            )
                        }
                        TtsActionButton(
                            label = "Play",
                            onClick = { tts.speak(item.title) },
                            containerColor = if (isFeatured) Color.White.copy(alpha = 0.22f) else LabColors.TealSoft,
                            contentColor = if (isFeatured) Color.White else LabColors.Teal
                        )
                    }
                }
            }
        }
    }
}
