package com.fitcoach.ai.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class RecoveryAnalyzerTest {
    private val today = LocalDate.of(2026, 12, 22)
    private val good = DailyCheckIn(sleepQuality = 4, fatigue = 2, soreness = 2, energy = 4, motivation = 4)
    private val bad = DailyCheckIn(sleepQuality = 1, fatigue = 5, soreness = 4, energy = 1, motivation = 2)

    private fun hrHistory(vararg hr: Int) = hr.mapIndexed { i, v -> RecoveryDayInput(today.minusDays((hr.size - i).toLong()), restingHeartRate = v) }

    @Test
    fun aucune_donnee_aucun_avis() {
        val r = RecoveryAnalyzer.analyze(emptyList(), today)
        assertNull(r.readiness)
        assertTrue(r.messages.isEmpty() && r.indicators.isEmpty())
    }

    @Test
    fun moyenne_de_reference_exige_cinq_mesures_anterieures() {
        assertNull(RecoveryAnalyzer.restingHrBaseline(hrHistory(55, 56, 57, 58), today))
        assertEquals(57, RecoveryAnalyzer.restingHrBaseline(hrHistory(55, 56, 57, 58, 60), today))
        // Le jour même et les jours de plus de 28 jours sont exclus.
        val withToday = hrHistory(55, 56, 57, 58, 60) + RecoveryDayInput(today, restingHeartRate = 90) +
            RecoveryDayInput(today.minusDays(40), restingHeartRate = 99)
        assertEquals(57, RecoveryAnalyzer.restingHrBaseline(withToday, today))
    }

    @Test
    fun fc_au_repos_elevee_rend_plus_prudent_sans_jamais_arreter() {
        val h = hrHistory(55, 56, 57, 58, 60) + RecoveryDayInput(today, checkIn = good, restingHeartRate = 65)
        val r = RecoveryAnalyzer.analyze(h, today)
        assertEquals(Readiness.MODERATE, r.readiness)
        assertEquals(IndicatorStatus.WATCH, r.indicators.single { it.label == "FC au repos" }.status)
        assertTrue(r.indicators.single().explanation!!.contains("pas un diagnostic"))
        val veryHigh = hrHistory(55, 56, 57, 58, 60) + RecoveryDayInput(today, restingHeartRate = 75, sleepMinutes = 280)
        assertEquals(Readiness.POOR, RecoveryAnalyzer.analyze(veryHigh, today).readiness) // jamais STOP sans symptôme
    }

    @Test
    fun une_bonne_mesure_n_annule_pas_un_mauvais_ressenti() {
        val h = hrHistory(55, 56, 57, 58, 60) + RecoveryDayInput(today, checkIn = bad, restingHeartRate = 54, sleepMinutes = 480)
        assertEquals(Readiness.POOR, RecoveryAnalyzer.analyze(h, today).readiness)
    }

    @Test
    fun symptome_d_alerte_arret_et_911() {
        val h = listOf(RecoveryDayInput(today, checkIn = good.copy(symptoms = setOf(WarningSymptom.CHEST_PAIN))))
        val r = RecoveryAnalyzer.analyze(h, today)
        assertEquals(Readiness.STOP, r.readiness)
        assertTrue(r.messages.any { it.contains("911") })
    }

    @Test
    fun nuit_courte_signalee() {
        val r = RecoveryAnalyzer.analyze(listOf(RecoveryDayInput(today, checkIn = good, sleepMinutes = 330)), today)
        assertEquals(Readiness.MODERATE, r.readiness)
        assertEquals("5 h 30", r.indicators.single().value)
    }

    @Test
    fun fatigue_persistante_trois_jours_conseil_de_consulter() {
        val h = (0L..2L).map { RecoveryDayInput(today.minusDays(it), checkIn = bad) }.reversed()
        val r = RecoveryAnalyzer.analyze(h, today)
        assertTrue(r.messages.any { it.contains("depuis 3 jours") && it.contains("professionnel de la santé") })
        // Deux jours seulement : pas de message de persistance.
        val r2 = RecoveryAnalyzer.analyze(h.drop(1), today)
        assertTrue(r2.messages.none { it.contains("depuis") })
    }

    @Test
    fun agregation_par_jour_local_et_sommeil_au_jour_du_reveil() {
        val zone = ZoneId.of("America/Toronto")
        val hr = listOf(
            HealthAggregation.HeartRateSample(Instant.parse("2026-12-21T12:00:00Z"), 56),
            HealthAggregation.HeartRateSample(Instant.parse("2026-12-21T20:00:00Z"), 60),
            HealthAggregation.HeartRateSample(Instant.parse("2026-12-22T03:00:00Z"), 200), // aberrant, ignoré
        )
        val sleep = listOf(HealthAggregation.SleepSession(Instant.parse("2026-12-22T04:00:00Z"), Instant.parse("2026-12-22T11:30:00Z")))
        val days = HealthAggregation.daily(hr, sleep, zone)
        assertEquals(listOf(ObjectiveDay(LocalDate.of(2026, 12, 21), 58, null), ObjectiveDay(LocalDate.of(2026, 12, 22), null, 450)), days)
    }
}
