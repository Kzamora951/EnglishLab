package com.kzamora.englishlab.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kzamora.englishlab.core.RustBridge
import com.kzamora.englishlab.core.StoragePaths
import com.kzamora.englishlab.core.TtsManager
import com.kzamora.englishlab.data.StudyRepository
import com.kzamora.englishlab.ui.components.preloadDakotaLoadingSheet
import com.kzamora.englishlab.ui.screens.dictionary.DictionaryScreen
import com.kzamora.englishlab.ui.screens.home.HomeScreen
import com.kzamora.englishlab.ui.screens.irregular.IrregularScreen
import com.kzamora.englishlab.ui.screens.phrasal.PhrasalScreen
import com.kzamora.englishlab.ui.screens.review.ReviewScreen
import com.kzamora.englishlab.ui.screens.settings.SettingsScreen
import com.kzamora.englishlab.ui.theme.LabColors

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val TopLevelTabs = listOf(
    NavTab(Routes.HOME, "Home", Icons.Rounded.Home),
    NavTab(Routes.DICTIONARY, "Search", Icons.Rounded.Search),
    NavTab(Routes.REVIEW, "Review", Icons.Rounded.Star),
    NavTab(Routes.SETTINGS, "Settings", Icons.Rounded.Settings)
)

@Composable
fun AppNavHost(
    rustBridge: RustBridge?,
    repository: StudyRepository?,
    tts: TtsManager,
    paths: StoragePaths
) {
    val navController = rememberNavController()
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(Unit) {
        preloadDakotaLoadingSheet(appContext)
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopLevelTabs.any { it.route == currentRoute }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    repository = repository,
                    onOpenIrregular = { navController.navigate(Routes.IRREGULAR) },
                    onOpenPhrasal = { navController.navigate(Routes.PHRASAL) },
                    onOpenDictionary = { navigateToTab(Routes.DICTIONARY) },
                    onOpenReview = { navigateToTab(Routes.REVIEW) },
                    onOpenSettings = { navigateToTab(Routes.SETTINGS) }
                )
            }
            composable(Routes.IRREGULAR) {
                IrregularScreen(
                    repository = repository,
                    tts = tts,
                    imagesDir = paths.imagesDir,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.PHRASAL) {
                PhrasalScreen(
                    repository = repository,
                    tts = tts,
                    imagesDir = paths.imagesDir,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.DICTIONARY) {
                DictionaryScreen(
                    repository = repository,
                    tts = tts,
                    onBack = { navigateToTab(Routes.HOME) }
                )
            }
            composable(Routes.REVIEW) {
                ReviewScreen(
                    repository = repository,
                    onBack = { navigateToTab(Routes.HOME) }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    paths = paths,
                    rustBridge = rustBridge,
                    onCatalogUpdated = { repository?.notifyDataChanged() },
                    onBack = { navigateToTab(Routes.HOME) }
                )
            }
        }

        if (showBottomBar) {
            FloatingPillBottomBar(
                currentRoute = currentRoute,
                onSelect = navigateToTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun FloatingPillBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = LabColors.CardWhite,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (tab in TopLevelTabs) {
                val selected = currentRoute == tab.route
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) LabColors.PillSurface else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(tab.route) }
                        )
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) LabColors.InkPrimary else LabColors.InkSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) LabColors.InkPrimary else LabColors.InkSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
