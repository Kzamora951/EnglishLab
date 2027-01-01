package com.kzamora.englishlab.ui.screens.settings

import android.app.DownloadManager
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Environment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kzamora.englishlab.BuildConfig
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.StoragePaths
import com.kzamora.englishlab.ota.ApkCheckResult
import com.kzamora.englishlab.ota.ApkDownloadResult
import com.kzamora.englishlab.ota.ApkReleaseInfo
import com.kzamora.englishlab.ota.ApkUpdater
import com.kzamora.englishlab.ota.CatalogUpdateResult
import com.kzamora.englishlab.ota.CatalogUpdater
import com.kzamora.englishlab.ui.components.SoftPillButton
import com.kzamora.englishlab.ui.theme.LabColors
import com.kzamora.englishlab.widget.WidgetPreferences
import com.kzamora.englishlab.widget.WidgetSchedule
import com.kzamora.englishlab.widget.WordOfDayWidget
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SettingsScreen(
    paths: StoragePaths,
    rustBridge: RustBridge?,
    onCatalogUpdated: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var otaStatus by remember { mutableStateOf("Not checked this session.") }
    var apkStatus by remember { mutableStateOf("Current version: ${BuildConfig.VERSION_NAME}") }
    var pendingRelease by remember { mutableStateOf<ApkReleaseInfo?>(null) }
    var activeDownloadId by remember { mutableLongStateOf(-1L) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var widgetHour by remember { mutableStateOf(WidgetPreferences.getRefreshHour(context)) }
    var widgetMinute by remember { mutableStateOf(WidgetPreferences.getRefreshMinute(context)) }

    DisposableEffect(activeDownloadId, pendingRelease) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != -1L && id == activeDownloadId) {
                    when (val res = ApkUpdater.resolveCompletedDownload(ctx, id)) {
                        is ApkDownloadResult.Ready -> {
                            downloadedApkFile = res.file
                            val launched = ApkUpdater.launchInstaller(ctx, res.file)
                            apkStatus = if (launched) {
                                "Download complete. Opening installer..."
                            } else {
                                "Allow installing unknown apps for Dakota, then tap Install downloaded APK."
                            }
                        }
                        is ApkDownloadResult.Failed -> {
                            downloadedApkFile = null
                            apkStatus = res.message
                        }
                    }
                }
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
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
            .background(LabColors.Canvas)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Settings & Updates",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = LabColors.InkPrimary
            )
            Text(
                text = "Keep your offline catalog and app up to date.",
                style = MaterialTheme.typography.bodyMedium,
                color = LabColors.InkSecondary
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Daily Word Widget",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LabColors.InkPrimary
                )
                Text(
                    text = "A new irregular or phrasal verb appears every 24 hours at your chosen time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabColors.InkSecondary
                )
                SoftPillButton(
                    label = "Daily update time: ${WidgetSchedule.format12Hour(widgetHour, widgetMinute)}",
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, hourOfDay, minute ->
                                widgetHour = hourOfDay
                                widgetMinute = minute
                                WidgetPreferences.setRefreshTime(context, hourOfDay, minute)
                                WordOfDayWidget.refreshAll(context)
                            },
                            widgetHour,
                            widgetMinute,
                            false
                        ).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = LabColors.CardWhite,
            border = BorderStroke(1.dp, LabColors.BorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "OTA Content (GitHub Pages)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LabColors.InkPrimary
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LabColors.PillSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = otaStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabColors.InkSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                Button(
                    enabled = rustBridge != null,
                    onClick = {
                        val bridge = rustBridge ?: return@Button
                        otaStatus = "Checking manifest.json..."
                        scope.launch {
                            otaStatus = when (val res = CatalogUpdater.checkAndUpdate(paths, bridge)) {
                                is CatalogUpdateResult.UpToDate ->
                                    "Catalog is up to date (v${res.version})."
                                is CatalogUpdateResult.Updated -> {
                                    onCatalogUpdated()
                                    "Updated to v${res.newVersion} (${res.imagesDownloaded} new images)."
                                }
                                is CatalogUpdateResult.RequiresAppUpdate ->
                                    "App update required: ${res.reason}"
                                is CatalogUpdateResult.Failed ->
                                    "Error: ${res.message}"
                            }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LabColors.Purple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text(
                        text = "Check for new content",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = LabColors.CardWhite,
            border = BorderStroke(1.dp, LabColors.BorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "App APK (GitHub Releases)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LabColors.InkPrimary
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LabColors.PillSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = apkStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabColors.InkSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                SoftPillButton(
                    label = "Check for new APK",
                    onClick = {
                        apkStatus = "Checking releases/latest..."
                        scope.launch {
                            when (val res = ApkUpdater.checkLatestRelease(rustBridge)) {
                                ApkCheckResult.UpToDate -> {
                                    pendingRelease = null
                                    apkStatus = "You already have the latest version (${BuildConfig.VERSION_NAME})."
                                }
                                is ApkCheckResult.UpdateAvailable -> {
                                    pendingRelease = res.release
                                    apkStatus = "Available: ${res.release.tagName}. Tap download."
                                }
                                is ApkCheckResult.Failed -> {
                                    pendingRelease = null
                                    apkStatus = "Error: ${res.message}"
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                )

                pendingRelease?.let { release ->
                    Button(
                        onClick = {
                            downloadedApkFile = null
                            activeDownloadId = ApkUpdater.enqueueApkDownload(context, release)
                            apkStatus = "Downloading ${release.apkFileName}..."
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LabColors.Teal,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = "Download & install ${release.tagName}",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                downloadedApkFile?.takeIf { it.exists() }?.let { apkFile ->
                    SoftPillButton(
                        label = "Install downloaded APK",
                        onClick = {
                            val launched = ApkUpdater.launchInstaller(context, apkFile)
                            apkStatus = if (launched) {
                                "Opening installer..."
                            } else {
                                "Allow installing unknown apps for Dakota, then tap Install downloaded APK."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(100.dp))
    }
}
