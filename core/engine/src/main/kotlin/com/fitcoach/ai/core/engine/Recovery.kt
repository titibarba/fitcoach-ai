package com.fitcoach.ai.core.engine

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** Mesures d'une journée importées d'un objet connecté (Health Connect). */
data class ObjectiveDay(val date: LocalDate, val restingHeartRate: Int? = null, val sleepMinutes: Int? = null)

/** Un jour du journal : ressenti (facultatif) et mesures (facultatives). */
data class RecoveryDayInput(
    val date: LocalDate,
    val checkIn: DailyCheckIn? = null,
    val restingHeartRate: Int? = null,
    val sleepMinutes: Int? = null,
)

enum class IndicatorStatus { NORMAL, WATCH }

/** Indicateur affiché : jamais présenté comme un diagnostic. */
data class RecoveryIndicator(val label: String, val value: String, val status: IndicatorStatus, val explanation: String? = null)

data class RecoveryReport(
    /** null : aucune donnée aujourd'hui, pas d'avis. */
    val readiness: Readiness?,
    val messages: List<String>,
    val indicators: List<RecoveryIndicator>,
    /** Moyenne de référence de la FC au repos (jours précédents), si assez de mesures. */
    val restingHrBaseline: Int?,
)

/**
 * Combine le ressenti du jour et les mesures objectives. Règles prudentes :
 * - seuls les symptômes d'alerte mènent à STOP (jamais une mesure seule) ;
 * - une mesure inhabituelle peut seulement rendre la recommandation plus prudente, jamais l'inverse ;
 * - une fatigue qui dure plusieurs jours déclenche le conseil de réduire et de consulter.
 */
object RecoveryAnalyzer {
    const val MIN_BASELINE_DAYS = 5
    const val BASELINE_WINDOW_DAYS = 28

    /** Médiane des FC au repos des jours précédents (fenêtre de 28 jours, au moins 5 mesures). */
    fun restingHrBaseline(history: List<RecoveryDayInput>, today: LocalDate): Int? {
        val values = history
            .filter { it.date < today && it.date >= today.minusDays(BASELINE_WINDOW_DAYS.toLong()) }
            .mapNotNull { it.restingHeartRate }
            .sorted()
        if (values.size < MIN_BASELINE_DAYS) return null
        val mid = values.size / 2
        return if (values.size % 2 == 1) values[mid] else ((values[mid - 1] + values[mid]) / 2.0).roundToInt()
    }

    /** Évaluation d'un jour, sans tenir compte des jours précédents (utilisée pour les tendances). */
    fun readinessOf(day: RecoveryDayInput, baseline: Int?): Readiness? {
        val subjective = day.checkIn?.let { ReadinessAssessor.assess(it).readiness }
        val penalty = objectivePenalty(day, baseline)
        if (subjective == null && day.restingHeartRate == null && day.sleepMinutes == null) return null
        val objective = when {
            penalty >= 3 -> Readiness.POOR
            penalty >= 1 -> Readiness.MODERATE
            else -> Readiness.GOOD
        }
        return listOfNotNull(subjective, objective).maxBy { it.ordinal }
    }

    private fun objectivePenalty(day: RecoveryDayInput, baseline: Int?): Int {
        var p = 0
        if (baseline != null && day.restingHeartRate != null) {
            val delta = day.restingHeartRate - baseline
            if (delta >= 12) p += 2 else if (delta >= 7) p += 1
        }
        day.sleepMinutes?.let { if (it < 300) p += 2 else if (it < 360) p += 1 }
        return p
    }

