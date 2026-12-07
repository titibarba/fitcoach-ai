package com.fitcoach.ai

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ActivityScenario
import com.fitcoach.ai.core.data.repository.PlanRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.UserProfile
import dagger.hilt.android.testing.HiltAndroidRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import java.time.DayOfWeek
import javax.inject.Inject

object TestProfiles {
    val sample: UserProfile = ProfileDraft(
        firstName = "Alex", ageText = "34", heightText = "178", weightText = "72,5",
        goals = listOf(FitnessGoalType.STRENGTH, FitnessGoalType.ENDURANCE),
        availableDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        equipment = setOf(Equipment.DUMBBELLS),
    ).toProfile(0L)
}

/**
 * Lance la vraie MainActivity (Hilt, Room en mémoire) après avoir éventuellement
 * inséré un profil, pour tester l'application telle que l'utilisateur la voit.
 */
abstract class AppTestBase {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject
    lateinit var profileRepository: ProfileRepository

    @Inject
    lateinit var planRepository: PlanRepository

    /** Génère aussi le programme (comme à la fin de l'assistant). */
    protected open val seedPlan: Boolean = true

    protected open val seedProfile: UserProfile? = TestProfiles.sample

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun launchApp() {
        hiltRule.inject()
        seedProfile?.let {
            runBlocking {
                profileRepository.saveProfile(it)
                if (seedPlan) planRepository.generatePlan()
            }
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun closeApp() {
        scenario?.close()
    }

    /** Simule une fermeture complète de l'écran puis une réouverture de l'application. */
    protected fun relaunchApp() {
        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    protected fun onActivity(block: (MainActivity) -> Unit) = scenario!!.onActivity(block)

    protected fun storedProfile(): UserProfile? = runBlocking { profileRepository.profile.first() }

    protected fun waitForTag(tag: String, timeoutMs: Long = 5_000) {
        // Arbre non fusionné : trouve aussi les textes d'erreur intégrés aux champs de saisie.
        compose.waitUntil(timeoutMs) {
            compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * Attend une condition sur les données (base, WorkManager…). Sous Robolectric, le fil du test est
     * le fil principal : il faut faire avancer sa boucle ([waitForIdle]) pour que les coroutines
     * de l'application progressent, ce que `waitUntil` ne fait pas.
     */
    protected fun eventually(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            compose.waitForIdle()
            if (condition()) return
            check(System.currentTimeMillis() < deadline) { "Condition non satisfaite après $timeoutMs ms" }
            Thread.sleep(50)
        }
    }

    protected fun waitForScreen(route: String, timeoutMs: Long = 5_000) {
        waitForTag("screen_$route", timeoutMs)
        // L'accueil se remplit en plusieurs temps (profil, programme, statistiques) : attendre qu'il soit
        // complet avant d'interagir, sinon les éléments se décalent sous le doigt (machines lentes, CI).
        if (route == com.fitcoach.ai.navigation.Routes.HOME && seedProfile != null && seedPlan) {
            // La carte peut être sous la ligne de flottaison (paysage, petit écran) : y défiler, puis remonter.
            val list = "list_${com.fitcoach.ai.navigation.Routes.HOME}"
            eventually(maxOf(timeoutMs, 15_000)) {
                runCatching { compose.onNodeWithTag(list).performScrollToNode(hasTestTag("home_next_session")) }.isSuccess
            }
            compose.onNodeWithTag(list).performScrollToIndex(0)
        }
    }

    /** Clic sur un élément d'une colonne défilante classique. */
    protected fun scrollAndClick(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    /**
     * Clic sur un élément d'une LazyColumn (écran [screenTag]). Après défilement, l'élément peut se
     * retrouver sous la barre de titre (la liste défile dessous) : on déclenche donc l'action de clic
     * d'accessibilité, comme TalkBack, plutôt qu'un toucher à des coordonnées.
     */
    protected fun lazyClick(screenTag: String, tag: String) {
        compose.onNodeWithTag("list_$screenTag").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    protected fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
    }
}
