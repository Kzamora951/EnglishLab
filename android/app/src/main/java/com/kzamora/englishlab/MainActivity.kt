package com.kzamora.englishlab

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kzamora.englishlab.ui.components.DakotaLoadingIndicator
import com.kzamora.englishlab.ui.navigation.AppNavHost
import com.kzamora.englishlab.ui.theme.EnglishLabTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        val app = application as EnglishLabApp

        setContent {
            val engineState by app.engineState.collectAsState()
            EnglishLabTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (val state = engineState) {
                        EngineState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                DakotaLoadingIndicator(speed = 1.5f)
                            }
                        }
                        is EngineState.Ready -> {
                            AppNavHost(
                                rustBridge = state.bridge,
                                repository = state.repository,
                                tts = app.tts,
                                paths = app.storagePaths
                            )
                        }
                        is EngineState.Failed -> {
                            AppNavHost(
                                rustBridge = null,
                                repository = null,
                                tts = app.tts,
                                paths = app.storagePaths
                            )
                        }
                    }
                }
            }
        }
    }
}
