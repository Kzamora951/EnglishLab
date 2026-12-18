package com.kzamora.englishlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.kzamora.englishlab.ui.navigation.AppNavHost
import com.kzamora.englishlab.ui.theme.EnglishLabTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as EnglishLabApp

        setContent {
            EnglishLabTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost(
                        rustBridge = app.rustBridge,
                        tts = app.tts,
                        paths = app.storagePaths
                    )
                }
            }
        }
    }
}
