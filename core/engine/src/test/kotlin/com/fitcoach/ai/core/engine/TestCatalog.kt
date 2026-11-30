package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.ExerciseCategory
import com.fitcoach.ai.core.model.ExerciseVariant
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.Measurement
import com.fitcoach.ai.core.model.MovementPattern
import com.fitcoach.ai.core.model.MuscleGroup
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.UserProfile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.time.DayOfWeek

/** Le vrai catalogue embarqué dans l'application, lu depuis les sources. */
object TestCatalog {
    val exercises: List<Exercise> by lazy {
        val root = Json.parseToJsonElement(File("../data/src/main/assets/exercise_catalog.json").readText()).jsonObject
        root["exercises"]!!.jsonArray.map { it.jsonObject.toExercise() }
    }

    private fun JsonObject.s(k: String) = this[k]!!.jsonPrimitive.content
    private fun JsonObject.list(k: String) = this[k]!!.jsonArray.map { it.jsonPrimitive.content }
    private fun JsonObject.variant(k: String) = this[k]?.jsonObject?.let {
        ExerciseVariant(it["exerciseId"]?.jsonPrimitive?.contentOrNull, it["label"]?.jsonPrimitive?.contentOrNull)
    }

    private fun JsonObject.toExercise() = Exercise(
        id = s("id"), nameFr = s("nameFr"), nameEn = s("nameEn"), description = s("description"),
        category = ExerciseCategory.valueOf(s("category")), pattern = MovementPattern.valueOf(s("pattern")),
        primaryMuscle = MuscleGroup.valueOf(s("primaryMuscle")),
        secondaryMuscles = list("secondaryMuscles").map(MuscleGroup::valueOf).toSet(),
        difficulty = this["difficulty"]!!.jsonPrimitive.int,
        equipment = list("equipment").map(Equipment::valueOf).toSet(),
        instructions = list("instructions"), commonMistakes = list("commonMistakes"),
        easierVariant = variant("easierVariant"), harderVariant = variant("harderVariant"),
        measurement = Measurement.valueOf(s("measurement")), sets = this["sets"]!!.jsonPrimitive.int,
        repsMin = this["repsMin"]?.jsonPrimitive?.intOrNull, repsMax = this["repsMax"]?.jsonPrimitive?.intOrNull,
        durationMinSec = this["durationMinSec"]?.jsonPrimitive?.intOrNull,
        durationMaxSec = this["durationMaxSec"]?.jsonPrimitive?.intOrNull,
        restSec = this["restSec"]!!.jsonPrimitive.int, perSide = this["perSide"]!!.jsonPrimitive.boolean,
        stressedAreas = list("stressedAreas").map(BodyArea::valueOf).toSet(),
    )

    fun byId(id: String) = exercises.first { it.id == id }
}

fun profile(
    level: FitnessLevel = FitnessLevel.INTERMEDIATE,
    goals: List<FitnessGoalType> = listOf(FitnessGoalType.GENERAL_FITNESS),
    days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    sessions: Int? = null,
    minutes: Int = 45,
    equipment: Set<Equipment> = emptySet(),
    areas: Set<BodyArea> = emptySet(),
    age: Int = 35,
): UserProfile = ProfileDraft(
    ageText = age.toString(), heightText = "175", weightText = "75",
    fitnessLevel = level, goals = goals, availableDays = days, sessionsPerWeekOverride = sessions,
    sessionDuration = com.fitcoach.ai.core.model.SessionDuration.entries.first { it.minutes == minutes },
    equipment = equipment, limitedAreas = areas,
).toProfile(0L)
