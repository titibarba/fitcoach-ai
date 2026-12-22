package com.fitcoach.ai.feature.recovery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.health.HealthAvailability
import com.fitcoach.ai.core.data.health.HealthDataSource
import com.fitcoach.ai.core.data.health.HealthSync
import com.fitcoach.ai.core.data.health.SyncResult
import com.fitcoach.ai.core.data.repository.PlanRepository
import com.fitcoach.ai.core.data.repository.PreferencesRepository
import com.fitcoach.ai.core.data.repository.RecoveryOverview
import com.fitcoach.ai.core.data.repository.RecoveryRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.data.repository.ScheduledSession
import com.fitcoach.ai.core.engine.DailyCheckIn
import com.fitcoach.ai.core.engine.Readiness
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HealthState(
    val availability: HealthAvailability = HealthAvailability.NOT_SUPPORTED,
    val consent: Boolean = false,
    val permissionsGranted: Boolean = false,
    val syncing: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class RecoveryViewModel @Inject constructor(
    private val recovery: RecoveryRepository,
    private val planRepository: PlanRepository,
    private val preferences: PreferencesRepository,
    private val healthSource: HealthDataSource,
    private val healthSync: HealthSync,
) : ViewModel() {

    val overview: StateFlow<RecoveryOverview?> = recovery.overview
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Séance prévue aujourd'hui, encore à faire. */
    val todaySession: StateFlow<ScheduledSession?> = combine(planRepository.activePlan, recovery.overview) { plan, o ->
        plan?.sessions?.firstOrNull { it.date == o.today && it.status == ScheduleStatus.PLANNED }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _health = MutableStateFlow(HealthState())
    val health: StateFlow<HealthState> = _health.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val permissions: Set<String> get() = healthSource.permissions
    fun permissionContract() = healthSource.permissionContract()

    init {
        viewModelScope.launch {
            preferences.preferences.map { it.healthConnectConsent }.collect { consent ->
                _health.value = _health.value.copy(consent = consent)
            }
        }
        refreshHealth(syncIfAllowed = true)
    }

    /** À l'ouverture de l'écran (et au retour de l'application Health Connect). */
    fun refreshHealth(syncIfAllowed: Boolean = false) {
        viewModelScope.launch {
            val availability = healthSource.availability()
            val granted = runCatching { healthSource.grantedPermissions() }.getOrDefault(emptySet())
            _health.value = _health.value.copy(
                availability = availability,
                permissionsGranted = granted.intersect(healthSource.permissions).isNotEmpty(),
            )
            if (syncIfAllowed && preferences.preferences.first().healthConnectConsent && _health.value.permissionsGranted) sync()
        }
    }

    fun saveCheckIn(checkIn: DailyCheckIn, notes: String) {
        viewModelScope.launch {
            recovery.saveCheckIn(checkIn, notes)
            _message.value = "Ressenti du jour enregistré."
        }
    }

    /** Applique la recommandation à la séance du jour (allègement, récupération active ou report). */
    fun adaptTodaySession() {
        viewModelScope.launch {
            val session = todaySession.value ?: return@launch
            val readiness = overview.value?.report?.readiness ?: return@launch
            if (readiness == Readiness.GOOD) return@launch
            val kept = planRepository.adaptForReadiness(session.id, readiness)
            _message.value = when {
                !kept -> "Séance du jour annulée. Reposez-vous et consultez un professionnel de la santé si les symptômes persistent."
                readiness == Readiness.POOR -> "Séance remplacée par une récupération active."
                else -> "Séance du jour allégée."
            }
        }
    }

    /** Consentement donné : l'écran demande ensuite les autorisations Health Connect. */
    private var consentJob: kotlinx.coroutines.Job? = null

    fun giveConsent() {
        consentJob = viewModelScope.launch { preferences.setHealthConnectConsent(true) }
    }

    fun onPermissionsResult(granted: Set<String>) {
        val ok = granted.intersect(healthSource.permissions).isNotEmpty()
        _health.value = _health.value.copy(permissionsGranted = ok)
        if (ok) sync() else _health.value = _health.value.copy(
            message = "Aucune autorisation accordée : aucune donnée n'est lue. Vous pouvez réessayer à tout moment.",
        )
    }

    fun sync() {
        viewModelScope.launch {
            _health.value = _health.value.copy(syncing = true, message = null)
            consentJob?.join() // le consentement doit être enregistré avant toute lecture
            val result = healthSync.sync()
            _health.value = _health.value.copy(
                syncing = false,
                message = when (result) {
                    is SyncResult.Imported -> if (result.days == 0) "Aucune mesure trouvée sur les 30 derniers jours." else "Mesures importées : ${result.days} jour(s)."
                    SyncResult.MissingPermissions -> "Autorisations Health Connect manquantes."
                    SyncResult.Unavailable -> "Health Connect n'est pas disponible sur cet appareil."
                    SyncResult.NotConsented -> null
                    SyncResult.Failed -> "La lecture a échoué. Réessayez plus tard."
                },
            )
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            healthSync.disconnect()
            _health.value = _health.value.copy(
                permissionsGranted = false,
                message = "Health Connect déconnecté : autorisations retirées et mesures importées supprimées.",
            )
        }
    }
}
