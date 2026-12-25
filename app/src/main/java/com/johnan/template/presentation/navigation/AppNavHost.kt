package com.johnan.template.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.johnan.template.presentation.home.HomeScreen
import com.johnan.template.presentation.settings.SettingsScreen

object NavRoutes {
    const val HOME = "home"
    const val SETTINGS = "settings"
}

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = NavRoutes.HOME,
        modifier = modifier,
    ) {
        composable(NavRoutes.HOME) {
            HomeScreen(
                onOpenSettings = {
                    navController.navigate(NavRoutes.SETTINGS)
                },
            )
        }
        composable(NavRoutes.SETTINGS) {
            SettingsScreen(
                onBack = {
                    navController.popBackStack()
                },
            )
        }
    }
}
