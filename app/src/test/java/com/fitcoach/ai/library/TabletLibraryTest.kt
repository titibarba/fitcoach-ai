package com.fitcoach.ai.library

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Bibliothèque sur tablette en paysage : ouvrir une fiche, revenir, en ouvrir une autre. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w1280dp-h800dp-land-mdpi")
class TabletLibraryTest : AppTestBase() {

    private fun open(id: String) {
        lazyClick(Routes.LIBRARY, "exercise_$id")
        waitForScreen("exercise_detail")
        waitForTag("muscle_map", 10_000)
    }

    @Test
    fun ouvrir_plusieurs_fiches_successivement() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.LIBRARY}")
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithTag("library_count").assertTextContains("sur 153", substring = true) }.isSuccess
        }
        open("bulgarian_split_squat")
        click("nav_back")
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("screen_exercise_detail")).fetchSemanticsNodes().isEmpty() }
        open("easy_run")
        compose.onNodeWithTag("muscle_map").assertExists()
    }

    @Test
    fun meme_parcours_apres_profil_et_parametres() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROFILE}")
        waitForScreen(Routes.PROFILE)
        lazyClick(Routes.PROFILE, "profile_link_${Routes.SETTINGS}")
        waitForScreen(Routes.SETTINGS)
        click("nav_back")
        waitForTag("nav_${Routes.LIBRARY}")
        click("nav_${Routes.LIBRARY}")
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithTag("library_count").assertTextContains("sur 153", substring = true) }.isSuccess
        }
        open("bulgarian_split_squat")
        click("nav_back")
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("screen_exercise_detail")).fetchSemanticsNodes().isEmpty() }
        open("easy_run")
    }
}
