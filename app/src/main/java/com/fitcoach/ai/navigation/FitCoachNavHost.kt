package com.fitcoach.ai.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.feature.calendar.CalendarScreen
import com.fitcoach.ai.feature.coach.CoachScreen
import com.fitcoach.ai.feature.history.HistoryScreen
import com.fitcoach.ai.feature.home.HomeScreen
import com.fitcoach.ai.feature.library.LibraryScreen
import com.fitcoach.ai.feature.nutrition.NutritionScreen
import com.fitcoach.ai.feature.profile.ProfileScreen
import com.fitcoach.ai.feature.program.ProgramScreen
import com.fitcoach.ai.feature.recovery.RecoveryScreen
import com.fitcoach.ai.feature.settings.SettingsScreen
import com.fitcoach.ai.feature.stats.StatsScreen
import com.fitcoach.ai.feature.workout.WorkoutScreen

@Composable
fun FitCoachNavHost(
    navController: NavHostController,
    settings: AppSettings,
    modifier: Modifier = Modifier,
) {
    val navigate: (String) -> Unit = { route -> navController.navigateFromScreen(route) }
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = Routes.HOME, modifier = modifier) {
        composable(Routes.HOME) { HomeScreen(onNavigate = navigate) }
        composable(Routes.PROGRAM) { ProgramScreen(onNavigate = navigate) }
        composable(Routes.LIBRARY) { LibraryScreen() }
        composable(Routes.COACH) { CoachScreen(onNavigate = navigate) }
        composable(Routes.PROFILE) { ProfileScreen(onNavigate = navigate) }
        composable(Routes.CALENDAR) { CalendarScreen(onBack = back, onNavigate = navigate) }
        composable(Routes.WORKOUT) {
            WorkoutScreen(
                keepScreenOn = settings.keepScreenOnDuringWorkout,
                onBack = back,
                onNavigate = navigate,
            )
        }
        composable(Routes.HISTORY) { HistoryScreen(onBack = back, onNavigate = navigate) }
        composable(Routes.STATS) { StatsScreen(onBack = back) }
        composable(Routes.RECOVERY) { RecoveryScreen(onBack = back) }
        composable(Routes.NUTRITION) { NutritionScreen(onBack = back) }
        composable(Routes.SETTINGS) { SettingsScreen(onBack = back) }
    }
}

/**
 * Navigation déclenchée depuis le contenu d'un écran.
 * Vers un écran principal déjà présent dans la pile (ex. Programme → Calendrier → « Voir mon programme »),
 * on revient simplement en arrière ; sinon on bascule d'onglet ou on empile l'écran secondaire.
 */
fun NavHostController.navigateFromScreen(route: String) {
    val topLevel = TopLevelDestination.entries.firstOrNull { it.route == route }
    when {
        topLevel == null -> navigate(route) { launchSingleTop = true }
        isInBackStack(route) -> popBackStack(route, inclusive = false)
        else -> navigateToTopLevel(topLevel)
    }
}

private fun NavHostController.isInBackStack(route: String): Boolean =
    runCatching { getBackStackEntry(route) }.isSuccess

fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
