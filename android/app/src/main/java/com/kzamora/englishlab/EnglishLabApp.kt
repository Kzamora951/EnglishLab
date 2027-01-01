package com.kzamora.englishlab

import android.app.Application
import com.kzamora.englishlab.core.AssetBootstrap
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.StoragePaths
import com.kzamora.englishlab.core.TtsManager
import com.kzamora.englishlab.data.StudyRepository
import com.kzamora.englishlab.widget.WordOfDayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface EngineState {
    data object Loading : EngineState
    data class Ready(val bridge: RustBridge, val repository: StudyRepository) : EngineState
    data class Failed(val message: String) : EngineState
}

class EnglishLabApp : Application() {
    lateinit var storagePaths: StoragePaths
        private set

    lateinit var tts: TtsManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _engineState = MutableStateFlow<EngineState>(EngineState.Loading)
    val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    val rustBridge: RustBridge?
        get() = (_engineState.value as? EngineState.Ready)?.bridge

    val repository: StudyRepository?
        get() = (_engineState.value as? EngineState.Ready)?.repository

    val initError: String?
        get() = (_engineState.value as? EngineState.Failed)?.message

    override fun onCreate() {
        super.onCreate()
        storagePaths = AssetBootstrap.resolvePaths(this)
        tts = TtsManager(this)

        appScope.launch {
            runCatching {
                storagePaths = AssetBootstrap.ensureInitialized(this@EnglishLabApp)
                RustBridge.open(storagePaths)
            }.onSuccess { bridge ->
                _engineState.value = EngineState.Ready(bridge, StudyRepository(bridge))
                WordOfDayWidget.refreshAll(this@EnglishLabApp)
            }.onFailure { error ->
                _engineState.value = EngineState.Failed(
                    error.message ?: "No se pudo inicializar el motor Rust."
                )
            }
        }
    }

    suspend fun awaitBridge(): RustBridge? {
        val state = _engineState.first { it !is EngineState.Loading }
        return (state as? EngineState.Ready)?.bridge
    }

    override fun onTerminate() {
        appScope.cancel()
        tts.shutdown()
        super.onTerminate()
    }
}
