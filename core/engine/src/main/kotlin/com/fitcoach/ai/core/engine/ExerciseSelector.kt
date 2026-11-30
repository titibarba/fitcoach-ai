package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.ExerciseCategory
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.MovementPattern
import com.fitcoach.ai.core.model.MuscleGroup
import com.fitcoach.ai.core.model.TrainingLocation
import com.fitcoach.ai.core.model.UserProfile

/**
 * Filtre de sécurité et de faisabilité commun à toutes les sélections :
 * matériel disponible, zones signalées exclues, difficulté adaptée, précautions selon l'âge.
 */
class ExerciseSelector(catalog: List<Exercise>, private val profile: UserProfile) {

    private val level = profile.fitnessLevel

    /** Exercices autorisés pour cet utilisateur. */
    val allowed: List<Exercise> = catalog.filter { e ->
        e.isDoableWith(profile.equipment) &&
            e.conflictsWith(profile.limitations).isEmpty() &&
            e.difficulty <= maxDifficulty() &&
            !(e.pattern == MovementPattern.PLYOMETRIC && !plyometricsAllowed())
    }

    private fun maxDifficulty() = when (level) {
        FitnessLevel.BEGINNER -> 2
        FitnessLevel.INTERMEDIATE -> 2
        FitnessLevel.ADVANCED -> 3
    }

    private fun targetDifficulty() = when (level) {
        FitnessLevel.BEGINNER -> 1
        FitnessLevel.INTERMEDIATE -> 2
        FitnessLevel.ADVANCED -> 3
    }

    /** Pas de sauts pour les débutants ni, par prudence, à partir de 60 ans (sauf niveau avancé). */
    fun plyometricsAllowed(): Boolean =
        level != FitnessLevel.BEGINNER && (profile.age < 60 || level == FitnessLevel.ADVANCED)

    /** Intervalles à haute intensité : prudence pour les débutants et à partir de 60 ans. */
    fun highIntensityAllowed(): Boolean =
        level != FitnessLevel.BEGINNER && (profile.age < 60 || level == FitnessLevel.ADVANCED)

    /**
     * Meilleur candidat pour un schéma de mouvement. [seed] fait varier le choix entre séances
     * de la semaine ; il reste identique d'une semaine à l'autre du bloc pour mesurer la progression.
     */
    fun pick(
        patterns: List<MovementPattern>,
        exclude: Set<String>,
        seed: Int,
        muscles: Set<MuscleGroup> = emptySet(),
        categories: Set<ExerciseCategory> = setOf(ExerciseCategory.STRENGTH, ExerciseCategory.CORE),
    ): Exercise? {
        val candidates = allowed.filter {
            it.pattern in patterns && it.category in categories && it.id !in exclude &&
                (muscles.isEmpty() || it.primaryMuscle in muscles)
        }
        if (candidates.isEmpty()) return null
        val ranked = candidates.sortedWith(
            compareBy<Exercise> { score(it) }.thenBy { it.id },
        )
        val bestScore = score(ranked.first())
        val top = ranked.takeWhile { score(it) <= bestScore + 1 }.take(3)
        return top[Math.floorMod(seed, top.size)]
    }

    /** Score plus faible = meilleur. */
    private fun score(e: Exercise): Int {
        var s = kotlin.math.abs(e.difficulty - targetDifficulty()) * 2
        // À la salle, privilégier le matériel ; à la maison, ce qui est disponible suffit.
        if (profile.location == TrainingLocation.GYM && e.equipment.isEmpty()) s += 1
        // Le matériel possédé enrichit la séance (charges progressives) plutôt que le poids du corps seul.
        if (profile.equipment.isNotEmpty() && e.equipment.isEmpty() && e.category == ExerciseCategory.STRENGTH) s += 1
        return s
    }

    fun byId(id: String): Exercise? = allowed.firstOrNull { it.id == id }
}
