package com.alcazar.stream.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alcazar.stream.AlcazarApplication
import com.alcazar.stream.player.PlayerViewModel
import com.alcazar.stream.ui.screens.DetailsViewModel
import com.alcazar.stream.ui.screens.HomeScreen
import com.alcazar.stream.ui.screens.HomeViewModel
import com.alcazar.stream.ui.screens.SearchScreen
import com.alcazar.stream.ui.screens.SearchViewModel
import com.alcazar.stream.ui.screens.SettingsScreen
import com.alcazar.stream.ui.screens.SettingsViewModel
import com.alcazar.stream.ui.screens.VideoDetailsScreen
import com.alcazar.stream.ui.screens.VideoPlayerScreen
import com.alcazar.stream.ui.util.viewModelFactory

object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val DETAILS = "details/{providerId}/{videoId}"
    const val PLAYER = "player/{providerId}/{videoId}"

    fun details(providerId: String, videoId: String): String =
        "details/${Uri.encode(providerId)}/${Uri.encode(videoId)}"

    fun player(providerId: String, videoId: String): String =
        "player/${Uri.encode(providerId)}/${Uri.encode(videoId)}"
}

@Composable
fun AlcazarNavHost(
    navController: NavHostController = rememberNavController(),
) {
    val context = LocalContext.current
    val container = (context.applicationContext as AlcazarApplication).container

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = viewModel(
                    factory = viewModelFactory { HomeViewModel(container) },
                ),
                onVideoClick = { video ->
                    navController.navigate(Routes.details(video.providerId, video.id))
                },
                onHistoryClick = { entry ->
                    navController.navigate(Routes.details(entry.providerId, entry.videoId))
                },
                onSearchClick = { navController.navigate(Routes.SEARCH) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
            )
        }

        composable(Routes.SEARCH) {
            SearchScreen(
                viewModel = viewModel(
                    factory = viewModelFactory { SearchViewModel(container) },
                ),
                onVideoClick = { video ->
                    navController.navigate(Routes.details(video.providerId, video.id))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel(
                    factory = viewModelFactory { SettingsViewModel(container) },
                ),
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.DETAILS,
            arguments = listOf(
                navArgument("providerId") { type = NavType.StringType },
                navArgument("videoId") { type = NavType.StringType },
            ),
        ) { entry ->
            val providerId = entry.arguments?.getString("providerId").orEmpty()
            val videoId = entry.arguments?.getString("videoId").orEmpty()
            VideoDetailsScreen(
                viewModel = viewModel(
                    factory = viewModelFactory {
                        DetailsViewModel(container, providerId, videoId)
                    },
                ),
                onBack = { navController.popBackStack() },
                onPlay = { resolvedProvider ->
                    navController.navigate(Routes.player(resolvedProvider, videoId))
                },
            )
        }

        composable(
            route = Routes.PLAYER,
            arguments = listOf(
                navArgument("providerId") { type = NavType.StringType },
                navArgument("videoId") { type = NavType.StringType },
            ),
        ) { entry ->
            val providerId = entry.arguments?.getString("providerId").orEmpty()
            val videoId = entry.arguments?.getString("videoId").orEmpty()
            VideoPlayerScreen(
                viewModel = viewModel(
                    factory = viewModelFactory {
                        PlayerViewModel(
                            application = context.applicationContext as android.app.Application,
                            container = container,
                            initialProviderId = providerId,
                            videoId = videoId,
                        )
                    },
                ),
                onBack = { navController.popBackStack() },
            )
        }
    }
}
