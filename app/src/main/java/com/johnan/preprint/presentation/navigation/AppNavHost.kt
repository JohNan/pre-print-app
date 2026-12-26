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
import com.johnan.preprint.presentation.onboarding.OnboardingScreen
import com.johnan.preprint.presentation.onboarding.OnboardingViewModel
import com.johnan.preprint.presentation.settings.SettingsScreen
import com.johnan.preprint.presentation.settings.SettingsViewModel
import org.koin.androidx.compose.koinViewModel

object NavRoutes {
    const val ONBOARDING = "onboarding"
    const val ONBOARDING_REPLAY = "onboarding_replay"
    const val EDITOR = "editor"
    const val CROP = "crop"
    const val SETTINGS = "settings"
}

@Composable
fun AppNavHost(
    editorViewModel: EditorViewModel,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    startDestination: String = NavRoutes.EDITOR,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable(NavRoutes.ONBOARDING) {
            val onboardingViewModel: OnboardingViewModel = koinViewModel()
            OnboardingScreen(
                viewModel = onboardingViewModel,
                isReplay = false,
                onFinished = {
                    navController.navigate(NavRoutes.EDITOR) {
                        launchSingleTop = true
                        popUpTo(NavRoutes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }
        composable(NavRoutes.ONBOARDING_REPLAY) {
            val onboardingViewModel: OnboardingViewModel = koinViewModel()
            OnboardingScreen(
                viewModel = onboardingViewModel,
                isReplay = true,
                onFinished = {
                    navController.popBackStack()
                },
            )
        }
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
                onOpenSetupWizard = {
                    navController.navigate(NavRoutes.ONBOARDING_REPLAY)
                },
            )
        }
    }
}
