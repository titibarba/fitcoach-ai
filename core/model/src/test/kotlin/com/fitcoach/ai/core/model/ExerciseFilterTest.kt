package com.fitcoach.ai.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseFilterTest {

    private fun ex(
        id: String, fr: String, en: String = id,
        category: ExerciseCategory = ExerciseCategory.STRENGTH,
        primary: MuscleGroup = MuscleGroup.CHEST,
        secondary: Set<MuscleGroup> = emptySet(),
        difficulty: Int = 1,
        equipment: Set<Equipment> = emptySet(),
        stressed: Set<BodyArea> = emptySet(),
    ) = Exercise(
        id, fr, en, "desc.", category, MovementPattern.HORIZONTAL_PUSH, primary, secondary, difficulty,
        equipment, listOf("a", "b", "c"), listOf("x"), null, null, Measurement.REPS, 3, 8, 12, null, null,
        60, false, stressed,
    )

    private val pushUp = ex("push_up", "Pompes", "Push-up", secondary = setOf(MuscleGroup.TRICEPS), difficulty = 2)
    private val bench = ex("bb_bench", "Développé couché à la barre", "Barbell bench press", difficulty = 3,
        equipment = setOf(Equipment.BARBELL, Equipment.BENCH))
    private val dbPress = ex("db_press", "Développé épaules aux haltères", "Dumbbell shoulder press",
        primary = MuscleGroup.SHOULDERS, secondary = setOf(MuscleGroup.TRICEPS), equipment = setOf(Equipment.DUMBBELLS))
    private val run = ex("run", "Course", "Run", category = ExerciseCategory.CARDIO, primary = MuscleGroup.CARDIO,
        stressed = setOf(BodyArea.KNEE))
    private val skull = ex("skull", "Barre au front", "Skull crusher", primary = MuscleGroup.TRICEPS,
        equipment = setOf(Equipment.DUMBBELLS, Equipment.BENCH))
    private val all = listOf(pushUp, bench, dbPress, run, skull)

    @Test
    fun `recherche insensible aux accents et a la casse`() {
        assertEquals(listOf(dbPress), ExerciseFilter(query = "EPAULES").apply(all, emptySet()))
        assertEquals(listOf(bench, dbPress), ExerciseFilter(query = "developpe").apply(all, emptySet()))
    }

    @Test
    fun `recherche en anglais et par plusieurs mots`() {
        assertEquals(listOf(bench), ExerciseFilter(query = "bench barbell").apply(all, emptySet()))
    }

    @Test
    fun `filtre par categorie`() {
        assertEquals(listOf(run), ExerciseFilter(category = ExerciseCategory.CARDIO).apply(all, emptySet()))
    }

    @Test
    fun `filtre par muscle avec principaux en premier`() {
        val r = ExerciseFilter(muscle = MuscleGroup.TRICEPS).apply(all, emptySet())
        assertEquals(listOf(skull, dbPress, pushUp), r)
    }

    @Test
    fun `filtre mon materiel exige tout le materiel requis`() {
        val mine = setOf(Equipment.DUMBBELLS)
        val r = ExerciseFilter(equipment = EquipmentFilter.MY_EQUIPMENT).apply(all, mine)
        assertEquals(setOf(pushUp, dbPress, run), r.toSet())
        assertFalse(skull.isDoableWith(mine))
        assertTrue(skull.isDoableWith(mine + Equipment.BENCH))
    }

    @Test
    fun `filtre sans materiel et difficulte combines`() {
        val r = ExerciseFilter(equipment = EquipmentFilter.NO_EQUIPMENT, difficulty = 1).apply(all, emptySet())
        assertEquals(listOf(run), r)
    }

    @Test
    fun `filtre inactif par defaut`() {
        assertFalse(ExerciseFilter().isActive)
        assertTrue(ExerciseFilter(difficulty = 2).isActive)
        assertEquals(all.size, ExerciseFilter().apply(all, emptySet()).size)
    }

    @Test
    fun `conflit avec les limitations declarees`() {
        val lim = PhysicalLimitations(areas = setOf(BodyArea.KNEE, BodyArea.WRIST))
        assertEquals(setOf(BodyArea.KNEE), run.conflictsWith(lim))
        assertTrue(bench.conflictsWith(lim).isEmpty())
    }
}
