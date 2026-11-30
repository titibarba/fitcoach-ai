package com.fitcoach.ai.feature.session

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.data.repository.ScheduledSession
import com.fitcoach.ai.core.designsystem.component.IconBadge
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.core.engine.SessionFocus
import com.fitcoach.ai.ui.label
import com.fitcoach.ai.ui.longLabel

fun SessionFocus.color(): Color = when (this) {
    SessionFocus.FULL_BODY, SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY -> TrainingColors.Strength
    SessionFocus.CARDIO_ENDURANCE -> TrainingColors.Cardio
    SessionFocus.CARDIO_INTERVALS -> TrainingColors.Cardio
    SessionFocus.MOBILITY -> TrainingColors.Mobility
}

fun SessionFocus.icon(): ImageVector = when (this) {
    SessionFocus.FULL_BODY, SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY -> Icons.Filled.FitnessCenter
    SessionFocus.CARDIO_ENDURANCE -> Icons.AutoMirrored.Filled.DirectionsRun
    SessionFocus.CARDIO_INTERVALS -> Icons.Filled.Bolt
    SessionFocus.MOBILITY -> Icons.Filled.SelfImprovement
}

/** Carte résumant une séance planifiée, cliquable vers son détail. */
@Composable
fun SessionCard(
    session: ScheduledSession,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDate: Boolean = true,
    highlight: Boolean = false,
) {
    val p = session.prescription
    val skipped = session.status == ScheduleStatus.SKIPPED
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(p.focus.icon(), p.focus.color())
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                if (showDate) {
                    Text(session.date.longLabel(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    p.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (skipped) TextDecoration.LineThrough else null,
                )
                Text(
                    buildString {
                        append("${p.plannedMinutes} min · ${p.exercises.size} exercices")
                        if (p.isDeload) append(" · semaine allégée")
                        if (session.status != ScheduleStatus.PLANNED) append(" · ${session.status.label.lowercase()}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}
