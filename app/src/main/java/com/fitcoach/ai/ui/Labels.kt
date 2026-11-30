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
