package com.kzamora.englishlab.ui.screens.settings

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Environment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.BuildConfig
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.StoragePaths
import com.kzamora.englishlab.ota.ApkCheckResult
import com.kzamora.englishlab.ota.ApkReleaseInfo
import com.kzamora.englishlab.ota.ApkUpdater
import com.kzamora.englishlab.ota.CatalogUpdateResult
import com.kzamora.englishlab.ota.CatalogUpdater
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SettingsScreen(
    paths: StoragePaths,
    rustBridge: RustBridge?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var otaStatus by remember { mutableStateOf("Sin comprobar en esta sesion.") }
    var apkStatus by remember { mutableStateOf("Version actual: ${BuildConfig.VERSION_NAME}") }
    var pendingRelease by remember { mutableStateOf<ApkReleaseInfo?>(null) }
    var activeDownloadId by remember { mutableLongStateOf(-1L) }

    DisposableEffect(activeDownloadId, pendingRelease) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                val release = pendingRelease
                if (id != -1L && id == activeDownloadId && release != null) {
                    val apkFile = File(
                        ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                        release.apkFileName
                    )
                    if (apkFile.exists()) {
                        apkStatus = "Descarga completa. Abriendo instalador..."
                        ApkUpdater.launchInstaller(ctx, apkFile)
                    } else {
                        apkStatus = "No se encontro el APK descargado."
                    }
                }
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Actualizaciones",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onBack) { Text("Inicio") }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Contenido OTA (GitHub Pages)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = otaStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    enabled = rustBridge != null,
                    onClick = {
                        val bridge = rustBridge ?: return@Button
                        otaStatus = "Consultando manifest.json..."
                        scope.launch {
                            otaStatus = when (val res = CatalogUpdater.checkAndUpdate(paths, bridge)) {
                                is CatalogUpdateResult.UpToDate ->
                                    "Catalogo al dia (v${res.version})."
                                is CatalogUpdateResult.Updated ->
                                    "Actualizado a v${res.newVersion} (${res.imagesDownloaded} imagenes nuevas)."
                                is CatalogUpdateResult.RequiresAppUpdate ->
                                    "Se requiere nueva APK: ${res.reason}"
                                is CatalogUpdateResult.Failed ->
                                    "Error: ${res.message}"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Buscar contenido nuevo")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "App APK (GitHub Releases)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = apkStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        apkStatus = "Consultando releases/latest..."
                        scope.launch {
                            when (val res = ApkUpdater.checkLatestRelease(rustBridge)) {
                                ApkCheckResult.UpToDate -> {
                                    pendingRelease = null
                                    apkStatus = "Ya tienes la ultima version (${BuildConfig.VERSION_NAME})."
                                }
                                is ApkCheckResult.UpdateAvailable -> {
                                    pendingRelease = res.release
                                    apkStatus = "Disponible ${res.release.tagName}. Pulsa descargar."
                                }
                                is ApkCheckResult.Failed -> {
                                    pendingRelease = null
                                    apkStatus = "Error: ${res.message}"
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Comprobar nueva APK")
                }

                pendingRelease?.let { release ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            activeDownloadId = ApkUpdater.enqueueApkDownload(context, release)
                            apkStatus = "Descargando ${release.apkFileName}..."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Descargar e instalar ${release.tagName}")
                    }
                }
            }
        }
    }
}
