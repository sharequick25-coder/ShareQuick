package uk.ac.tees.mad.sharequick.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import uk.ac.tees.mad.sharequick.app.AppContainer
import uk.ac.tees.mad.sharequick.station.access.AuthScreen
import uk.ac.tees.mad.sharequick.station.beam.TransferScreen
import uk.ac.tees.mad.sharequick.station.control.SettingsScreen
import uk.ac.tees.mad.sharequick.station.dock.HomeScreen
import uk.ac.tees.mad.sharequick.station.launch.SplashScreen

@Composable
fun ShareQuickNavGraph(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Route.Splash.path) {

        composable(Route.Splash.path) {
            SplashScreen(
                viewModel = container.splashViewModel(),
                onNavigateToHome = { navController.navigate(Route.Home.path) { popUpTo(Route.Splash.path) { inclusive = true } } },
                onNavigateToAuth = { navController.navigate(Route.Auth.path) { popUpTo(Route.Splash.path) { inclusive = true } } }
            )
        }

        composable(Route.Auth.path) {
            AuthScreen(
                viewModel = container.authViewModel(),
                onNavigateToHome = { navController.navigate(Route.Home.path) { popUpTo(Route.Auth.path) { inclusive = true } } }
            )
        }

        composable(Route.Home.path) {
            HomeScreen(
                viewModel = container.homeViewModel(),
                onNavigateToTransfer = { filePath, fileName, fileSize, fileMime, deviceId, deviceName, transport, role ->
                    navController.navigate(
                        Route.Transfer.buildRoute(
                            filePath = filePath,
                            fileName = fileName,
                            fileSize = fileSize,
                            fileMime = fileMime,
                            deviceId = deviceId,
                            deviceName = deviceName,
                            transport = transport,
                            role = role
                        )
                    )
                },
                onNavigateToSettings = {
                    navController.navigate(Route.Settings.path)
                }
            )
        }

        composable(
            route = Route.Transfer.path,
            arguments = listOf(
                navArgument(Route.Transfer.ARG_FILE_PATH) { type = NavType.StringType },
                navArgument(Route.Transfer.ARG_FILE_NAME) { type = NavType.StringType },
                navArgument(Route.Transfer.ARG_FILE_SIZE) { type = NavType.LongType },
                navArgument(Route.Transfer.ARG_FILE_MIME) { type = NavType.StringType },
                navArgument(Route.Transfer.ARG_DEVICE_ID) { type = NavType.StringType },
                navArgument(Route.Transfer.ARG_DEVICE_NAME) { type = NavType.StringType },
                navArgument(Route.Transfer.ARG_TRANSPORT) { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            TransferScreen(
                viewModel = container.transferViewModel(
                    filePath = java.net.URLDecoder.decode(
                        args?.getString(Route.Transfer.ARG_FILE_PATH) ?: "", "UTF-8"
                    ),
                    fileName = java.net.URLDecoder.decode(
                        args?.getString(Route.Transfer.ARG_FILE_NAME) ?: "", "UTF-8"
                    ),
                    fileSize = args?.getLong(Route.Transfer.ARG_FILE_SIZE) ?: 0L,
                    fileMime = java.net.URLDecoder.decode(
                        args?.getString(Route.Transfer.ARG_FILE_MIME) ?: "", "UTF-8"
                    ),
                    deviceId = args?.getString(Route.Transfer.ARG_DEVICE_ID) ?: "",
                    deviceName = java.net.URLDecoder.decode(
                        args?.getString(Route.Transfer.ARG_DEVICE_NAME) ?: "", "UTF-8"
                    ),
                    transport = args?.getString(Route.Transfer.ARG_TRANSPORT) ?: "HOTSPOT",
                    role = args?.getString(Route.Transfer.ARG_ROLE) ?: "SENDER"
                ),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Route.Settings.path) {
            SettingsScreen(
                viewModel = container.settingsViewModel(),
                onNavigateToAuth = {
                    navController.navigate(Route.Auth.path) {
                        popUpTo(Route.Home.path) { inclusive = true }
                    }
                }
            )
        }
    }
}