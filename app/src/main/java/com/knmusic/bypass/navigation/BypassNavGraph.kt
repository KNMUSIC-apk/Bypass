package com.knmusic.bypass.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.knmusic.bypass.feature.analyzing.AnalyzingScreen
import com.knmusic.bypass.feature.history.HistoryScreen
import com.knmusic.bypass.feature.home.HomeScreen
import com.knmusic.bypass.feature.result.ResultScreen
import com.knmusic.bypass.feature.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val ANALYZING = "analyzing?url={url}"
    const val RESULT = "result"
    const val HISTORY = "history"
    const val SETTINGS = "settings"

    fun analyzing(url: String): String = "analyzing?url=${Uri.encode(url)}"
}

@Composable
fun BypassNavGraph(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onAnalyze = { url -> navController.navigate(Routes.analyzing(url)) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(
            Routes.ANALYZING,
            arguments = listOf(navArgument("url") { type = NavType.StringType })
        ) { backStackEntry ->
            val url = backStackEntry.arguments?.getString("url") ?: ""
            AnalyzingScreen(
                url = url,
                onResult = { navController.navigate(Routes.RESULT) },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.RESULT) {
            ResultScreen(
                onAnalyzeAgain = { url -> navController.navigate(Routes.analyzing(url)) },
                onBackHome = { navController.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } } }
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
