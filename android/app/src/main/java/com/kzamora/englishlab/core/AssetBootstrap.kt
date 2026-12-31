package com.kzamora.englishlab.core

import android.content.Context
import android.content.res.AssetManager
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class StoragePaths(
    val catalogDb: File,
    val progressDb: File,
    val manifestFile: File,
    val imagesDir: File,
    val updatesDir: File
)

/**
 * Copies initial data from assets/data to filesDir on first launch, and upgrades
 * catalog.db when the bundled catalog_version is newer than the local manifest.json.
 * Never overwrites progress.db.
 */
object AssetBootstrap {
    private const val ASSETS_ROOT = "data"
    private const val CATALOG_NAME = "catalog.db"
    private const val PROGRESS_NAME = "progress.db"
    private const val MANIFEST_NAME = "manifest.json"
    private const val IMAGES_DIR_NAME = "images"
    private const val UPDATES_DIR_NAME = "updates"

    fun resolvePaths(context: Context): StoragePaths {
        val base = context.filesDir
        return StoragePaths(
            catalogDb = File(base, CATALOG_NAME),
            progressDb = File(base, PROGRESS_NAME),
            manifestFile = File(base, MANIFEST_NAME),
            imagesDir = File(base, IMAGES_DIR_NAME),
            updatesDir = File(base, UPDATES_DIR_NAME)
        )
    }

    fun ensureInitialized(context: Context): StoragePaths {
        val paths = resolvePaths(context)
        paths.imagesDir.mkdirs()
        paths.updatesDir.mkdirs()

        val assets = context.assets
        val bundledVersion = readBundledCatalogVersion(assets)
        val localVersion = readLocalCatalogVersion(paths.manifestFile)
        val shouldUpgrade = !paths.catalogDb.exists() || bundledVersion > localVersion

        if (shouldUpgrade) {
            copyAssetFile(assets, "$ASSETS_ROOT/$CATALOG_NAME", paths.catalogDb)
            copyAssetFile(assets, "$ASSETS_ROOT/$MANIFEST_NAME", paths.manifestFile)
        } else if (!paths.manifestFile.exists()) {
            copyAssetFile(assets, "$ASSETS_ROOT/$MANIFEST_NAME", paths.manifestFile)
        }
        copyAssetTreeIfMissing(assets, "$ASSETS_ROOT/$IMAGES_DIR_NAME", paths.imagesDir)

        return paths
    }

    private fun readBundledCatalogVersion(assets: AssetManager): Int = runCatching {
        assets.open("$ASSETS_ROOT/$MANIFEST_NAME").bufferedReader().use { reader ->
            JSONObject(reader.readText()).optInt("catalog_version", 0)
        }
    }.getOrDefault(0)

    private fun readLocalCatalogVersion(manifestFile: File): Int = runCatching {
        if (!manifestFile.exists()) return 0
        JSONObject(manifestFile.readText()).optInt("catalog_version", 0)
    }.getOrDefault(0)

    private fun copyAssetFile(assets: AssetManager, assetPath: String, destination: File) {
        val tempFile = File(destination.parentFile, "${destination.name}.tmp")
        try {
            assets.open(assetPath).use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (destination.exists()) {
                destination.delete()
            }
            if (!tempFile.renameTo(destination)) {
                tempFile.copyTo(destination, overwrite = true)
                tempFile.delete()
            }
        } catch (ex: IOException) {
            tempFile.delete()
            throw ex
        }
    }

    private fun copyAssetTreeIfMissing(
        assets: AssetManager,
        assetDir: String,
        targetDir: File
    ) {
        val entries = assets.list(assetDir) ?: return
        if (entries.isEmpty()) return

        targetDir.mkdirs()
        for (entry in entries) {
            val childAssetPath = "$assetDir/$entry"
            val childTarget = File(targetDir, entry)
            val subEntries = assets.list(childAssetPath)
            if (!subEntries.isNullOrEmpty()) {
                copyAssetTreeIfMissing(assets, childAssetPath, childTarget)
            } else if (!childTarget.exists()) {
                copyAssetFile(assets, childAssetPath, childTarget)
            }
        }
    }
}
