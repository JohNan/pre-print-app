package com.johnan.preprint.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.johnan.preprint.presentation.crop.CropScreen
import com.johnan.preprint.presentation.editor.EditorScreen
import com.johnan.preprint.presentation.editor.EditorViewModel
import com.johnan.preprint.presentation.settings.SettingsScreen
import com.johnan.preprint.presentation.settings.SettingsViewModel

object NavRoutes {
    const val EDITOR = "editor"
    const val CROP = "crop"
    const val SETTINGS = "settings"
}

@Composable
fun AppNavHost(
    editorViewModel: EditorViewModel,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = NavRoutes.EDITOR,
        modifier = modifier,
    ) {
        composable(NavRoutes.EDITOR) {
            EditorScreen(
                viewModel = editorViewModel,
                onOpenCrop = {
                    navController.navigate(NavRoutes.CROP)
                },
                onOpenSettings = {
                    navController.navigate(NavRoutes.SETTINGS)
                },
            )
        }
        composable(NavRoutes.CROP) {
            CropScreen(
                viewModel = editorViewModel,
                onBack = {
                    navController.popBackStack()
                },
            )
        }
        composable(NavRoutes.SETTINGS) {
            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = {
                    navController.popBackStack()
                },
            )
        }
    }
}
