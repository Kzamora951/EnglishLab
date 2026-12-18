package com.kzamora.englishlab.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.core.RustBridge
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
    val catalogVersion = remember(rustBridge) {
        rustBridge?.let { runCatching { it.catalogVersion().toString() }.getOrNull() }
    }
    val dueCount = remember(rustBridge) {
        rustBridge?.let { bridge ->
            runCatching {
                bridge.dueItems(ItemType.IRREGULAR, 50u).size +
                    bridge.dueItems(ItemType.PHRASAL, 50u).size
            }.getOrDefault(0)
        } ?: 0
    }
    val favoritesCount = remember(rustBridge) {
        rustBridge?.let { runCatching { it.favorites().size }.getOrDefault(0) } ?: 0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "EnglishLab",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Sesiones offline de 10 a 25 minutos para dominar verbos irregulares y phrasal verbs.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (catalogVersion != null) {
                        "Catalogo local v$catalogVersion"
                    } else {
                        "Motor Rust pendiente de compilar (.so)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Pendientes de repaso SRS: $dueCount  |  Favoritos: $favoritesCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ModuleCard(
            title = "Verbos Irregulares",
            description = "55 verbos en 5 niveles con mecanica de triada y ejemplos bajo demanda.",
            actionLabel = "Practicar irregulares",
            onClick = onOpenIrregular
        )

        ModuleCard(
            title = "Phrasal Verbs",
            description = "32 phrasal verbs agrupados por verbo base o particula con ficha tecnica.",
            actionLabel = "Practicar phrasal verbs",
            onClick = onOpenPhrasal
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Herramientas rapidas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = onOpenDictionary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Diccionario global offline")
                }
                OutlinedButton(
                    onClick = onOpenReview,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Favoritos y repaso rapido ($dueCount pendientes)")
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Actualizaciones OTA y APK")
                }
            }
        }
    }
}

@Composable
private fun ModuleCard(
    title: String,
    description: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(actionLabel)
            }
        }
    }
}
