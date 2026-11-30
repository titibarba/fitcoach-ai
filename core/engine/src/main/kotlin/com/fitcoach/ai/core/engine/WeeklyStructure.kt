package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.TrainingType
import com.fitcoach.ai.core.model.UserProfile
import java.time.DayOfWeek
import kotlin.math.abs
import kotlin.math.floor

/** Part relative de musculation, cardio et mobilité dans la semaine (somme = 1). */
data class TrainingMix(val strength: Double, val cardio: Double, val mobility: Double)

object WeeklyStructure {

    private val goalShares: Map<FitnessGoalType, Triple<Double, Double, Double>> = mapOf(
        FitnessGoalType.GENERAL_FITNESS to Triple(0.45, 0.40, 0.15),
        FitnessGoalType.STRENGTH to Triple(0.80, 0.10, 0.10),
        FitnessGoalType.MUSCLE_GAIN to Triple(0.80, 0.10, 0.10),
        FitnessGoalType.ENDURANCE to Triple(0.25, 0.65, 0.10),
        FitnessGoalType.CARDIO_CAPACITY to Triple(0.25, 0.65, 0.10),
        FitnessGoalType.FAT_LOSS to Triple(0.45, 0.45, 0.10),
        FitnessGoalType.MOBILITY to Triple(0.20, 0.10, 0.70),
        FitnessGoalType.POSTURE to Triple(0.45, 0.10, 0.45),
        FitnessGoalType.LONG_TERM_HEALTH to Triple(0.40, 0.40, 0.20),
    )

    /** Objectifs pondérés par priorité (le principal compte le plus), puis préférences déclarées. */
    fun mix(profile: UserProfile): TrainingMix {
        var s = 0.0; var c = 0.0; var m = 0.0
        profile.goals.forEachIndexed { index, goal ->
            val w = 1.0 / (index + 1)
            val (gs, gc, gm) = goalShares.getValue(goal)
            s += gs * w; c += gc * w; m += gm * w
        }
        val total = s + c + m
        s /= total; c /= total; m /= total
        if (TrainingType.STRENGTH in profile.preferredTypes) s += PREFERENCE_BONUS
        if (TrainingType.CARDIO in profile.preferredTypes) c += PREFERENCE_BONUS
        if (TrainingType.MOBILITY in profile.preferredTypes) m += PREFERENCE_BONUS
        val t = s + c + m
        return TrainingMix(s / t, c / t, m / t)
    }

    /**
     * Types de séances de la semaine. La mobilité est intégrée à chaque séance (échauffement,
     * retour au calme) ; une séance dédiée n'est créée que si elle pèse vraiment dans les objectifs.
     */
    fun allocate(profile: UserProfile, mix: TrainingMix = mix(profile)): List<SessionFocus> {
        val n = profile.sessionsPerWeek
        val raw = doubleArrayOf(mix.strength * n, mix.cardio * n, mix.mobility * n)
        val counts = IntArray(3) { floor(raw[it]).toInt() }
        // Méthode du plus fort reste.
        var remaining = n - counts.sum()
        raw.indices.sortedByDescending { raw[it] - counts[it] }.forEach { if (remaining > 0) { counts[it]++; remaining-- } }

        // Garde-fous : un minimum de renforcement et de cardio pour la santé dès 2 séances.
        if (n >= 2 && counts[0] == 0 && mix.strength >= 0.15) moveOne(counts, to = 0)
        if (n >= 3 && counts[1] == 0 && mix.cardio >= 0.15) moveOne(counts, to = 1)
        // Pas de séance de mobilité dédiée si elle est marginale : elle reste intégrée aux autres séances.
        if (counts[2] > 0 && mix.mobility < 0.25 && n > 1) {
            val target = if (mix.strength >= mix.cardio) 0 else 1
            counts[target] += counts[2]; counts[2] = 0
        }

        val strength = strengthSplit(counts[0])
        val cardio = cardioSessions(counts[1], profile)
        return strength + cardio + List(counts[2]) { SessionFocus.MOBILITY }
    }

    private fun moveOne(counts: IntArray, to: Int) {
        val from = counts.indices.filter { it != to && counts[it] > 1 }.maxByOrNull { counts[it] }
            ?: counts.indices.filter { it != to && counts[it] > 0 }.maxByOrNull { counts[it] } ?: return
        counts[from]--; counts[to]++
    }

