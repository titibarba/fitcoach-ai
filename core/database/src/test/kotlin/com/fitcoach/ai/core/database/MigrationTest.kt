package com.fitcoach.ai.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun migration_1_vers_2_conserve_le_profil_et_cree_les_nouvelles_tables() {
        helper.createDatabase(DB2, 1).apply {
            execSQL(
                """INSERT INTO user_profile (id, first_name, age, height_cm, weight_kg, sex, fitness_level,
                   experience, activities, available_days, sessions_per_week, session_minutes, location,
                   equipment, preferred_types, preferred_time, limitations_cipher, created_at, updated_at)
                   VALUES (1, 'Alex', 34, 178, 72.5, 'UNSPECIFIED', 'BEGINNER', 'NONE', '', 'MONDAY,FRIDAY',
                   2, 30, 'HOME', '', '', 'FLEXIBLE', 'chiffre', 1, 1)""",
            )
            execSQL("INSERT INTO fitness_goal (profile_id, goal, priority) VALUES (1, 'STRENGTH', 0)")
            close()
        }
        // Valide le schéma résultant contre schemas/2.json (tables, colonnes, index, clés étrangères).
        val db = helper.runMigrationsAndValidate(DB2, 2, true, *DatabaseMigrations.ALL)
        db.query("SELECT first_name, limitations_cipher FROM user_profile").use {
            it.moveToFirst()
            assertEquals("Alex", it.getString(0))
            assertEquals("chiffre", it.getString(1))
        }
        db.query("SELECT COUNT(*) FROM exercise").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        db.close()
    }

    @Test
    fun migration_2_vers_3_conserve_les_seances() {
        helper.createDatabase(DB3, 2).apply {
            execSQL("INSERT INTO workout_session (id, schedule_id, title, started_at, ended_at, active_duration_sec, perceived_effort, notes, status) VALUES (1, NULL, 'Ancienne', 1, 2, 1800, 7, '', 'COMPLETED')")
            execSQL(
                """INSERT INTO exercise (id, name_fr, name_en, description, category, pattern, primary_muscle, secondary_muscles,
                   difficulty, equipment, instructions_json, mistakes_json, easier_variant_id, easier_variant_label, harder_variant_id,
                   harder_variant_label, measurement, sets, reps_min, reps_max, duration_min_sec, duration_max_sec, rest_sec, per_side,
                   stressed_areas, is_custom, catalog_version) VALUES ('squat','Squat','Squat','d.','STRENGTH','SQUAT','QUADS','',1,'','[]','[]',
                   NULL,NULL,NULL,NULL,'REPS',3,8,12,NULL,NULL,60,0,'',0,1)""",
            )
            execSQL("INSERT INTO exercise_set (session_id, exercise_id, exercise_order, set_number, reps, weight_kg, duration_sec, distance_m, rpe, completed, skipped, completed_at) VALUES (1, 'squat', 0, 1, 10, 40.0, NULL, NULL, 7, 1, 0, 2)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB3, 3, true, *DatabaseMigrations.ALL)
        db.query("SELECT title, accumulated_active_sec, prescription_json FROM workout_session").use {
            it.moveToFirst()
            assertEquals("Ancienne", it.getString(0))
            assertEquals(0, it.getInt(1))
            assertEquals("", it.getString(2))
        }
        db.query("SELECT weight_kg, pain_reported FROM exercise_set").use {
            it.moveToFirst()
            assertEquals(40.0, it.getDouble(0), 0.0)
            assertEquals(0, it.getInt(1))
        }
        db.close()
    }

    @Test
    fun migration_3_vers_4_conserve_le_journal_de_recuperation() {
        helper.createDatabase(DB4, 3).apply {
            execSQL("INSERT INTO recovery_log (id, epoch_day, sleep_quality, fatigue, soreness, energy, motivation, resting_hr, sleep_minutes, notes_cipher, source) VALUES (1, 20000, 4, 2, 2, 4, 5, 58, 450, NULL, 'MANUAL')")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB4, 4, true, *DatabaseMigrations.ALL)
        db.query("SELECT fatigue, resting_hr, symptoms_cipher FROM recovery_log").use {
            it.moveToFirst()
            assertEquals(2, it.getInt(0))
            assertEquals(58, it.getInt(1))
            assertTrue(it.isNull(2))
        }
        db.close()
    }

    @Test
    fun migration_4_vers_5_ajoute_l_hydratation_sans_perte() {
        helper.createDatabase(DB5, 4).apply {
            execSQL("INSERT INTO body_measurement (id, epoch_day, weight_kg, body_fat_pct, waist_cm, source) VALUES (1, 20000, 72.5, NULL, NULL, 'MANUAL')")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB5, 5, true, *DatabaseMigrations.ALL)
        db.query("SELECT weight_kg FROM body_measurement").use { it.moveToFirst(); assertEquals(72.5, it.getDouble(0), 0.0) }
        db.execSQL("INSERT INTO hydration_log (epoch_day, water_ml) VALUES (20000, 750)")
        db.query("SELECT water_ml FROM hydration_log").use { it.moveToFirst(); assertEquals(750, it.getInt(0)) }
        db.close()
    }

    private companion object {
        const val DB5 = "migration-test-v5"
        const val DB4 = "migration-test-v4"
        const val DB3 = "migration-test-v3"
        const val DB2 = "migration-test-v2"
        const val DB = "migration-test"
    }
}
