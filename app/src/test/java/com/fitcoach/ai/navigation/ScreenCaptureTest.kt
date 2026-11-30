package com.fitcoach.ai.navigation

import android.graphics.Bitmap
import android.graphics.Canvas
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
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Rendu réel des écrans principaux (moteur graphique natif de Robolectric),
 * enregistré dans app/build/screenshots/ pour la revue visuelle.
 */
abstract class ScreenCaptureBase(private val suffix: String) {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        compose.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "${name}_$suffix.png").outputStream().use {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun open(route: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("nav_$route")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("nav_$route").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("screen_$route")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun capture_ecrans() {
        open(Routes.HOME); capture("01_accueil")
        open(Routes.PROGRAM); capture("02_programme")
        open(Routes.COACH); capture("03_coach")
        open(Routes.PROFILE); capture("04_profil")
        compose.onNodeWithTag("profile_link_${Routes.SETTINGS}").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("screen_${Routes.SETTINGS}")).fetchSemanticsNodes().isNotEmpty() }
        capture("05_parametres")
    }
}

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-notnight-xxhdpi")
class PhoneLightCapture : ScreenCaptureBase("telephone_clair")

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-night-xxhdpi")
class PhoneDarkCapture : ScreenCaptureBase("telephone_sombre")

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w1280dp-h800dp-land-night-mdpi")
class TabletDarkCapture : ScreenCaptureBase("tablette_sombre")