    private fun strengthSplit(count: Int): List<SessionFocus> = when {
        count <= 3 -> List(count) { SessionFocus.FULL_BODY }
        count == 4 -> listOf(SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY, SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY)
        else -> listOf(SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY, SessionFocus.FULL_BODY, SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY)
            .take(count)
    }

    /** Intervalles limités : 0 pour un débutant la 1re semaine gérée ailleurs ; max 1 (2 si avancé). */
    private fun cardioSessions(count: Int, profile: UserProfile): List<SessionFocus> {
        if (count == 0) return emptyList()
        val maxIntervals = when (profile.fitnessLevel) {
            FitnessLevel.BEGINNER -> if (count >= 2) 1 else 0
            FitnessLevel.INTERMEDIATE -> if (count >= 2) 1 else 0
            FitnessLevel.ADVANCED -> if (count >= 3) 2 else if (count >= 2) 1 else 0
        }
        val intervals = minOf(maxIntervals, count)
        return List(count - intervals) { SessionFocus.CARDIO_ENDURANCE } + List(intervals) { SessionFocus.CARDIO_INTERVALS }
    }

    /**
     * Choisit les jours parmi les disponibilités en espaçant au mieux les séances,
     * puis place les types pour éviter deux séances exigeantes pour les mêmes muscles d'affilée.
     */
    fun schedule(availableDays: Set<DayOfWeek>, focuses: List<SessionFocus>): Map<DayOfWeek, SessionFocus> {
        require(focuses.size <= availableDays.size) { "Plus de séances que de jours disponibles" }
        if (focuses.isEmpty()) return emptyMap()
        val days = availableDays.sorted()
        val bestDays = combinations(days, focuses.size).minWith(
            compareBy<List<DayOfWeek>> { spacingPenalty(it) }.thenBy { c -> c.joinToString { it.value.toString() } },
        )
        val bestOrder = permutations(focuses).distinct().minWith(
            compareBy<List<SessionFocus>> { order -> sequencePenalty(bestDays, order) }
                .thenBy { order -> order.joinToString { it.ordinal.toString() } },
        )
        return bestDays.zip(bestOrder).toMap()
    }

    private fun gap(a: DayOfWeek, b: DayOfWeek): Int = ((b.value - a.value) + 7) % 7

    /** Pénalise les jours consécutifs (y compris dimanche → lundi) et les écarts irréguliers. */
    private fun spacingPenalty(days: List<DayOfWeek>): Double {
        if (days.size < 2) return 0.0
        val gaps = days.indices.map { i -> gap(days[i], days[(i + 1) % days.size]).let { if (it == 0) 7 else it } }
        val ideal = 7.0 / days.size
        return gaps.count { it == 1 } * 10.0 + gaps.sumOf { abs(it - ideal) }
    }

    private fun load(f: SessionFocus): Set<String> = when (f) {
        SessionFocus.FULL_BODY -> setOf("upper", "lower", "hard")
        SessionFocus.UPPER_BODY -> setOf("upper")
        SessionFocus.LOWER_BODY -> setOf("lower")
        SessionFocus.CARDIO_INTERVALS -> setOf("lower", "hard")
        SessionFocus.CARDIO_ENDURANCE -> emptySet()
        SessionFocus.MOBILITY -> emptySet()
    }

    private fun sequencePenalty(days: List<DayOfWeek>, order: List<SessionFocus>): Int {
        var p = 0
        for (i in days.indices) {
            for (j in days.indices) {
                if (i == j || gap(days[i], days[j]) != 1) continue
                val shared = load(order[i]) intersect load(order[j])
                p += shared.size * 5
                if (order[i] == order[j] && order[i] != SessionFocus.CARDIO_ENDURANCE && order[i] != SessionFocus.MOBILITY) p += 3
            }
        }
        // Alterner haut et bas du corps sur la semaine.
        return p
    }

    private fun <T> combinations(items: List<T>, k: Int): List<List<T>> =
        if (k == 0) listOf(emptyList())
        else items.indices.flatMap { i -> combinations(items.drop(i + 1), k - 1).map { listOf(items[i]) + it } }

    private fun <T> permutations(items: List<T>): List<List<T>> =
        if (items.size <= 1) listOf(items)
        else items.indices.flatMap { i -> permutations(items.take(i) + items.drop(i + 1)).map { listOf(items[i]) + it } }

    private const val PREFERENCE_BONUS = 0.15
}
