package com.fitcoach.ai.feature.settings

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.core.designsystem.theme.FitCoachTheme
import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.core.model.ThemeMode
import com.fitcoach.ai.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Tests du formulaire de paramètres (composant sans état). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsContentTest {

    @get:Rule
    val compose = createComposeRule()

    private var themeChanges = mutableListOf<ThemeMode>()
    private var dynamicChanges = mutableListOf<Boolean>()
    private var keepOnChanges = mutableListOf<Boolean>()

    private fun setContent(settings: AppSettings, dynamicSupported: Boolean = true) {
        compose.setContent {
            FitCoachTheme {
                SettingsContent(
                    settings = settings,
                    dynamicColorSupported = dynamicSupported,
                    onBack = {},
                    onThemeModeChange = { themeChanges += it },
                    onDynamicColorChange = { dynamicChanges += it },
                    onKeepScreenOnChange = { keepOnChanges += it },
                )
            }
        }
    }

    @Test
    fun le_theme_courant_est_selectionne_et_le_clic_remonte_le_choix() {
        setContent(AppSettings(themeMode = ThemeMode.LIGHT))
        compose.onNodeWithTag("theme_LIGHT").assertIsSelected()
        compose.onNodeWithTag("theme_DARK").performClick()
        compose.waitForIdle()
        assertEquals(listOf(ThemeMode.DARK), themeChanges)
        compose.onNodeWithTag("theme_SYSTEM").performClick()
        compose.waitForIdle()
        assertEquals(listOf(ThemeMode.DARK, ThemeMode.SYSTEM), themeChanges)
    }

    @Test
    fun interrupteurs_refletent_l_etat_et_remontent_les_changements() {
        setContent(AppSettings(dynamicColor = false, keepScreenOnDuringWorkout = true))
        compose.onNodeWithTag("switch_dynamic_color").assertIsOff().performClick()
        compose.onNodeWithTag("list_${Routes.SETTINGS}").performScrollToNode(hasTestTag("switch_keep_screen_on"))
        compose.onNodeWithTag("switch_keep_screen_on").assertIsOn().performClick()
        assertEquals(listOf(true), dynamicChanges)
        assertEquals(listOf(false), keepOnChanges)
    }

    @Test
    fun couleurs_dynamiques_desactivees_si_non_supportees() {
        setContent(AppSettings(dynamicColor = true), dynamicSupported = false)
        compose.onNodeWithTag("switch_dynamic_color").assertIsNotEnabled().assertIsOff()
    }
}
