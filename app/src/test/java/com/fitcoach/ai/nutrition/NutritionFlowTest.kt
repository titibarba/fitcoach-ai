package com.fitcoach.ai.nutrition

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.core.data.repository.NutritionRepository
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class NutritionFlowTest : AppTestBase() {

    @Inject lateinit var nutrition: NutritionRepository

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun openNutrition() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROFILE}")
        lazyClick(Routes.PROFILE, "profile_link_${Routes.NUTRITION}")
        waitForScreen(Routes.NUTRITION)
        waitForTag("nutrition_disclaimer")
    }

    @Test
    fun desactive_par_defaut_puis_reperes_hydratation_et_poids() {
        openNutrition()
        assertTrue(exists("nutrition_activation"))
        assertFalse(exists("nutrition_energy"))
        lazyClick(Routes.NUTRITION, "nutrition_enable")
        waitForTag("nutrition_energy")
        // Profil de test : 34 ans, 178 cm, 72,5 kg, sexe non précisé, force + endurance.
        compose.onNodeWithTag("nutrition_energy", useUnmergedTree = true).assertTextContains("kcal", substring = true)
        compose.onNodeWithTag("nutrition_protein", useUnmergedTree = true).assertTextContains("115 à 145 g")

        lazyClick(Routes.NUTRITION, "water_add_250")
        lazyClick(Routes.NUTRITION, "water_add_500")
        eventually { runBlocking { nutrition.water.first().last().ml } == 750 }
        eventually { runCatching { compose.onNodeWithTag("water_today", useUnmergedTree = true).assertTextContains("0,75 L", substring = true) }.isSuccess }

        compose.onNodeWithTag("list_${Routes.NUTRITION}").performScrollToNode(hasTestTag("weight_input"))
        compose.onNodeWithTag("weight_input").performTextInput("74,5")
        lazyClick(Routes.NUTRITION, "weight_save")
        eventually { storedProfile()!!.weightKg == 74.5 }
        assertEquals(listOf(74.5), runBlocking { nutrition.weights.first() }.map { it.kg })
    }

    @Test
    fun trouble_alimentaire_aucun_chiffre_orientation_professionnelle() {
        openNutrition()
        lazyClick(Routes.NUTRITION, "screen_eating_disorder")
        lazyClick(Routes.NUTRITION, "nutrition_enable")
        waitForTag("nutrition_professional")
        assertFalse(exists("nutrition_energy"))
        assertFalse(exists("nutrition_protein"))
        compose.onNodeWithTag("nutrition_professional", useUnmergedTree = true).assertTextContains("nutritionniste", substring = true)
    }

    @Test
    fun desactivation_efface_les_reponses_et_suppression_des_donnees() {
        runBlocking { nutrition.enable(com.fitcoach.ai.core.engine.NutritionScreening(medicalCondition = true)); nutrition.addWater(500) }
        openNutrition()
        lazyClick(Routes.NUTRITION, "nutrition_delete")
        click("nutrition_confirm_delete")
        eventually { runBlocking { nutrition.water.first().last().ml } == 0 }
        lazyClick(Routes.NUTRITION, "nutrition_disable")
        waitForTag("nutrition_activation")
        val s = runBlocking { nutrition.settings.first() }
        assertFalse(s.enabled || s.screening.medicalCondition)
    }
}
