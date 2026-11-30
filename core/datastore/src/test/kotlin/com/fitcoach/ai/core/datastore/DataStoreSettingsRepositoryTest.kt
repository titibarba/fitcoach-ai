package com.fitcoach.ai.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.core.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DataStoreSettingsRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var file: File
    private lateinit var repository: DataStoreSettingsRepository

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        file = File(tmp.root, "settings.preferences_pb")
        repository = DataStoreSettingsRepository(
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }),
        )
    }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `valeurs par defaut quand aucune preference`() = runBlocking {
        assertEquals(AppSettings(), repository.settings.first())
    }

    @Test
    fun `les preferences sont persistees`() = runBlocking {
        repository.setThemeMode(ThemeMode.DARK)
        repository.setDynamicColor(true)
        repository.setKeepScreenOnDuringWorkout(false)
        repository.setOnboardingCompleted(true)

        val s = repository.settings.first()
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertTrue(s.dynamicColor)
        assertEquals(false, s.keepScreenOnDuringWorkout)
        assertTrue(s.onboardingCompleted)
    }

    @Test
    fun `les preferences survivent a une nouvelle instance`() = runBlocking {
        repository.setThemeMode(ThemeMode.LIGHT)
        // Libère réellement le fichier avant de rouvrir (simule un redémarrage de l'app).
        scope.coroutineContext[Job]!!.cancelAndJoin()

        val newScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val reopened = DataStoreSettingsRepository(
            PreferenceDataStoreFactory.create(scope = newScope, produceFile = { file }),
        )
        assertEquals(ThemeMode.LIGHT, reopened.settings.first().themeMode)
        newScope.cancel()
    }

    @Test
    fun `reinitialisation retablit les valeurs par defaut`() = runBlocking {
        repository.setThemeMode(ThemeMode.DARK)
        repository.setOnboardingCompleted(true)
        repository.resetAll()
        assertEquals(AppSettings(), repository.settings.first())
    }
}
