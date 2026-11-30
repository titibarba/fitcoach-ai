package com.fitcoach.ai.navigation

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Vérifie que la navigation fonctionne sur plusieurs gabarits d'écran :
 * petit téléphone, tablette (rail de navigation) et paysage.
 */
abstract class ScreenSizeTestBase {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun navigation_principale_fonctionne() {
        TopLevelDestination.entries.forEach { dest ->
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("nav_${dest.route}")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("nav_${dest.route}").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("screen_${dest.route}")).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w320dp-h568dp-hdpi")
class SmallPhoneTest : ScreenSizeTestBase()

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w900dp-h1280dp-xhdpi")
class TabletTest : ScreenSizeTestBase()

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w891dp-h411dp-land-xxhdpi")
class LandscapePhoneTest : ScreenSizeTestBase()
