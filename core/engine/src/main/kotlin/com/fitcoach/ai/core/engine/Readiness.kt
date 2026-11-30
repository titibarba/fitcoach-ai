package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.UserProfile

/** État de forme du jour : indicateur d'entraînement, jamais un diagnostic médical. */
enum class Readiness { GOOD, MODERATE, POOR, STOP }

/** Symptômes justifiant l'arrêt de l'effort et un avis médical. */
enum class WarningSymptom { CHEST_PAIN, DIZZINESS, UNUSUAL_BREATHLESSNESS, PALPITATIONS, ACUTE_PAIN, ILLNESS_FEVER }

/** Ressenti du jour, échelles 1 à 5 (null = non renseigné). */
data class DailyCheckIn(
    val sleepQuality: Int? = null,
    val fatigue: Int? = null,
    val soreness: Int? = null,
    val energy: Int? = null,
    val motivation: Int? = null,
    val symptoms: Set<WarningSymptom> = emptySet(),
)

data class ReadinessAssessment(val readiness: Readiness, val messages: List<String>)

object ReadinessAssessor {

    fun assess(c: DailyCheckIn): ReadinessAssessment {
        if (c.symptoms.isNotEmpty()) {
            return ReadinessAssessment(
                Readiness.STOP,
                listOf(
                    "Vous signalez un symptôme inhabituel : ne faites pas d'effort aujourd'hui.",
                    "Consultez un professionnel de la santé. En cas de douleur thoracique, de malaise ou de " +
                        "difficulté à respirer, appelez le 911 (ou le numéro d'urgence local).",
                ),
            )
        }
        var score = 0
        c.fatigue?.let { if (it >= 5) score += 2 else if (it == 4) score += 1 }
        c.sleepQuality?.let { if (it <= 1) score += 2 else if (it == 2) score += 1 }
        c.soreness?.let { if (it >= 5) score += 2 else if (it == 4) score += 1 }
        c.energy?.let { if (it <= 1) score += 2 else if (it == 2) score += 1 }
        c.motivation?.let { if (it <= 1) score += 1 }
        return when {
            score >= 4 -> ReadinessAssessment(Readiness.POOR, listOf(
                "Fatigue importante : séance allégée ou récupération active recommandée.",
                "Si la fatigue persiste plusieurs jours, réduisez l'entraînement et parlez-en à un professionnel de la santé.",
            ))
            score >= 2 -> ReadinessAssessment(Readiness.MODERATE, listOf("Forme moyenne : volume légèrement réduit aujourd'hui."))
            else -> ReadinessAssessment(Readiness.GOOD, emptyList())
        }
    }
}

/** Adapte une séance prévue à l'état du jour ou au temps disponible. */
class SessionAdapter(private val catalog: List<Exercise>, private val profile: UserProfile) {

    fun adaptForReadiness(session: SessionPrescription, readiness: Readiness): SessionPrescription? = when (readiness) {
        Readiness.GOOD -> session
        Readiness.MODERATE -> session.copy(
            exercises = session.exercises.map {
                if (it.block == SessionBlock.MAIN) it.copy(
                    sets = (it.sets - 1).coerceAtLeast(1),
                    targetRpe = it.targetRpe?.minus(1),
                    durationSec = if (it.sets == 1 && it.durationSec != null) (it.durationSec * 0.8).toInt() else it.durationSec,
                ) else it
            },
            intensity = if (session.intensity == Intensity.HIGH) Intensity.MODERATE else session.intensity,
            notes = session.notes + "Séance allégée selon votre forme du jour.",
        )
        // Fatigue importante : récupération active à la place de la séance prévue.
        Readiness.POOR -> SessionBuilder(catalog, profile)
            .build(SessionFocus.MOBILITY, session.plannedMinutes.coerceIn(15, 30))
            .copy(title = "Récupération active", notes = listOf("Remplace la séance prévue en raison de la fatigue signalée."))
        Readiness.STOP -> null
    }

    /** « Je n'ai que 20 minutes » : même type de séance, reconstruite pour la durée disponible. */
    fun adaptDuration(session: SessionPrescription, minutes: Int, seed: Int = 0): SessionPrescription =
        SessionBuilder(catalog, profile).build(session.focus, minutes, seed,
            if (session.isDeload) WeekPhase.DELOAD else WeekPhase.BUILD)
}
