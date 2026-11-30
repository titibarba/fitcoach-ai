package com.fitcoach.ai.navigation

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Vérifie que la navigation fonctionne sur plusieurs gabarits d'écran :
 * petit téléphone, tablette (rail de navigation) et paysage.
 */
abstract class ScreenSizeTestBase : AppTestBase() {
    @Test
    fun navigation_principale_fonctionne() {
        TopLevelDestination.entries.forEach { dest ->
            waitForTag("nav_${dest.route}")
            click("nav_${dest.route}")
            waitForScreen(dest.route)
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
