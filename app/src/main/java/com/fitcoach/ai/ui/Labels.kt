package com.fitcoach.ai.ui

import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.ProfileError
import com.fitcoach.ai.core.model.ProfileLimits
import com.fitcoach.ai.core.model.ProfileSection
import com.fitcoach.ai.core.model.SessionDuration
import com.fitcoach.ai.core.model.Sex
import com.fitcoach.ai.core.model.SportActivity
import com.fitcoach.ai.core.model.TimeOfDay
import com.fitcoach.ai.core.model.TrainingExperience
import com.fitcoach.ai.core.model.TrainingLocation
import com.fitcoach.ai.core.model.TrainingType
import java.time.DayOfWeek

/** Libellés français des valeurs du domaine (le module model reste indépendant de la langue). */
val Sex.label get() = when (this) {
    Sex.FEMALE -> "Femme"; Sex.MALE -> "Homme"; Sex.UNSPECIFIED -> "Non précisé"
}

val FitnessLevel.label get() = when (this) {
    FitnessLevel.BEGINNER -> "Débutant"
    FitnessLevel.INTERMEDIATE -> "Intermédiaire"
    FitnessLevel.ADVANCED -> "Avancé"
}

val FitnessLevel.description get() = when (this) {
    FitnessLevel.BEGINNER -> "Peu ou pas d'activité régulière ces derniers mois"
    FitnessLevel.INTERMEDIATE -> "Activité régulière, 1 à 3 fois par semaine"
    FitnessLevel.ADVANCED -> "Entraînement structuré, 4 fois ou plus par semaine"
}

val TrainingExperience.label get() = when (this) {
    TrainingExperience.NONE -> "Aucune"
    TrainingExperience.LESS_THAN_ONE_YEAR -> "Moins d'un an"
    TrainingExperience.ONE_TO_THREE_YEARS -> "1 à 3 ans"
    TrainingExperience.MORE_THAN_THREE_YEARS -> "Plus de 3 ans"
}

val FitnessGoalType.label get() = when (this) {
    FitnessGoalType.GENERAL_FITNESS -> "Condition physique générale"
    FitnessGoalType.STRENGTH -> "Force"
    FitnessGoalType.MUSCLE_GAIN -> "Masse musculaire"
    FitnessGoalType.ENDURANCE -> "Endurance"
    FitnessGoalType.CARDIO_CAPACITY -> "Capacité cardiovasculaire"
    FitnessGoalType.FAT_LOSS -> "Réduire la masse grasse"
    FitnessGoalType.MOBILITY -> "Mobilité"
    FitnessGoalType.POSTURE -> "Posture"
    FitnessGoalType.LONG_TERM_HEALTH -> "Santé à long terme"
}

val SportActivity.label get() = when (this) {
    SportActivity.RUNNING -> "Course"
    SportActivity.CYCLING -> "Vélo"
    SportActivity.SWIMMING -> "Natation"
    SportActivity.WALKING -> "Marche"
    SportActivity.HIKING -> "Randonnée"
    SportActivity.WEIGHT_TRAINING -> "Musculation"
    SportActivity.YOGA -> "Yoga"
    SportActivity.TEAM_SPORTS -> "Sports collectifs"
    SportActivity.RACKET_SPORTS -> "Sports de raquette"
    SportActivity.MARTIAL_ARTS -> "Arts martiaux"
    SportActivity.SKIING -> "Ski"
    SportActivity.CLIMBING -> "Escalade"
    SportActivity.DANCE -> "Danse"
}

val Equipment.label get() = when (this) {
    Equipment.DUMBBELLS -> "Haltères"
    Equipment.BARBELL -> "Barre et disques"
    Equipment.KETTLEBELL -> "Kettlebell"
    Equipment.RESISTANCE_BANDS -> "Bandes élastiques"
    Equipment.MACHINES -> "Machines guidées"
    Equipment.BENCH -> "Banc"
    Equipment.PULL_UP_BAR -> "Barre de traction"
    Equipment.STATIONARY_BIKE -> "Vélo stationnaire"
    Equipment.TREADMILL -> "Tapis de course"
    Equipment.ROWER -> "Rameur"
    Equipment.BICYCLE -> "Vélo (extérieur)"
    Equipment.JUMP_ROPE -> "Corde à sauter"
    Equipment.YOGA_MAT -> "Tapis de sol"
}

