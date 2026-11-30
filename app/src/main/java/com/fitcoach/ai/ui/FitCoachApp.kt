package com.fitcoach.ai.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.fitcoach.ai.navigation.Routes
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.navigation.FitCoachNavHost
import com.fitcoach.ai.navigation.TopLevelDestination
import com.fitcoach.ai.navigation.navigateToTopLevel

/**
 * Coquille de l'application : barre inférieure sur téléphone, rail de navigation
 * sur tablette / pliable / paysage. Masquée sur les écrans secondaires
 * (dont l'entraînement en cours, pour un mode « focus »).
 */
@Composable
fun FitCoachApp(
    settings: AppSettings,
    hasProfile: Boolean,
    navController: NavHostController = rememberNavController(),
) {
    // Destination initiale figée au premier rendu ; les changements ultérieurs passent par la navigation.
    val startDestination = remember { if (hasProfile) Routes.HOME else Routes.ONBOARDING }
    LaunchedEffect(hasProfile) {
        val current = navController.currentDestination?.route ?: return@LaunchedEffect
        val target = when {
            hasProfile && current == Routes.ONBOARDING -> Routes.HOME
            !hasProfile && current != Routes.ONBOARDING -> Routes.ONBOARDING
            else -> null
        }
        if (target != null) {
            navController.navigate(target) { popUpTo(navController.graph.id) { inclusive = true } }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val currentTopLevel = TopLevelDestination.entries.firstOrNull { tl ->
        destination?.hierarchy?.any { it.route == tl.route } == true
    }
    val adaptiveType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
    val layoutType = if (currentTopLevel != null) adaptiveType else NavigationSuiteType.None

    NavigationSuiteScaffold(
        layoutType = layoutType,
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { dest ->
                val selected = dest == currentTopLevel
                item(
                    selected = selected,
                    onClick = { navController.navigateToTopLevel(dest) },
                    icon = {
                        Icon(if (selected) dest.selectedIcon else dest.icon, contentDescription = null)
                    },
                    label = { Text(dest.label) },
                    modifier = Modifier.testTag("nav_${dest.route}"),
                )
            }
        },
    ) {
        CompositionLocalProvider(LocalNavigationSuiteType provides layoutType) {
            FitCoachNavHost(navController = navController, settings = settings, startDestination = startDestination)
        }
    }
}

/** Type de navigation affiché (barre, rail ou aucune) : les écrans en déduisent les marges système à appliquer. */
val LocalNavigationSuiteType = staticCompositionLocalOf { NavigationSuiteType.None }
