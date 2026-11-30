package com.fitcoach.ai.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Garde-fou des mises à jour : chaque version du schéma exportée dans `schemas/`
 * doit pouvoir être migrée vers la version courante sans perte de données.
 * À chaque nouvelle version : ajouter la migration dans [DatabaseMigrations] et un test ici.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        FitCoachDatabase::class.java,
    )

    @Test
    fun schema_v1_exporte_et_donnees_conservees_a_l_ouverture() {
        helper.createDatabase(DB, 1).apply {
            execSQL(
                """INSERT INTO user_profile (id, first_name, age, height_cm, weight_kg, sex, fitness_level,
                   experience, activities, available_days, sessions_per_week, session_minutes, location,
                   equipment, preferred_types, preferred_time, limitations_cipher, created_at, updated_at)
                   VALUES (1, 'Alex', 34, 178, 72.5, 'UNSPECIFIED', 'BEGINNER', 'NONE', '', 'MONDAY,FRIDAY',
                   2, 30, 'HOME', '', '', 'FLEXIBLE', NULL, 1, 1)""",
            )
            execSQL("INSERT INTO fitness_goal (profile_id, goal, priority) VALUES (1, 'STRENGTH', 0)")
            close()
        }
        // Ouvre avec la configuration de production (toutes les migrations) et valide le schéma.
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java, DB)
            .addMigrations(*DatabaseMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        val count = db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM fitness_goal").use {
            it.moveToFirst(); it.getInt(0)
        }
        assertEquals(1, count)
        db.close()
    }

    private companion object {
        const val DB = "migration-test"
    }
}