val TrainingLocation.label get() = when (this) {
    TrainingLocation.HOME -> "Maison"
    TrainingLocation.GYM -> "Salle de sport"
    TrainingLocation.OUTDOOR -> "Extérieur"
    TrainingLocation.MIXED -> "Variable"
}

val SessionDuration.label get() = "$minutes min"

val TrainingType.label get() = when (this) {
    TrainingType.STRENGTH -> "Musculation"
    TrainingType.CARDIO -> "Cardio"
    TrainingType.MOBILITY -> "Mobilité"
}

val TimeOfDay.label get() = when (this) {
    TimeOfDay.MORNING -> "Matin"
    TimeOfDay.NOON -> "Midi"
    TimeOfDay.EVENING -> "Soir"
    TimeOfDay.FLEXIBLE -> "Variable"
}

val BodyArea.label get() = when (this) {
    BodyArea.NECK -> "Cou"
    BodyArea.SHOULDER -> "Épaule"
    BodyArea.ELBOW -> "Coude"
    BodyArea.WRIST -> "Poignet"
    BodyArea.UPPER_BACK -> "Haut du dos"
    BodyArea.LOWER_BACK -> "Bas du dos"
    BodyArea.HIP -> "Hanche"
    BodyArea.KNEE -> "Genou"
    BodyArea.ANKLE -> "Cheville"
}

val DayOfWeek.shortLabel get() = when (this) {
    DayOfWeek.MONDAY -> "Lun"; DayOfWeek.TUESDAY -> "Mar"; DayOfWeek.WEDNESDAY -> "Mer"
    DayOfWeek.THURSDAY -> "Jeu"; DayOfWeek.FRIDAY -> "Ven"; DayOfWeek.SATURDAY -> "Sam"
    DayOfWeek.SUNDAY -> "Dim"
}

val ProfileSection.label get() = when (this) {
    ProfileSection.BODY -> "À propos de vous"
    ProfileSection.EXPERIENCE -> "Niveau et expérience"
    ProfileSection.GOALS -> "Objectifs"
    ProfileSection.AVAILABILITY -> "Disponibilités"
    ProfileSection.EQUIPMENT -> "Lieu et matériel"
    ProfileSection.PREFERENCES -> "Préférences et limitations"
}

val ProfileError.message get() = when (this) {
    ProfileError.FIRST_NAME_TOO_LONG -> "${ProfileLimits.FIRST_NAME_MAX} caractères maximum"
    ProfileError.AGE_REQUIRED -> "Indiquez votre âge"
    ProfileError.AGE_OUT_OF_RANGE -> "Âge accepté : ${ProfileLimits.AGE.first} à ${ProfileLimits.AGE.last} ans"
    ProfileError.HEIGHT_REQUIRED -> "Indiquez votre taille"
    ProfileError.HEIGHT_OUT_OF_RANGE ->
        "Taille acceptée : ${ProfileLimits.HEIGHT_CM.first} à ${ProfileLimits.HEIGHT_CM.last} cm"
    ProfileError.WEIGHT_REQUIRED -> "Indiquez votre poids"
    ProfileError.WEIGHT_OUT_OF_RANGE ->
        "Poids accepté : ${ProfileLimits.WEIGHT_KG.start.toInt()} à ${ProfileLimits.WEIGHT_KG.endInclusive.toInt()} kg"
    ProfileError.GOAL_REQUIRED -> "Choisissez au moins un objectif"
    ProfileError.DAY_REQUIRED -> "Choisissez au moins une journée"
    ProfileError.SESSIONS_OUT_OF_RANGE -> "Le nombre de séances doit tenir dans vos journées disponibles"
    ProfileError.NOTES_TOO_LONG -> "${ProfileLimits.NOTES_MAX} caractères maximum"
}