    /**
     * Rapport du jour [today] à partir de l'historique (le jour même compris s'il existe).
     */
    fun analyze(history: List<RecoveryDayInput>, today: LocalDate): RecoveryReport {
        val baseline = restingHrBaseline(history, today)
        val day = history.lastOrNull { it.date == today } ?: RecoveryDayInput(today)
        val subjective = day.checkIn?.let { ReadinessAssessor.assess(it) }
        val readiness = readinessOf(day, baseline)
        val messages = mutableListOf<String>()
        subjective?.messages?.let { messages += it }
        val indicators = mutableListOf<RecoveryIndicator>()

        day.restingHeartRate?.let { hr ->
            val delta = baseline?.let { hr - it }
            val watch = delta != null && delta >= 7
            indicators += RecoveryIndicator(
                label = "FC au repos",
                value = "$hr bpm" + (delta?.let { if (it >= 0) " (+$it)" else " ($it)" } ?: ""),
                status = if (watch) IndicatorStatus.WATCH else IndicatorStatus.NORMAL,
                explanation = when {
                    baseline == null -> "Moyenne de référence disponible après $MIN_BASELINE_DAYS jours de mesures."
                    watch -> "Plus élevée que votre moyenne ($baseline bpm). Cela peut accompagner la fatigue, le stress, " +
                        "le manque de sommeil ou un début de maladie. Ce n'est pas un diagnostic."
                    else -> "Proche de votre moyenne ($baseline bpm)."
                },
            )
            if (watch && readiness != Readiness.STOP) {
                messages += "Fréquence cardiaque au repos inhabituellement élevée : restez prudent aujourd'hui."
            }
        }
        day.sleepMinutes?.let { min ->
            val short = min < 360
            indicators += RecoveryIndicator(
                label = "Sommeil",
                value = formatDuration(min),
                status = if (short) IndicatorStatus.WATCH else IndicatorStatus.NORMAL,
                explanation = if (short) "Nuit courte : la récupération peut être incomplète." else null,
            )
            if (short && readiness != Readiness.STOP && subjective?.readiness != Readiness.POOR) {
                messages += "Nuit courte : évitez de chercher des records aujourd'hui."
            }
        }

        // Fatigue persistante : plusieurs jours consécutifs défavorables.
        if (readiness != Readiness.STOP) {
            val recent = (0L..6L).map { today.minusDays(it) }.map { d ->
                history.lastOrNull { it.date == d }?.let { readinessOf(it, baseline) }
            }
            val poorStreak = recent.takeWhile { it == Readiness.POOR }.size
            val tiredDays = recent.count { it == Readiness.POOR || it == Readiness.MODERATE }
            when {
                poorStreak >= 3 -> messages += "Fatigue importante depuis $poorStreak jours : réduisez nettement l'entraînement " +
                    "cette semaine et consultez un professionnel de la santé si elle persiste."
                tiredDays >= 5 -> messages += "Forme en baisse sur la semaine ($tiredDays jours sur 7) : une semaine plus légère " +
                    "est recommandée. Parlez-en à un professionnel de la santé si cela continue."
            }
        }
        return RecoveryReport(readiness, messages.distinct(), indicators, baseline)
    }

    fun formatDuration(minutes: Int): String = "%d h %02d".format(minutes / 60, minutes % 60)
}

/** Échantillons bruts d'un objet connecté, ramenés à une valeur par jour. */
object HealthAggregation {
    data class HeartRateSample(val time: Instant, val bpm: Int)
    data class SleepSession(val start: Instant, val end: Instant)

    /**
     * FC au repos : moyenne des mesures de la journée (heure locale).
     * Sommeil : durée totale des sessions, attribuée au jour du réveil (une nuit du 3 au 4 compte pour le 4).
     * Les valeurs aberrantes (FC hors 25–150, nuit de plus de 16 h) sont ignorées.
     */
    fun daily(heartRates: List<HeartRateSample>, sleeps: List<SleepSession>, zone: ZoneId): List<ObjectiveDay> {
        val hr = heartRates.filter { it.bpm in 25..150 }
            .groupBy { it.time.atZone(zone).toLocalDate() }
            .mapValues { (_, v) -> v.map { it.bpm }.average().roundToInt() }
        val sleep = sleeps.filter { it.end.isAfter(it.start) }
            .map { it.end.atZone(zone).toLocalDate() to java.time.Duration.between(it.start, it.end).toMinutes().toInt() }
            .filter { it.second in 1..16 * 60 }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, v) -> v.sum().coerceAtMost(16 * 60) }
        return (hr.keys + sleep.keys).sorted().map { ObjectiveDay(it, hr[it], sleep[it]) }
    }
}
