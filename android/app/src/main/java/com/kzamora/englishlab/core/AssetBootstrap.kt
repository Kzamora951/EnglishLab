package com.kzamora.englishlab.core

import android.content.Context
import android.content.res.AssetManager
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
 * Copia los datos iniciales desde assets/data hacia filesDir en el primer arranque.
 * Nunca sobrescribe progress.db ni reemplaza un catalog.db existente sin pasar por OTA.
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
        if (!paths.catalogDb.exists()) {
            copyAssetFile(assets, "$ASSETS_ROOT/$CATALOG_NAME", paths.catalogDb)
        }
        if (!paths.manifestFile.exists()) {
            copyAssetFile(assets, "$ASSETS_ROOT/$MANIFEST_NAME", paths.manifestFile)
        }
        copyAssetTreeIfMissing(assets, "$ASSETS_ROOT/$IMAGES_DIR_NAME", paths.imagesDir)

        return paths
    }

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