val com.fitcoach.ai.core.model.MuscleGroup.label get() = when (this) {
    com.fitcoach.ai.core.model.MuscleGroup.CHEST -> "Pectoraux"
    com.fitcoach.ai.core.model.MuscleGroup.LATS -> "Grands dorsaux"
    com.fitcoach.ai.core.model.MuscleGroup.UPPER_BACK -> "Haut du dos"
    com.fitcoach.ai.core.model.MuscleGroup.TRAPS -> "Trapèzes"
    com.fitcoach.ai.core.model.MuscleGroup.SHOULDERS -> "Épaules"
    com.fitcoach.ai.core.model.MuscleGroup.BICEPS -> "Biceps"
    com.fitcoach.ai.core.model.MuscleGroup.TRICEPS -> "Triceps"
    com.fitcoach.ai.core.model.MuscleGroup.FOREARMS -> "Avant-bras"
    com.fitcoach.ai.core.model.MuscleGroup.ABS -> "Abdominaux"
    com.fitcoach.ai.core.model.MuscleGroup.OBLIQUES -> "Obliques"
    com.fitcoach.ai.core.model.MuscleGroup.LOWER_BACK -> "Bas du dos"
    com.fitcoach.ai.core.model.MuscleGroup.GLUTES -> "Fessiers"
    com.fitcoach.ai.core.model.MuscleGroup.QUADS -> "Quadriceps"
    com.fitcoach.ai.core.model.MuscleGroup.HAMSTRINGS -> "Ischio-jambiers"
    com.fitcoach.ai.core.model.MuscleGroup.ADDUCTORS -> "Adducteurs"
    com.fitcoach.ai.core.model.MuscleGroup.HIP_ABDUCTORS -> "Moyens fessiers"
    com.fitcoach.ai.core.model.MuscleGroup.CALVES -> "Mollets"
    com.fitcoach.ai.core.model.MuscleGroup.HIP_FLEXORS -> "Fléchisseurs de hanche"
    com.fitcoach.ai.core.model.MuscleGroup.NECK -> "Cou"
    com.fitcoach.ai.core.model.MuscleGroup.CARDIO -> "Système cardiovasculaire"
    com.fitcoach.ai.core.model.MuscleGroup.FULL_BODY -> "Corps entier"
}

val com.fitcoach.ai.core.model.ExerciseCategory.label get() = when (this) {
    com.fitcoach.ai.core.model.ExerciseCategory.STRENGTH -> "Musculation"
    com.fitcoach.ai.core.model.ExerciseCategory.CARDIO -> "Cardio"
    com.fitcoach.ai.core.model.ExerciseCategory.MOBILITY -> "Mobilité"
    com.fitcoach.ai.core.model.ExerciseCategory.CORE -> "Gainage"
}

val com.fitcoach.ai.core.model.EquipmentFilter.label get() = when (this) {
    com.fitcoach.ai.core.model.EquipmentFilter.ANY -> "Tout matériel"
    com.fitcoach.ai.core.model.EquipmentFilter.MY_EQUIPMENT -> "Mon matériel"
    com.fitcoach.ai.core.model.EquipmentFilter.NO_EQUIPMENT -> "Sans matériel"
}

fun difficultyLabel(level: Int) = when (level) {
    1 -> "Débutant"; 2 -> "Intermédiaire"; else -> "Avancé"
}

fun formatSeconds(totalSec: Int): String = when {
    totalSec < 60 -> "$totalSec s"
    totalSec % 60 == 0 -> "${totalSec / 60} min"
    else -> "${totalSec / 60} min ${totalSec % 60}"
}

/** Ex. « 3 séries × 8–12 répétitions par côté » ou « 1 × 20–40 min ». */
fun com.fitcoach.ai.core.model.Exercise.doseLabel(): String {
    val side = if (perSide) " par côté" else ""
    return when (measurement) {
        com.fitcoach.ai.core.model.Measurement.REPS -> {
            val reps = if (repsMin == repsMax) "$repsMin" else "$repsMin–$repsMax"
            "$sets ${if (sets > 1) "séries" else "série"} × $reps répétitions$side"
        }
        com.fitcoach.ai.core.model.Measurement.DURATION -> {
            val lo = durationMinSec ?: 0
            val hi = durationMaxSec ?: lo
            val range = if (lo == hi) formatSeconds(lo)
            else if (lo % 60 == 0 && hi % 60 == 0) "${lo / 60}–${hi / 60} min" else "$lo–$hi s"
            if (sets == 1) "$range$side" else "$sets × $range$side"
        }
    }
}

fun com.fitcoach.ai.core.model.Exercise.equipmentLabel(): String =
    if (equipment.isEmpty()) "Sans matériel" else equipment.sorted().joinToString(", ") { it.label }

val com.fitcoach.ai.core.engine.SessionFocus.label get() = when (this) {
    com.fitcoach.ai.core.engine.SessionFocus.FULL_BODY -> "Corps entier"
    com.fitcoach.ai.core.engine.SessionFocus.UPPER_BODY -> "Haut du corps"
    com.fitcoach.ai.core.engine.SessionFocus.LOWER_BODY -> "Bas du corps"
    com.fitcoach.ai.core.engine.SessionFocus.CARDIO_ENDURANCE -> "Endurance"
    com.fitcoach.ai.core.engine.SessionFocus.CARDIO_INTERVALS -> "Intervalles"
    com.fitcoach.ai.core.engine.SessionFocus.MOBILITY -> "Mobilité"
}

