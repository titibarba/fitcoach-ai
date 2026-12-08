package com.fitcoach.ai.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.fitcoach.ai.feature.onboarding.OnboardingScreen
import com.fitcoach.ai.feature.profile.ProfileEditScreen
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.feature.calendar.CalendarScreen
import com.fitcoach.ai.feature.coach.AssistantSettingsScreen
import com.fitcoach.ai.feature.coach.CoachScreen
import com.fitcoach.ai.feature.history.HistoryDetailScreen
import com.fitcoach.ai.feature.history.HistoryScreen
import com.fitcoach.ai.feature.home.HomeScreen
import com.fitcoach.ai.feature.library.ExerciseDetailScreen
import com.fitcoach.ai.feature.library.LibraryScreen
import com.fitcoach.ai.feature.nutrition.NutritionScreen
import com.fitcoach.ai.feature.profile.ProfileScreen
import com.fitcoach.ai.feature.program.ProgramScreen
import com.fitcoach.ai.feature.session.SessionDetailScreen
import com.fitcoach.ai.feature.recovery.RecoveryScreen
import com.fitcoach.ai.feature.settings.SettingsScreen
import com.fitcoach.ai.feature.stats.StatsScreen
import com.fitcoach.ai.feature.workout.WorkoutScreen

@Composable
fun FitCoachNavHost(
    navController: NavHostController,
    settings: AppSettings,
    startDestination: String,
    modifier: Modifier = Modifier,
) {
    val navigate: (String) -> Unit = { route -> navController.navigateFromScreen(route) }
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        composable(Routes.ONBOARDING) { OnboardingScreen() }
        composable(
            Routes.PROFILE_EDIT,
            arguments = listOf(navArgument(Routes.ARG_SECTION) { type = NavType.StringType }),
        ) { ProfileEditScreen(onBack = back) }
        composable(
            Routes.HISTORY_DETAIL,
            arguments = listOf(navArgument(Routes.ARG_SESSION_ID) { type = NavType.StringType }),
        ) {
            HistoryDetailScreen(onBack = back, onOpenExercise = { navController.navigate(Routes.exerciseDetail(it)) })
        }
        composable(
            Routes.SESSION_DETAIL,
            arguments = listOf(navArgument(Routes.ARG_SCHEDULE_ID) { type = NavType.StringType }),
        ) {
            SessionDetailScreen(
                onBack = back,
                onOpenExercise = { navController.navigate(Routes.exerciseDetail(it)) },
                onOpenWorkout = { navController.navigate(Routes.WORKOUT) { launchSingleTop = true } },
            )
        }
        composable(
            Routes.EXERCISE_DETAIL,
            arguments = listOf(navArgument(Routes.ARG_EXERCISE_ID) { type = NavType.StringType }),
        ) {
            ExerciseDetailScreen(
                onBack = back,
                onOpenExercise = { navController.navigate(Routes.exerciseDetail(it)) },
            )
        }
        composable(Routes.HOME) { HomeScreen(onNavigate = navigate) }
        composable(Routes.PROGRAM) { ProgramScreen(onNavigate = navigate) }
        composable(Routes.LIBRARY) { LibraryScreen(onOpenExercise = { navController.navigate(Routes.exerciseDetail(it)) }) }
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
        composable(Routes.SETTINGS) { SettingsScreen(onBack = back, onNavigate = navigate) }
        composable(Routes.ASSISTANT_SETTINGS) { AssistantSettingsScreen(onBack = back) }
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
        // L'accueil est toujours la racine une fois le profil créé.
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
