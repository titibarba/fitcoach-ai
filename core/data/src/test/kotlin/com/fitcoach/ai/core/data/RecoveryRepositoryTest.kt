package com.fitcoach.ai.core.data

import androidx.activity.result.contract.ActivityResultContract
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.data.health.HealthAvailability
import com.fitcoach.ai.core.data.health.HealthDataSource
import com.fitcoach.ai.core.data.health.HealthSync
import com.fitcoach.ai.core.data.health.SyncResult
import com.fitcoach.ai.core.data.repository.OfflinePreferencesRepository
import com.fitcoach.ai.core.data.repository.OfflineRecoveryRepository
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.engine.DailyCheckIn
import com.fitcoach.ai.core.engine.ObjectiveDay
import com.fitcoach.ai.core.engine.Readiness
import com.fitcoach.ai.core.engine.WarningSymptom
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import javax.crypto.KeyGenerator

class FakeHealthSource(
    var available: HealthAvailability = HealthAvailability.AVAILABLE,
    var granted: Set<String> = setOf("hr", "sleep"),
    var data: List<ObjectiveDay> = emptyList(),
    var fail: Boolean = false,
) : HealthDataSource {
    var revoked = false
    override val permissions = setOf("hr", "sleep")
    override fun availability() = available
    override suspend fun grantedPermissions() = granted
    override fun permissionContract(): ActivityResultContract<Set<String>, Set<String>> = throw UnsupportedOperationException()
    override suspend fun read(from: Instant, to: Instant, zone: ZoneId): List<ObjectiveDay> {
        if (fail) throw SecurityException("refusé")
        return data
    }
    override suspend fun revokeAll() { revoked = true; granted = emptySet() }
}

@RunWith(RobolectricTestRunner::class)
class RecoveryRepositoryTest {
    private val today = LocalDate.of(2026, 12, 22)
    private val clock = TestClock(today.atTime(7, 0).toInstant(ZoneOffset.UTC))
    private lateinit var db: FitCoachDatabase
    private lateinit var repo: OfflineRecoveryRepository
    private lateinit var prefs: OfflinePreferencesRepository
    private lateinit var cipher: AesGcmCipher
    private val source = FakeHealthSource()
    private lateinit var sync: HealthSync

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        cipher = AesGcmCipher({ key })
        repo = OfflineRecoveryRepository(db.trainingDao(), cipher, clock)
        prefs = OfflinePreferencesRepository(db.userPreferencesDao(), clock)
        sync = HealthSync(source, prefs, repo, clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun ressenti_enregistre_notes_et_symptomes_chiffres() = runTest {
        repo.saveCheckIn(DailyCheckIn(3, 3, 2, 3, 4, setOf(WarningSymptom.DIZZINESS)), "Vertiges ce matin")
        val raw = db.trainingDao().recoveryLog(today.toEpochDay())!!
        assertFalse(raw.notesCipherText!!.contains("Vertiges"))
        assertFalse(raw.symptomsCipherText!!.contains("DIZZINESS"))
        val o = repo.overview.first()
        assertEquals("Vertiges ce matin", o.todayEntry!!.notes)
        assertEquals(setOf(WarningSymptom.DIZZINESS), o.todayEntry!!.checkIn!!.symptoms)
        assertEquals(Readiness.STOP, o.report.readiness)
        // Nouvelle saisie le même jour : mise à jour, pas de doublon.
        repo.saveCheckIn(DailyCheckIn(4, 2, 2, 4, 4), null)
        assertEquals(1, db.exportDao().recoveryLogs().size)
        assertEquals(Readiness.GOOD, repo.todayReadiness())
    }

    @Test
    fun synchronisation_exige_consentement_et_autorisations() = runTest {
        source.data = listOf(ObjectiveDay(today, 58, 420))
        assertEquals(SyncResult.NotConsented, sync.sync())
        prefs.setHealthConnectConsent(true)
        source.available = HealthAvailability.NEEDS_INSTALL
        assertEquals(SyncResult.Unavailable, sync.sync())
        source.available = HealthAvailability.AVAILABLE
        source.granted = emptySet()
        assertEquals(SyncResult.MissingPermissions, sync.sync())
        source.granted = setOf("sleep")
        assertEquals(SyncResult.Imported(1), sync.sync())
        source.fail = true
        assertEquals(SyncResult.Failed, sync.sync())
        assertNull(db.trainingDao().recoveryLog(today.minusDays(1).toEpochDay()))
        assertTrue(prefs.preferences.first().healthConnectConsent)
    }

    @Test
    fun import_fusionne_sans_ecraser_le_ressenti_puis_retrait_du_consentement() = runTest {
        repo.saveCheckIn(DailyCheckIn(4, 2, 2, 4, 4), "ok")
        prefs.setHealthConnectConsent(true)
        source.data = (0L..6L).map { ObjectiveDay(today.minusDays(it), 55 + it.toInt() % 2, 450) }
        assertEquals(SyncResult.Imported(7), sync.sync())
        val o = repo.overview.first()
        assertEquals(7, o.days.size)
        assertEquals(4, o.todayEntry!!.checkIn!!.sleepQuality)
        assertEquals(450, o.todayEntry!!.sleepMinutes)
        assertTrue(o.report.restingHrBaseline != null)

        sync.disconnect()
        assertTrue(source.revoked)
        assertFalse(prefs.preferences.first().healthConnectConsent)
        val rows = db.exportDao().recoveryLogs()
        assertEquals(1, rows.size) // seul le jour avec ressenti reste
        assertNull(rows.single().restingHeartRate)
        assertEquals("MANUAL", rows.single().source)
    }
}
