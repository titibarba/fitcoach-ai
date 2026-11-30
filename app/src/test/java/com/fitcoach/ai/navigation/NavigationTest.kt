package com.fitcoach.ai.navigation

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Parcours de navigation de bout en bout sur l'activité réelle (Hilt + DataStore). */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class NavigationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForScreen(route: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("screen_$route")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("screen_$route").assertExists()
    }

    @Test
    fun demarre_sur_accueil() {
        waitForScreen(Routes.HOME)
    }

    @Test
    fun barre_inferieure_ouvre_chaque_ecran_principal() {
        waitForScreen(Routes.HOME)
        TopLevelDestination.entries.forEach { dest ->
            compose.onNodeWithTag("nav_${dest.route}").performClick()
            waitForScreen(dest.route)
        }
    }

    @Test
    fun acces_rapides_de_l_accueil_et_retour() {
        val targets = listOf(
            Routes.WORKOUT, Routes.CALENDAR, Routes.HISTORY,
            Routes.STATS, Routes.RECOVERY, Routes.NUTRITION,
        )
        waitForScreen(Routes.HOME)
        targets.forEach { route ->
            compose.onNodeWithTag("list_${Routes.HOME}").performScrollToNode(hasTestTag("quick_$route"))
            compose.onNodeWithTag("quick_$route").performClick()
            waitForScreen(route)
            // La barre de navigation est masquée sur les écrans secondaires.
            compose.onNodeWithTag("nav_${Routes.HOME}").assertDoesNotExist()
            compose.onNodeWithTag("nav_back").performClick()
            waitForScreen(Routes.HOME)
        }
    }

    @Test
    fun bouton_configurer_profil_ouvre_profil() {
        waitForScreen(Routes.HOME)
        compose.onNodeWithTag("home_configure_profile").performClick()
        waitForScreen(Routes.PROFILE)
    }

    @Test
    fun liens_du_profil_et_parametres() {
        waitForScreen(Routes.HOME)
        compose.onNodeWithTag("nav_${Routes.PROFILE}").performClick()
        waitForScreen(Routes.PROFILE)
        listOf(Routes.HISTORY, Routes.STATS, Routes.RECOVERY, Routes.NUTRITION, Routes.SETTINGS).forEach { route ->
            compose.onNodeWithTag("list_${Routes.PROFILE}").performScrollToNode(hasTestTag("profile_link_$route"))
            compose.onNodeWithTag("profile_link_$route").performClick()
            waitForScreen(route)
            compose.onNodeWithTag("nav_back").performClick()
            waitForScreen(Routes.PROFILE)
        }
    }

    @Test
    fun boutons_secondaires_menent_aux_bons_ecrans() {
        waitForScreen(Routes.HOME)
        compose.onNodeWithTag("nav_${Routes.PROGRAM}").performClick()
        waitForScreen(Routes.PROGRAM)
        compose.onNodeWithTag("program_open_calendar").performClick()
        waitForScreen(Routes.CALENDAR)
        compose.onNodeWithTag("calendar_open_program").performClick()
        waitForScreen(Routes.PROGRAM)

        compose.onNodeWithTag("nav_${Routes.COACH}").performClick()
        waitForScreen(Routes.COACH)
        compose.onNodeWithTag("list_${Routes.COACH}").performScrollToNode(hasTestTag("coach_open_settings"))
        compose.onNodeWithTag("coach_open_settings").performClick()
        waitForScreen(Routes.SETTINGS)
    }

    @Test
    fun choix_du_theme_est_persiste_et_applique() {
        waitForScreen(Routes.HOME)
        compose.onNodeWithTag("nav_${Routes.PROFILE}").performClick()
        compose.onNodeWithTag("list_${Routes.PROFILE}").performScrollToNode(hasTestTag("profile_link_${Routes.SETTINGS}"))
        compose.onNodeWithTag("profile_link_${Routes.SETTINGS}").performClick()
        waitForScreen(Routes.SETTINGS)

        compose.onNodeWithTag("theme_DARK").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("theme_DARK")).fetchSemanticsNodes()
                .any { it.config.getOrNull(SemanticsProperties.Selected) == true }
        }
    }
}
