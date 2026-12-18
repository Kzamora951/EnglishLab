package com.kzamora.englishlab.ui.screens.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.ui.screens.irregular.MissingEngineNotice
import uniffi.englishlab_core.ItemType

@Composable
fun ReviewScreen(
    rustBridge: RustBridge?,
    onBack: () -> Unit
) {
    if (rustBridge == null) {
        MissingEngineNotice("Favoritos y Repaso", onBack)
        return
    }

    val favorites = remember { rustBridge.favorites() }
    val dueIrregular = remember { rustBridge.dueItems(ItemType.IRREGULAR, 30u) }
    val duePhrasal = remember { rustBridge.dueItems(ItemType.PHRASAL, 30u) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Favoritos y Repaso",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onBack) { Text("Inicio") }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Text(
                    text = "Pendientes SRS (${dueIrregular.size + duePhrasal.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(dueIrregular + duePhrasal, key = { "due_${it.itemType}_${it.itemId}" }) { prog ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = prog.itemId,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Aciertos: ${prog.correctCount}  |  Fallos: ${prog.wrongCount}  |  Intervalo: ${prog.intervalDays}d",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Favoritos (${favorites.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(favorites, key = { "fav_${it.itemType}_${it.itemId}" }) { fav ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = fav.itemId,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (fav.itemType == ItemType.IRREGULAR) "Verbo irregular" else "Phrasal verb",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
