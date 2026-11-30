package com.fitcoach.ai.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fitcoach.ai.MainActivity
import com.fitcoach.ai.R
import com.fitcoach.ai.core.data.repository.ActivePlan
import com.fitcoach.ai.core.data.repository.PlanRepository
import com.fitcoach.ai.core.data.repository.PreferencesRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Logique pure des rappels, testée sans Android. */
object ReminderLogic {
    /** Prochain déclenchement à [minuteOfDay] : aujourd'hui si l'heure n'est pas passée, sinon demain. */
    fun nextTrigger(now: LocalDateTime, minuteOfDay: Int): LocalDateTime {
        val today = now.toLocalDate().atStartOfDay().plusMinutes(minuteOfDay.toLong())
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** Texte du rappel si une séance est prévue aujourd'hui, sinon null (aucune notification les jours de repos). */
    fun message(plan: ActivePlan?, today: LocalDate): String? {
        val s = plan?.sessions?.firstOrNull { it.date == today && it.status == ScheduleStatus.PLANNED } ?: return null
        return "${s.prescription.title} · ${s.prescription.plannedMinutes} min. Prêt ?"
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun planRepository(): PlanRepository
    fun preferencesRepository(): PreferencesRepository
    fun clock(): Clock
}

/** Planifie le prochain rappel (une seule tâche en attente à la fois). */
object ReminderScheduler {
    const val WORK_NAME = "session_reminder"

    fun schedule(context: Context, enabled: Boolean, minuteOfDay: Int, clock: Clock = Clock.systemDefaultZone()) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val now = LocalDateTime.now(clock)
        val delay = Duration.between(now, ReminderLogic.nextTrigger(now, minuteOfDay))
        wm.enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SessionReminderWorker>().setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS).build(),
        )
    }
}

class SessionReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)
        val prefs = deps.preferencesRepository().preferences.first()
        if (!prefs.remindersEnabled) return Result.success()
        val text = ReminderLogic.message(deps.planRepository().activePlan.first(), LocalDate.now(deps.clock()))
        if (text != null) notify(applicationContext, text)
        // Le rappel suivant est replanifié chaque jour.
        ReminderScheduler.schedule(applicationContext, true, prefs.reminderMinuteOfDay, deps.clock())
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "session_reminders"
        const val NOTIFICATION_ID = 1001

        fun notify(context: Context, text: String) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Rappels de séance", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Un rappel les jours où une séance est prévue"
                },
            )
            val intent = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Séance du jour")
                .setContentText(text)
                .setContentIntent(intent)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }
}
