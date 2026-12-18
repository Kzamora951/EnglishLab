package com.kzamora.englishlab.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.StoragePaths
import com.kzamora.englishlab.core.TtsManager
import com.kzamora.englishlab.ui.screens.dictionary.DictionaryScreen
import com.kzamora.englishlab.ui.screens.home.HomeScreen
import com.kzamora.englishlab.ui.screens.irregular.IrregularScreen
import com.kzamora.englishlab.ui.screens.phrasal.PhrasalScreen
import com.kzamora.englishlab.ui.screens.review.ReviewScreen
import com.kzamora.englishlab.ui.screens.settings.SettingsScreen

@Composable
fun AppNavHost(
    rustBridge: RustBridge?,
    tts: TtsManager,
    paths: StoragePaths
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                rustBridge = rustBridge,
                onOpenIrregular = { navController.navigate(Routes.IRREGULAR) },
                onOpenPhrasal = { navController.navigate(Routes.PHRASAL) },
                onOpenDictionary = { navController.navigate(Routes.DICTIONARY) },
                onOpenReview = { navController.navigate(Routes.REVIEW) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.IRREGULAR) {
            IrregularScreen(
                rustBridge = rustBridge,
                tts = tts,
                imagesDir = paths.imagesDir,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.PHRASAL) {
            PhrasalScreen(
                rustBridge = rustBridge,
                tts = tts,
                imagesDir = paths.imagesDir,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.DICTIONARY) {
            DictionaryScreen(
                rustBridge = rustBridge,
                tts = tts,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.REVIEW) {
            ReviewScreen(
                rustBridge = rustBridge,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                paths = paths,
                rustBridge = rustBridge,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
