package com.kzamora.englishlab.ota

import com.kzamora.englishlab.BuildConfig
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.StoragePaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import uniffi.englishlab_core.LocalImageState
import uniffi.englishlab_core.OtaDecision
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed class CatalogUpdateResult {
    data class UpToDate(val version: UInt) : CatalogUpdateResult()
    data class Updated(val newVersion: UInt, val imagesDownloaded: Int) : CatalogUpdateResult()
    data class RequiresAppUpdate(val reason: String) : CatalogUpdateResult()
    data class Failed(val message: String) : CatalogUpdateResult()
}

/**
 * Actualiza catalog.db e imagenes WebP desde GitHub Pages con verificacion SHA-256.
 * Nunca toca ni sobrescribe progress.db.
 */
object CatalogUpdater {
    const val MANIFEST_URL = "https://kzamora951.github.io/EnglishLab/data/manifest.json"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000

    suspend fun checkAndUpdate(
        paths: StoragePaths,
        rustBridge: RustBridge
    ): CatalogUpdateResult = withContext(Dispatchers.IO) {
        try {
            val manifestJson = fetchText(MANIFEST_URL)
            val localImages = scanLocalImages(paths.imagesDir)
            val plan = rustBridge.computeOtaPlan(
                appVersionCode = BuildConfig.VERSION_CODE.toUInt(),
                manifestJson = manifestJson,
                localImages = localImages
            )

            when (plan.decision) {
                OtaDecision.UP_TO_DATE -> {
                    CatalogUpdateResult.UpToDate(rustBridge.catalogVersion())
                }
                OtaDecision.REQUIRES_APP_UPDATE, OtaDecision.INCOMPATIBLE_SCHEMA -> {
                    CatalogUpdateResult.RequiresAppUpdate(plan.reason)
                }
                OtaDecision.UPDATE_AVAILABLE -> {
                    applyCatalogUpdate(paths, rustBridge, manifestJson, plan.imagesToDownload)
                }
            }
        } catch (ex: Exception) {
            CatalogUpdateResult.Failed(ex.message ?: "Error al actualizar el catalogo OTA.")
        }
    }

    private fun applyCatalogUpdate(
        paths: StoragePaths,
        rustBridge: RustBridge,
        manifestJson: String,
        imagesToDownload: List<uniffi.englishlab_core.ImageAsset>
    ): CatalogUpdateResult {
        val root = JSONObject(manifestJson)
        val catalogObj = root.getJSONObject("catalog")
        val catalogUrl = catalogObj.getString("url")
        val catalogSha256 = catalogObj.getString("sha256")
        val remoteVersion = root.getInt("catalog_version").toUInt()

        paths.updatesDir.mkdirs()
        val tempCatalog = File(paths.updatesDir, "catalog_pending.db")
        downloadFile(catalogUrl, tempCatalog)

        val actualCatalogHash = sha256Hex(tempCatalog)
        if (!actualCatalogHash.equals(catalogSha256, ignoreCase = true)) {
            tempCatalog.delete()
            return CatalogUpdateResult.Failed("Hash SHA-256 invalido para catalog.db.")
        }

        // Descargar solo imagenes nuevas o modificadas
        var downloadedCount = 0
        for (asset in imagesToDownload) {
            val targetFile = File(paths.imagesDir, asset.path)
            targetFile.parentFile?.mkdirs()
            val tempImg = File(paths.updatesDir, "img_${downloadedCount}.tmp")
            downloadFile(asset.url, tempImg)
            val actualImgHash = sha256Hex(tempImg)
            if (!actualImgHash.equals(asset.sha256, ignoreCase = true)) {
                tempImg.delete()
                tempCatalog.delete()
                return CatalogUpdateResult.Failed("Hash SHA-256 invalido para imagen ${asset.path}.")
            }
            replaceFile(tempImg, targetFile)
            downloadedCount += 1
        }

        // Reemplazo atomico de catalog.db sin tocar progress.db
        replaceFile(tempCatalog, paths.catalogDb)
        rustBridge.reloadCatalog(paths.catalogDb.absolutePath)
        paths.manifestFile.writeText(manifestJson)

        return CatalogUpdateResult.Updated(
            newVersion = remoteVersion,
            imagesDownloaded = downloadedCount
        )
    }

    private fun scanLocalImages(imagesRoot: File): List<LocalImageState> {
        if (!imagesRoot.exists()) return emptyList()
        return imagesRoot.walkTopDown()
            .filter { it.isFile && it.extension.equals("webp", ignoreCase = true) }
            .map { file ->
                val rel = file.relativeTo(imagesRoot).path.replace('\\', '/')
                LocalImageState(path = rel, sha256 = sha256Hex(file))
            }
            .toList()
    }

    private fun fetchText(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code al consultar manifest.json")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFile(urlString: String, target: File) {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code al descargar $urlString")
            }
            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun replaceFile(source: File, destination: File) {
        destination.parentFile?.mkdirs()
        if (destination.exists()) {
            destination.delete()
        }
        if (!source.renameTo(destination)) {
            source.copyTo(destination, overwrite = true)
            source.delete()
        }
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
