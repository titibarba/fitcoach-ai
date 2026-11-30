package com.fitcoach.ai.library

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.TestProfiles
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.PhysicalLimitations
import com.fitcoach.ai.core.model.UserProfile
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class LibraryTest : AppTestBase() {

    // Profil : haltères uniquement, genou signalé.
    override val seedProfile: UserProfile = TestProfiles.sample.copy(
        limitations = PhysicalLimitations(areas = setOf(BodyArea.KNEE)),
    )

    private fun openLibrary() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.LIBRARY}")
        waitForScreen(Routes.LIBRARY)
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("exercise_push_up"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
                runCatching { compose.onNodeWithTag("library_count").assertTextContains("sur 153", substring = true) }.isSuccess
        }
    }

    private fun count(text: String) =
        compose.onNodeWithTag("library_count").assertTextContains(text, substring = true)

    private fun openExercise(id: String) {
        lazyClick(Routes.LIBRARY, "exercise_$id")
        waitForScreen("exercise_detail")
        waitForTag("exercise_dose")
    }

    @Test
    fun la_bibliotheque_contient_tout_le_catalogue() {
        openLibrary()
        count("153 exercice(s) sur 153")
    }

    @Test
    fun recherche_sans_accents() {
        openLibrary()
        compose.onNodeWithTag("library_search").performTextInput("developpe couche")
        // « Développé couché aux haltères » et « Développé couché à la barre ».
        count("2 exercice(s)")
        waitForTag("exercise_db_bench_press")
        waitForTag("exercise_bb_bench_press")
    }

    @Test
    fun filtres_categorie_difficulte_et_reinitialisation() {
        openLibrary()
        click("filter_category_CARDIO")
        count("24 exercice(s)")
        click("filter_difficulty_1")
        compose.onNodeWithTag("library_count").assertTextContains("sur 153", substring = true)
        lazyClick(Routes.LIBRARY, "library_reset")
        count("153 exercice(s)")
    }

    @Test
    fun filtre_mon_materiel_exclut_la_barre() {
        openLibrary()
        click("filter_equipment_MY_EQUIPMENT")
        compose.onNodeWithTag("list_${Routes.LIBRARY}").performScrollToNode(hasTestTag("exercise_goblet_squat"))
        compose.onNodeWithTag("exercise_bb_back_squat").assertDoesNotExist()
    }

    @Test
    fun recherche_sans_resultat() {
        openLibrary()
        compose.onNodeWithTag("library_search").performTextInput("zzzz")
        waitForTag("library_empty")
    }

    @Test
    fun fiche_detaillee_et_navigation_vers_la_variante() {
        openLibrary()
        openExercise("push_up")
        compose.onNodeWithTag("exercise_dose").assertTextEquals("3 séries × 8–15 répétitions · repos 1 min 15")
        compose.onNodeWithTag("muscle_map").assertExists()
        compose.onNodeWithTag("instruction_0").assertExists()
        lazyClick("exercise_detail", "variant_easier")
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithTag("variant_harder", useUnmergedTree = false) }.isSuccess &&
                compose.onAllNodes(hasTestTag("exercise_dose")).fetchSemanticsNodes().size == 1 &&
                runCatching { compose.onNodeWithTag("exercise_dose").assertTextContains("8–15", substring = true) }.isSuccess
        }
        click("nav_back")
        waitForTag("exercise_dose")
        compose.onNodeWithTag("exercise_dose").assertTextEquals("3 séries × 8–15 répétitions · repos 1 min 15")
    }

    @Test
    fun avertissement_si_zone_signalee_et_materiel_manquant() {
        openLibrary()
        compose.onNodeWithTag("library_search").performTextInput("squat arriere")
        openExercise("bb_back_squat")
        compose.onNodeWithTag("limitation_warning").assertExists()
        compose.onNodeWithTag("missing_equipment").assertTextContains("barre", substring = true)
    }

    @Test
    fun pas_d_avertissement_sans_conflit() {
        openLibrary()
        openExercise("band_face_pull")
        compose.onNodeWithTag("limitation_warning").assertDoesNotExist()
    }
}