val com.fitcoach.ai.core.engine.Intensity.label get() = when (this) {
    com.fitcoach.ai.core.engine.Intensity.LOW -> "Intensité légère"
    com.fitcoach.ai.core.engine.Intensity.MODERATE -> "Intensité modérée"
    com.fitcoach.ai.core.engine.Intensity.HIGH -> "Intensité élevée"
}

val com.fitcoach.ai.core.engine.SessionBlock.label get() = when (this) {
    com.fitcoach.ai.core.engine.SessionBlock.WARM_UP -> "Échauffement"
    com.fitcoach.ai.core.engine.SessionBlock.MAIN -> "Corps de séance"
    com.fitcoach.ai.core.engine.SessionBlock.CONDITIONING -> "Endurance complémentaire"
    com.fitcoach.ai.core.engine.SessionBlock.COOL_DOWN -> "Retour au calme"
}

val com.fitcoach.ai.core.data.repository.ScheduleStatus.label get() = when (this) {
    com.fitcoach.ai.core.data.repository.ScheduleStatus.PLANNED -> "Prévue"
    com.fitcoach.ai.core.data.repository.ScheduleStatus.DONE -> "Réalisée"
    com.fitcoach.ai.core.data.repository.ScheduleStatus.SKIPPED -> "Sautée"
    com.fitcoach.ai.core.data.repository.ScheduleStatus.MOVED -> "Déplacée"
}

/** Ex. « 3 × 8–12 · repos 1 min 30 · effort 8/10 ». */
fun com.fitcoach.ai.core.engine.PrescribedExercise.doseLabel(): String = buildList {
    val side = if (perSide) " /côté" else ""
    val duration = durationSec
    val work = when {
        duration != null -> formatSeconds(duration)
        repsMin != null && repsMin == repsMax -> "$repsMin"
        repsMin != null -> "$repsMin–$repsMax"
        else -> ""
    }
    add(if (sets > 1) "$sets × $work$side" else "$work$side")
    if (restSec > 0 && sets > 1) add("repos ${formatSeconds(restSec)}")
    targetRpe?.let { add("effort $it/10") }
}.joinToString(" · ")

private val dayFormatter = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.CANADA_FRENCH)
private val shortFormatter = java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.CANADA_FRENCH)

fun java.time.LocalDate.longLabel(): String = format(dayFormatter).replaceFirstChar { it.uppercase() }
fun java.time.LocalDate.shortLabel(): String = format(shortFormatter)

val com.fitcoach.ai.core.engine.StatsPeriod.label get() = when (this) {
    com.fitcoach.ai.core.engine.StatsPeriod.WEEK -> "7 jours"
    com.fitcoach.ai.core.engine.StatsPeriod.MONTH -> "30 jours"
    com.fitcoach.ai.core.engine.StatsPeriod.QUARTER -> "90 jours"
    com.fitcoach.ai.core.engine.StatsPeriod.YEAR -> "1 an"
}

private val dayAxis = java.time.format.DateTimeFormatter.ofPattern("EEE d", java.util.Locale.CANADA_FRENCH)
private val monthAxis = java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.CANADA_FRENCH)
private val monthYear = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.CANADA_FRENCH)

/** Libellé court (axe) et détaillé (sélection) d'une période de graphique. */
fun bucketLabels(start: java.time.LocalDate, bucket: com.fitcoach.ai.core.engine.Bucket): Pair<String, String> = when (bucket) {
    com.fitcoach.ai.core.engine.Bucket.DAY -> start.format(dayAxis) to start.longLabel()
    com.fitcoach.ai.core.engine.Bucket.WEEK -> start.shortLabel() to "Semaine du ${start.shortLabel()}"
    com.fitcoach.ai.core.engine.Bucket.MONTH -> start.format(monthAxis) to start.format(monthYear).replaceFirstChar { it.uppercase() }
}

fun monthTitle(date: java.time.LocalDate): String = date.format(monthYear).replaceFirstChar { it.uppercase() }

fun formatKgValue(v: Double): String = if (v % 1.0 == 0.0) "${v.toInt()} kg" else "${"%.1f".format(v).replace('.', ',')} kg"

/** Accord en nombre : « 1 série », « 3 séries ». */
fun plural(n: Int, singular: String, pluralForm: String = singular + "s") = "$n ${if (n > 1) pluralForm else singular}"
