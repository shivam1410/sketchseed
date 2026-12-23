package com.shivam.sketchseed.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shivam.sketchseed.ui.daydetail.DayDetailScreen
import com.shivam.sketchseed.ui.daydetail.DayDetailViewModel
import com.shivam.sketchseed.ui.journey.JourneyScreen
import com.shivam.sketchseed.ui.random.RandomScreen
import com.shivam.sketchseed.ui.settings.SettingsScreen
import com.shivam.sketchseed.ui.today.TodayScreen
import com.shivam.sketchseed.ui.tutorials.TutorialsScreen
import java.io.File

private object Routes {
    const val TODAY = "today"
    const val JOURNEY = "journey"
    const val SETTINGS = "settings"
    const val TUTORIALS = "tutorials"
    const val RANDOM = "random"
    const val DAY = "day"
    const val DAY_PATTERN = "$DAY/{${DayDetailViewModel.ARG_DAY}}"

    fun day(day: Int) = "$DAY/$day"
}

@Composable
fun SketchSeedNavHost(resolvePhoto: (String) -> File?) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.TODAY) {
        composable(Routes.TODAY) {
            TodayScreen(
                onOpenJourney = { navController.navigate(Routes.JOURNEY) },
                onOpenTutorials = { navController.navigate(Routes.TUTORIALS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenDay = { navController.navigate(Routes.day(it)) },
                // A second tap before it opens should not stack two.
                onOpenRandom = { navController.navigate(Routes.RANDOM) { launchSingleTop = true } },
                resolvePhoto = resolvePhoto,
            )
        }

        composable(Routes.RANDOM) {
            RandomScreen(
                onBack = navController::popBackStack,
                onSaved = { day ->
                    // Back from the sketch leads home, not to a page that is finished with.
                    navController.navigate(Routes.day(day)) {
                        popUpTo(Routes.RANDOM) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.JOURNEY) {
            JourneyScreen(
                onBack = navController::popBackStack,
                onOpenDay = { navController.navigate(Routes.day(it)) },
                resolvePhoto = resolvePhoto,
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = navController::popBackStack)
        }

        composable(Routes.TUTORIALS) {
            TutorialsScreen(onBack = navController::popBackStack)
        }

        composable(
            route = Routes.DAY_PATTERN,
            arguments = listOf(
                navArgument(DayDetailViewModel.ARG_DAY) { type = NavType.IntType },
            ),
        ) {
            DayDetailScreen(
                onBack = navController::popBackStack,
                resolvePhoto = resolvePhoto,
            )
        }
    }
}
