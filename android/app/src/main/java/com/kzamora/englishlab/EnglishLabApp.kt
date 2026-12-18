package com.kzamora.englishlab

import android.app.Application
import com.kzamora.englishlab.core.AssetBootstrap
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.StoragePaths
import com.kzamora.englishlab.core.TtsManager

class EnglishLabApp : Application() {
    lateinit var storagePaths: StoragePaths
        private set

    lateinit var tts: TtsManager
        private set

    var rustBridge: RustBridge? = null
        private set

    var initError: String? = null
        private set

    override fun onCreate() {
        super.onCreate()
        storagePaths = AssetBootstrap.ensureInitialized(this)
        tts = TtsManager(this)

        runCatching {
            rustBridge = RustBridge.open(storagePaths)
        }.onFailure { error ->
            initError = error.message ?: "No se pudo inicializar el motor Rust."
        }
    }

    override fun onTerminate() {
        tts.shutdown()
        super.onTerminate()
    }
}
