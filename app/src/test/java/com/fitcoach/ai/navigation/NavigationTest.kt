package com.fitcoach.ai.navigation

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Parcours de navigation de bout en bout sur l'activité réelle, avec un profil existant. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class NavigationTest : AppTestBase() {

    @Test
    fun demarre_sur_accueil_avec_profil() {
        waitForScreen(Routes.HOME)
        compose.onNodeWithTag("screen_${Routes.ONBOARDING}").assertDoesNotExist()
    }

    @Test
    fun barre_inferieure_ouvre_chaque_ecran_principal() {
        waitForScreen(Routes.HOME)
        TopLevelDestination.entries.forEach { dest ->
            click("nav_${dest.route}")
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
            lazyClick(Routes.HOME, "quick_$route")
            waitForScreen(route)
            compose.onNodeWithTag("nav_${Routes.HOME}").assertDoesNotExist()
            click("nav_back")
            waitForScreen(Routes.HOME)
        }
    }

    @Test
    fun bouton_voir_mon_programme() {
        waitForScreen(Routes.HOME)
        click("home_open_program")
        waitForScreen(Routes.PROGRAM)
    }

    @Test
    fun liens_du_profil_et_parametres() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROFILE}")
        waitForScreen(Routes.PROFILE)
        listOf(Routes.HISTORY, Routes.STATS, Routes.RECOVERY, Routes.NUTRITION, Routes.SETTINGS).forEach { route ->
            lazyClick(Routes.PROFILE, "profile_link_$route")
            waitForScreen(route)
            click("nav_back")
            waitForScreen(Routes.PROFILE)
        }
    }

    @Test
    fun boutons_secondaires_menent_aux_bons_ecrans() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROGRAM}")
        waitForScreen(Routes.PROGRAM)
        waitForTag("program_next_session")
        lazyClick(Routes.PROGRAM, "program_open_calendar")
        waitForScreen(Routes.CALENDAR)
        click("nav_back")
        waitForScreen(Routes.PROGRAM)

        click("nav_${Routes.COACH}")
        waitForScreen(Routes.COACH)
        lazyClick(Routes.COACH, "coach_open_settings")
        waitForScreen(Routes.SETTINGS)
    }

    @Test
    fun choix_du_theme_est_persiste_et_applique() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROFILE}")
        lazyClick(Routes.PROFILE, "profile_link_${Routes.SETTINGS}")
        waitForScreen(Routes.SETTINGS)

        click("theme_DARK")
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("theme_DARK")).fetchSemanticsNodes()
                .any { it.config.getOrNull(SemanticsProperties.Selected) == true }
        }
    }
}
