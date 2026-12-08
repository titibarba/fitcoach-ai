package com.fitcoach.ai.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector

/** Routes de navigation de l'application (12 écrans). */
object Routes {
    const val HOME = "home"
    const val PROGRAM = "program"
    const val CALENDAR = "calendar"
    const val WORKOUT = "workout"
    const val LIBRARY = "library"
    const val HISTORY = "history"
    const val STATS = "stats"
    const val COACH = "coach"
    const val RECOVERY = "recovery"
    const val NUTRITION = "nutrition"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val ONBOARDING = "onboarding"
    const val ASSISTANT_SETTINGS = "assistant_settings"
    const val PROFILE_EDIT = "profile_edit/{section}"
    const val ARG_SECTION = "section"
    const val EXERCISE_DETAIL = "exercise/{exerciseId}"
    const val ARG_EXERCISE_ID = "exerciseId"
    const val SESSION_DETAIL = "session/{scheduleId}"
    const val ARG_SCHEDULE_ID = "scheduleId"
    const val HISTORY_DETAIL = "history/{sessionId}"
    const val ARG_SESSION_ID = "sessionId"

    fun historyDetail(id: Long) = "history/$id"

    fun sessionDetail(id: Long) = "session/$id"

    fun exerciseDetail(id: String) = "exercise/$id"

    fun profileEdit(section: com.fitcoach.ai.core.model.ProfileSection) = "profile_edit/${section.name}"

    val all = listOf(
        HOME, PROGRAM, CALENDAR, WORKOUT, LIBRARY, HISTORY,
        STATS, COACH, RECOVERY, NUTRITION, PROFILE, SETTINGS,
    )
}

/** Destinations de la barre de navigation inférieure (ou du rail sur grand écran). */
enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    HOME(Routes.HOME, "Accueil", Icons.Outlined.Home, Icons.Filled.Home),
    PROGRAM(Routes.PROGRAM, "Programme", Icons.Outlined.FitnessCenter, Icons.Filled.FitnessCenter),
    LIBRARY(Routes.LIBRARY, "Exercices", Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Filled.MenuBook),
    COACH(Routes.COACH, "Coach IA", Icons.Outlined.AutoAwesome, Icons.Filled.AutoAwesome),
    PROFILE(Routes.PROFILE, "Profil", Icons.Outlined.Person, Icons.Filled.Person),
}
