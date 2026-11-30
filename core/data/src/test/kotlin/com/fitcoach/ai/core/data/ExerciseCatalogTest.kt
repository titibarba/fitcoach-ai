package com.fitcoach.ai.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.data.catalog.AssetExerciseCatalogSource
import com.fitcoach.ai.core.data.repository.OfflineExerciseRepository
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.model.ExerciseCategory
import com.fitcoach.ai.core.model.Measurement
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Vérifie le catalogue réellement embarqué dans l'application. */
@RunWith(RobolectricTestRunner::class)
class ExerciseCatalogTest {

    private lateinit var db: FitCoachDatabase
    private lateinit var repo: OfflineExerciseRepository
    private val source = AssetExerciseCatalogSource(ApplicationProvider.getApplicationContext())

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = OfflineExerciseRepository(db.exerciseDao(), source)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun au_moins_150_exercices_tous_lisibles() = runTest {
        val all = repo.exercises.first()
        assertTrue("${all.size} exercices", all.size >= 150)
        assertEquals(source.load().exercises.size, all.size)
        assertEquals(all.size, all.map { it.id }.toSet().size)
    }

    @Test
    fun chaque_exercice_est_complet() = runTest {
        repo.exercises.first().forEach { e ->
            assertTrue(e.id, e.nameFr.isNotBlank() && e.nameEn.isNotBlank() && e.description.isNotBlank())
            assertTrue(e.id, e.instructions.size >= 3)
            assertTrue(e.id, e.commonMistakes.isNotEmpty())
            assertNotNull(e.id, e.easierVariant)
            assertNotNull(e.id, e.harderVariant)
            assertTrue(e.id, e.sets >= 1 && e.restSec >= 0)
            when (e.measurement) {
                Measurement.REPS -> assertTrue(e.id, e.repsMin != null && e.repsMax!! >= e.repsMin!!)
                Measurement.DURATION -> assertTrue(e.id, e.durationMinSec != null && e.durationMaxSec!! >= e.durationMinSec!!)
            }
        }
    }

    @Test
    fun variantes_pointent_vers_des_exercices_existants() = runTest {
        val all = repo.exercises.first()
        val ids = all.map { it.id }.toSet()
        all.forEach { e ->
            listOfNotNull(e.easierVariant?.exerciseId, e.harderVariant?.exerciseId).forEach {
                assertTrue("${e.id} -> $it", it in ids)
            }
        }
    }

    @Test
    fun toutes_les_categories_et_des_options_sans_materiel() = runTest {
        val all = repo.exercises.first()
        ExerciseCategory.entries.forEach { c -> assertTrue(c.name, all.count { it.category == c } >= 10) }
        assertTrue(all.count { it.equipment.isEmpty() } >= 60)
    }

    @Test
    fun tri_alphabetique_francais() = runTest {
        val names = repo.exercises.first().map { it.nameFr }
        val collator = java.text.Collator.getInstance(java.util.Locale.FRENCH).apply { strength = java.text.Collator.PRIMARY }
        assertEquals(names.sortedWith(collator), names)
    }

    @Test
    fun installation_idempotente_et_reinstallation_apres_effacement() = runTest {
        repo.ensureCatalogUpToDate()
        repo.ensureCatalogUpToDate()
        val n = source.load().exercises.size
        assertEquals(n, db.exerciseDao().countCatalogAtVersion(source.load().version))
        db.clearAllTables()
        assertEquals(n, repo.exercises.first().size)
    }

    @Test
    fun exercice_par_identifiant() = runTest {
        val pushUp = repo.exercise("push_up").first()!!
        assertEquals("Pompes", pushUp.nameFr)
        assertEquals("knee_push_up", pushUp.easierVariant!!.exerciseId)
    }
}
