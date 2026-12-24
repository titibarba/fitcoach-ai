package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.Sex
import com.fitcoach.ai.core.model.UserProfile
import kotlin.math.roundToInt

/** Questions de sécurité posées avant tout chiffre. Une réponse positive : aucun chiffre, avis d'un professionnel. */
data class NutritionScreening(
    val pregnantOrBreastfeeding: Boolean = false,
    val eatingDisorder: Boolean = false,
    val medicalCondition: Boolean = false,
) {
    val requiresProfessional: Boolean get() = pregnantOrBreastfeeding || eatingDisorder || medicalCondition
}

enum class EnergyStrategy { MAINTENANCE, MODERATE_DEFICIT, SLIGHT_SURPLUS, RECOMPOSITION }

/** Repères (fourchettes), jamais une prescription. */
data class NutritionGuidance(
    /** false : aucun chiffre n'est donné, seulement l'orientation vers un professionnel et des repères généraux. */
    val numbersAvailable: Boolean,
    val strategy: EnergyStrategy? = null,
    val restingKcal: Int? = null,
    val maintenanceKcal: IntRange? = null,
    val energyKcal: IntRange? = null,
    val proteinGrams: IntRange? = null,
    val waterMl: IntRange? = null,
    /** Eau supplémentaire par heure d'entraînement. */
    val waterPerTrainingHourMl: Int? = null,
    val bmi: Double? = null,
    val explanations: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

/**
 * Estimations prudentes et transparentes :
 * - dépense au repos : équation de Mifflin-St Jeor ;
 * - niveau d'activité : selon le volume d'entraînement hebdomadaire prévu ;
 * - perte de gras : déficit modéré de 10 à 20 %, jamais sous la dépense au repos ni sous un plancher de sécurité,
 *   et aucun déficit si l'IMC est bas ;
 * - protéines : 1,0 à 2,0 g/kg selon les objectifs (poids de référence plafonné si l'IMC dépasse 30) ;
 * - eau : 30 à 35 ml/kg par jour, plus environ 500 ml par heure d'entraînement.
 */
object NutritionEstimator {
    const val MIN_AGE = 18
    private const val PROFESSIONAL =
        "Pour un avis personnalisé, consultez une ou un nutritionniste (au Québec : membre de l'Ordre des diététistes-nutritionnistes) ou votre médecin."

    fun estimate(profile: UserProfile, screening: NutritionScreening): NutritionGuidance {
        val heightM = profile.heightCm / 100.0
        val bmi = profile.weightKg / (heightM * heightM)
        if (profile.age < MIN_AGE) {
            return NutritionGuidance(
                numbersAvailable = false, bmi = null,
                warnings = listOf("Moins de 18 ans : les besoins dépendent de la croissance ; aucun chiffre n'est proposé. $PROFESSIONAL"),
            )
        }
        if (screening.requiresProfessional) {
            val reason = when {
                screening.eatingDisorder -> "En cas de trouble alimentaire, présent ou passé, des cibles chiffrées peuvent être nuisibles."
                screening.pregnantOrBreastfeeding -> "La grossesse et l'allaitement modifient les besoins de façon importante."
                else -> "Une condition médicale peut demander des recommandations spécifiques."
            }
            return NutritionGuidance(numbersAvailable = false, bmi = null, warnings = listOf("$reason Aucun chiffre n'est donc proposé. $PROFESSIONAL"))
        }

        val sexConstant = when (profile.sex) { Sex.MALE -> 5.0; Sex.FEMALE -> -161.0; Sex.UNSPECIFIED -> -78.0 }
        val resting = 10 * profile.weightKg + 6.25 * profile.heightCm - 5 * profile.age + sexConstant
        val weeklyMinutes = profile.sessionsPerWeek * profile.sessionDuration.minutes
        val activity = when {
            weeklyMinutes < 75 -> 1.3
            weeklyMinutes < 150 -> 1.45
            weeklyMinutes < 300 -> 1.6
            else -> 1.75
        }
        val maintenance = resting * activity
        val goals = profile.goals.toSet()
        val wantsLoss = FitnessGoalType.FAT_LOSS in goals
        val wantsGain = FitnessGoalType.MUSCLE_GAIN in goals
        val warnings = mutableListOf<String>()
        val explanations = mutableListOf(
            "Dépense au repos estimée à ${round50(resting)} kcal (équation de Mifflin-St Jeor : âge, taille, poids" +
                (if (profile.sex == Sex.UNSPECIFIED) ", sexe non précisé : valeur intermédiaire" else ", sexe") + ").",
            "Activité : ${weeklyMinutes} min d'entraînement prévues par semaine (facteur ${"%.2f".format(activity).replace('.', ',')}).",
        )
        val floor = when (profile.sex) { Sex.MALE -> 1500.0; Sex.FEMALE -> 1200.0; Sex.UNSPECIFIED -> 1350.0 }

        var strategy = when {
            wantsLoss && wantsGain -> EnergyStrategy.RECOMPOSITION
            wantsLoss -> EnergyStrategy.MODERATE_DEFICIT
            wantsGain -> EnergyStrategy.SLIGHT_SURPLUS
            else -> EnergyStrategy.MAINTENANCE
        }
        if (bmi < 18.5) {
            warnings += "Votre IMC (${fmt1(bmi)}) est sous la zone habituelle : aucune restriction n'est proposée. $PROFESSIONAL"
            if (strategy == EnergyStrategy.MODERATE_DEFICIT || strategy == EnergyStrategy.RECOMPOSITION) strategy = EnergyStrategy.MAINTENANCE
        } else if (bmi < 20 && strategy == EnergyStrategy.MODERATE_DEFICIT) {
            warnings += "Votre poids est déjà dans le bas de la zone habituelle : on vise le maintien plutôt qu'une perte."
            strategy = EnergyStrategy.MAINTENANCE
        }
        if (bmi >= 35) warnings += "Les équations sont moins précises à ce niveau d'IMC. $PROFESSIONAL"
        if (profile.age >= 70) warnings += "Après 70 ans, les besoins varient beaucoup d'une personne à l'autre. $PROFESSIONAL"

        val (lowF, highF) = when (strategy) {
            EnergyStrategy.MAINTENANCE -> 0.95 to 1.05
            EnergyStrategy.RECOMPOSITION -> 0.90 to 1.0
            EnergyStrategy.MODERATE_DEFICIT -> 0.80 to 0.90
            EnergyStrategy.SLIGHT_SURPLUS -> 1.05 to 1.10
        }
        val minimum = maxOf(resting, floor)
        var low = maxOf(maintenance * lowF, minimum)
        var high = maxOf(maintenance * highF, low + 100)
        if (strategy == EnergyStrategy.MODERATE_DEFICIT && maintenance * lowF < minimum) {
            explanations += "Le déficit est limité pour ne jamais descendre sous votre dépense au repos ni sous ${floor.toInt()} kcal."
        }
        explanations += when (strategy) {
            EnergyStrategy.MAINTENANCE -> "Objectif : maintien du poids."
            EnergyStrategy.RECOMPOSITION -> "Perte de gras et prise de muscle : léger déficit au plus, protéines élevées et musculation régulière."
            EnergyStrategy.MODERATE_DEFICIT -> "Perte de gras : déficit modéré (10 à 20 %), visez au plus 0,5 à 1 % du poids par semaine."
            EnergyStrategy.SLIGHT_SURPLUS -> "Prise de muscle : léger surplus (5 à 10 %) ; une prise de 0,25 à 0,5 % du poids par mois suffit."
        }

        // Protéines : poids de référence plafonné à un IMC de 30 pour éviter des cibles excessives.
        val refWeight = if (bmi > 30) 30 * heightM * heightM else profile.weightKg
        var (pLow, pHigh) = when {
            wantsGain || FitnessGoalType.STRENGTH in goals -> 1.6 to 2.0
            wantsLoss -> 1.4 to 2.0
            FitnessGoalType.ENDURANCE in goals || FitnessGoalType.CARDIO_CAPACITY in goals -> 1.2 to 1.6
            else -> 1.0 to 1.4
        }
        if (profile.age >= 65) pLow = maxOf(pLow, 1.2)
        explanations += "Protéines : ${fmt1(pLow)} à ${fmt1(pHigh)} g par kg" + (if (bmi > 30) " (poids de référence ${refWeight.roundToInt()} kg)" else "") +
            ", réparties sur 3 ou 4 repas."
        explanations += "Eau : 30 à 35 ml par kg et par jour, plus environ 500 ml par heure d'entraînement (davantage s'il fait chaud)."

        return NutritionGuidance(
            numbersAvailable = true,
            strategy = strategy,
            restingKcal = round50(resting),
            maintenanceKcal = round50(maintenance * 0.95)..round50(maintenance * 1.05),
            energyKcal = round50(low)..round50(high),
            proteinGrams = round5(refWeight * pLow)..round5(refWeight * pHigh),
            waterMl = round100(profile.weightKg * 30)..round100(profile.weightKg * 35),
            waterPerTrainingHourMl = 500,
            bmi = bmi,
            explanations = explanations,
            warnings = warnings,
        )
    }

    /**
     * Rythme de variation du poids : alerte si la perte dépasse 1 % par semaine (moyenne sur au moins 2 semaines).
     * [weights] : (jour, kg) triés par date.
     */
    fun weightTrendWarning(weights: List<Pair<Long, Double>>): String? {
        if (weights.size < 2) return null
        val (d0, w0) = weights.first()
        val (d1, w1) = weights.last()
        val days = d1 - d0
        if (days < 14) return null
        val weeklyPct = (w1 - w0) / w0 * 100 / (days / 7.0)
        return when {
            weeklyPct < -1.0 -> "Perte de poids rapide (${fmt1(-weeklyPct)} % par semaine) : ralentissez le rythme et parlez-en à un professionnel de la santé."
            weeklyPct > 1.0 -> "Prise de poids rapide (${fmt1(weeklyPct)} % par semaine) : si ce n'est pas voulu, parlez-en à un professionnel de la santé."
            else -> null
        }
    }

    private fun round50(v: Double) = ((v / 50).roundToInt() * 50)
    private fun round5(v: Double) = ((v / 5).roundToInt() * 5)
    private fun round100(v: Double) = ((v / 100).roundToInt() * 100)
    fun fmt1(v: Double) = "%.1f".format(v).replace('.', ',')
}
