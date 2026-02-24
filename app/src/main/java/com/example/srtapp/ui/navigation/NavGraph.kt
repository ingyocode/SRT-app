package com.example.srtapp.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.srtapp.data.repository.AuthRepository
import com.example.srtapp.data.repository.SettingsRepository
import com.example.srtapp.data.repository.TrainRepository
import com.example.srtapp.ui.screens.*

object Routes {
    const val HOME = "home"
    const val LOGIN = "login/{railType}"
    const val STATION = "station/{railType}"
    const val CARD = "card"
    const val OPTIONS = "options"
    const val SEARCH = "search/{railType}"
    const val RESERVE = "reserve/{railType}"
    const val RESERVATION = "reservation/{railType}"

    fun login(railType: String) = "login/$railType"
    fun station(railType: String) = "station/$railType"
    fun search(railType: String) = "search/$railType"
    fun reserve(railType: String) = "reserve/$railType"
    fun reservation(railType: String) = "reservation/$railType"
}

@Composable
fun NavGraph(
    modifier: Modifier = Modifier,
    settingsRepository: SettingsRepository,
    authRepository: AuthRepository,
    trainRepository: TrainRepository,
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onNavigateToLogin = { railType -> navController.navigate(Routes.login(railType)) },
                onNavigateToStation = { railType -> navController.navigate(Routes.station(railType)) },
                onNavigateToCard = { navController.navigate(Routes.CARD) },
                onNavigateToOptions = { navController.navigate(Routes.OPTIONS) },
                onNavigateToSearch = { railType -> navController.navigate(Routes.search(railType)) },
                onNavigateToReservation = { railType -> navController.navigate(Routes.reservation(railType)) },
            )
        }

        composable(
            route = Routes.LOGIN,
            arguments = listOf(navArgument("railType") { type = NavType.StringType })
        ) { backStackEntry ->
            val railType = backStackEntry.arguments?.getString("railType") ?: "SRT"
            LoginScreen(
                railType = railType,
                settingsRepository = settingsRepository,
                authRepository = authRepository,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.STATION,
            arguments = listOf(navArgument("railType") { type = NavType.StringType })
        ) { backStackEntry ->
            val railType = backStackEntry.arguments?.getString("railType") ?: "SRT"
            StationScreen(
                railType = railType,
                settingsRepository = settingsRepository,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CARD) {
            CardScreen(
                settingsRepository = settingsRepository,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.OPTIONS) {
            OptionsScreen(
                settingsRepository = settingsRepository,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.SEARCH,
            arguments = listOf(navArgument("railType") { type = NavType.StringType })
        ) { backStackEntry ->
            val railType = backStackEntry.arguments?.getString("railType") ?: "SRT"
            SearchScreen(
                railType = railType,
                settingsRepository = settingsRepository,
                authRepository = authRepository,
                trainRepository = trainRepository,
                onNavigateToReserve = { navController.navigate(Routes.reserve(railType)) },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.RESERVE,
            arguments = listOf(navArgument("railType") { type = NavType.StringType })
        ) { backStackEntry ->
            val railType = backStackEntry.arguments?.getString("railType") ?: "SRT"
            ReserveScreen(
                railType = railType,
                settingsRepository = settingsRepository,
                authRepository = authRepository,
                trainRepository = trainRepository,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.RESERVATION,
            arguments = listOf(navArgument("railType") { type = NavType.StringType })
        ) { backStackEntry ->
            val railType = backStackEntry.arguments?.getString("railType") ?: "SRT"
            ReservationScreen(
                railType = railType,
                authRepository = authRepository,
                trainRepository = trainRepository,
                settingsRepository = settingsRepository,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
