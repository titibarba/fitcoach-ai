package com.fitcoach.ai.feature.profile.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.ProfileError
import com.fitcoach.ai.core.model.ProfileLimits
import com.fitcoach.ai.core.model.ProfileSection
import com.fitcoach.ai.core.model.SessionDuration
import com.fitcoach.ai.core.model.Sex
import com.fitcoach.ai.core.model.SportActivity
import com.fitcoach.ai.core.model.TimeOfDay
import com.fitcoach.ai.core.model.TrainingExperience
import com.fitcoach.ai.core.model.TrainingLocation
import com.fitcoach.ai.core.model.TrainingType
import com.fitcoach.ai.ui.description
import com.fitcoach.ai.ui.label
import com.fitcoach.ai.ui.message
import com.fitcoach.ai.ui.shortLabel
import java.time.DayOfWeek

/** Formulaire d'une section du profil ; [errors] n'est affiché qu'après une tentative de validation. */
@Composable
fun ProfileSectionForm(
    section: ProfileSection,
    draft: ProfileDraft,
    errors: Set<ProfileError>,
    onChange: (ProfileDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (section) {
            ProfileSection.BODY -> BodyForm(draft, errors, onChange)
            ProfileSection.EXPERIENCE -> ExperienceForm(draft, onChange)
            ProfileSection.GOALS -> GoalsForm(draft, errors, onChange)
            ProfileSection.AVAILABILITY -> AvailabilityForm(draft, errors, onChange)
            ProfileSection.EQUIPMENT -> EquipmentForm(draft, onChange)
            ProfileSection.PREFERENCES -> PreferencesForm(draft, errors, onChange)
        }
    }
}

private fun Set<ProfileError>.firstMessage(vararg candidates: ProfileError) =
    candidates.firstOrNull { it in this }?.message

@Composable
private fun BodyForm(d: ProfileDraft, errors: Set<ProfileError>, onChange: (ProfileDraft) -> Unit) {
    OutlinedTextField(
        value = d.firstName,
        onValueChange = { onChange(d.copy(firstName = it.take(ProfileLimits.FIRST_NAME_MAX + 5))) },
        label = { Text("Prénom (facultatif)") },
        singleLine = true,
        isError = ProfileError.FIRST_NAME_TOO_LONG in errors,
        supportingText = errors.firstMessage(ProfileError.FIRST_NAME_TOO_LONG)?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth().testTag("field_first_name"),
    )
    NumberField(
        value = d.ageText, onValueChange = { onChange(d.copy(ageText = it)) },
        label = "Âge", suffix = "ans", tag = "field_age", maxLength = 3,
        error = errors.firstMessage(ProfileError.AGE_REQUIRED, ProfileError.AGE_OUT_OF_RANGE),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberField(
            value = d.heightText, onValueChange = { onChange(d.copy(heightText = it)) },
            label = "Taille", suffix = "cm", tag = "field_height", maxLength = 3,
            error = errors.firstMessage(ProfileError.HEIGHT_REQUIRED, ProfileError.HEIGHT_OUT_OF_RANGE),
            modifier = Modifier.weight(1f),
        )
        NumberField(
            value = d.weightText, onValueChange = { onChange(d.copy(weightText = it)) },
            label = "Poids", suffix = "kg", tag = "field_weight", decimal = true, maxLength = 5,
            error = errors.firstMessage(ProfileError.WEIGHT_REQUIRED, ProfileError.WEIGHT_OUT_OF_RANGE),
            modifier = Modifier.weight(1f),
        )
    }
    FieldTitle("Sexe (facultatif)", "Sert uniquement à affiner les estimations énergétiques.")
    ChoiceChips(
        options = Sex.entries, isSelected = { it == d.sex }, onClick = { onChange(d.copy(sex = it)) },
        label = { it.label }, tagPrefix = "chip_sex", key = { it.name },
    )
}

@Composable
private fun ExperienceForm(d: ProfileDraft, onChange: (ProfileDraft) -> Unit) {
    FieldTitle("Niveau de condition physique actuel")
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FitnessLevel.entries.forEach { level ->
            val selected = d.fitnessLevel == level
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("level_${level.name}")
                    .selectable(selected = selected, role = Role.RadioButton) {
                        onChange(d.copy(fitnessLevel = level, sessionsPerWeekOverride = null))
                    },
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected, onClick = null)
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(level.label, style = MaterialTheme.typography.titleMedium)
                        Text(level.description, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    FieldTitle("Expérience de l'entraînement structuré")
    ChoiceChips(
        options = TrainingExperience.entries, isSelected = { it == d.experience },
        onClick = { onChange(d.copy(experience = it)) }, label = { it.label },
        tagPrefix = "chip_experience", key = { it.name },
    )
    FieldTitle("Activités pratiquées", "Facultatif — plusieurs choix possibles.")
    ChoiceChips(
        options = SportActivity.entries, isSelected = { it in d.activities },
        onClick = { a -> onChange(d.copy(activities = d.activities.toggle(a))) },
        label = { it.label }, tagPrefix = "chip_activity", key = { it.name },
    )
}

@Composable
private fun GoalsForm(d: ProfileDraft, errors: Set<ProfileError>, onChange: (ProfileDraft) -> Unit) {
    FieldTitle(
        "Que voulez-vous accomplir ?",
        "Plusieurs choix possibles. Le premier sélectionné devient votre objectif principal.",
    )
    ChoiceChips(
        options = FitnessGoalType.entries,
        isSelected = { it in d.goals },
        onClick = { onChange(d.toggleGoal(it)) },
        label = { goal ->
            val rank = d.goals.indexOf(goal)
            if (rank >= 0) "${rank + 1}. ${goal.label}" else goal.label
        },
        tagPrefix = "chip_goal", key = { it.name },
    )
    FieldError(errors.firstMessage(ProfileError.GOAL_REQUIRED), "error_goals")
}

@Composable
private fun AvailabilityForm(d: ProfileDraft, errors: Set<ProfileError>, onChange: (ProfileDraft) -> Unit) {
    FieldTitle("Journées où vous pouvez vous entraîner")
    ChoiceChips(
        options = DayOfWeek.entries, isSelected = { it in d.availableDays },
        onClick = { onChange(d.toggleDay(it)) }, label = { it.shortLabel },
        tagPrefix = "chip_day", key = { it.name },
    )
    FieldError(errors.firstMessage(ProfileError.DAY_REQUIRED, ProfileError.SESSIONS_OUT_OF_RANGE), "error_days")
    if (d.availableDays.isNotEmpty()) {
        FieldTitle(
            "Séances par semaine",
            "Suggestion : ${d.suggestedSessions}. Nous gardons de la marge pour la récupération et les imprévus.",
        )
        Stepper(
            value = d.sessionsPerWeek,
            range = 1..d.availableDays.size,
            onValueChange = { onChange(d.copy(sessionsPerWeekOverride = it)) },
            unit = "séance(s)",
            tag = "sessions",
        )
    }
    FieldTitle("Durée des séances")
    ChoiceChips(
        options = SessionDuration.entries, isSelected = { it == d.sessionDuration },
        onClick = { onChange(d.copy(sessionDuration = it)) }, label = { it.label },
        tagPrefix = "chip_duration", key = { it.name },
    )
}

@Composable
private fun EquipmentForm(d: ProfileDraft, onChange: (ProfileDraft) -> Unit) {
    FieldTitle("Lieu d'entraînement principal")
    ChoiceChips(
        options = TrainingLocation.entries, isSelected = { it == d.location },
        onClick = { onChange(d.copy(location = it)) }, label = { it.label },
        tagPrefix = "chip_location", key = { it.name },
    )
    FieldTitle("Matériel disponible", "Le poids du corps est toujours inclus.")
    ChoiceChips(
        options = Equipment.entries, isSelected = { it in d.equipment },
        onClick = { e -> onChange(d.copy(equipment = d.equipment.toggle(e))) }, label = { it.label },
        tagPrefix = "chip_equipment", key = { it.name },
    )
}

@Composable
private fun PreferencesForm(d: ProfileDraft, errors: Set<ProfileError>, onChange: (ProfileDraft) -> Unit) {
    FieldTitle("Types d'entraînement préférés", "Facultatif — sans choix, l'équilibre est déterminé par vos objectifs.")
    ChoiceChips(
        options = TrainingType.entries, isSelected = { it in d.preferredTypes },
        onClick = { t -> onChange(d.copy(preferredTypes = d.preferredTypes.toggle(t))) }, label = { it.label },
        tagPrefix = "chip_type", key = { it.name },
    )
    FieldTitle("Moment préféré")
    ChoiceChips(
        options = TimeOfDay.entries, isSelected = { it == d.preferredTime },
        onClick = { onChange(d.copy(preferredTime = it)) }, label = { it.label },
        tagPrefix = "chip_time", key = { it.name },
    )
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                FieldTitle(
                    "Limitations physiques (facultatif)",
                    "Confidentiel et chiffré sur votre appareil. Sert uniquement à éviter ou adapter certains exercices.",
                )
            }
            ChoiceChips(
                options = BodyArea.entries, isSelected = { it in d.limitedAreas },
                onClick = { a -> onChange(d.copy(limitedAreas = d.limitedAreas.toggle(a))) }, label = { it.label },
                tagPrefix = "chip_area", key = { it.name },
            )
            OutlinedTextField(
                value = d.limitationNotes,
                onValueChange = { onChange(d.copy(limitationNotes = it.take(ProfileLimits.NOTES_MAX + 20))) },
                label = { Text("Précisions (facultatif)") },
                isError = ProfileError.NOTES_TOO_LONG in errors,
                supportingText = {
                    Text(errors.firstMessage(ProfileError.NOTES_TOO_LONG) ?: "${d.limitationNotes.length}/${ProfileLimits.NOTES_MAX}")
                },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("field_limitation_notes"),
            )
            Text(
                "FitCoach AI n'est pas un outil médical. En cas de douleur, de blessure récente ou de condition " +
                    "médicale, consultez un professionnel de la santé avant de commencer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

/** Lignes de résumé d'une section (récapitulatif de l'assistant et écran Profil). */
fun summaryLines(section: ProfileSection, d: ProfileDraft): List<String> = when (section) {
    ProfileSection.BODY -> listOfNotNull(
        d.firstName.trim().takeIf { it.isNotEmpty() },
        "${d.ageText} ans · ${d.heightText} cm · ${d.weightText} kg",
        d.sex.takeIf { it != Sex.UNSPECIFIED }?.label,
    )
    ProfileSection.EXPERIENCE -> listOf(
        "Niveau ${d.fitnessLevel.label.lowercase()} · expérience : ${d.experience.label.lowercase()}",
        if (d.activities.isEmpty()) "Aucune activité déclarée"
        else d.activities.sorted().joinToString(", ") { it.label },
    )
    ProfileSection.GOALS -> d.goals.mapIndexed { i, g -> if (i == 0) "${g.label} (principal)" else g.label }
        .ifEmpty { listOf("Aucun objectif") }
    ProfileSection.AVAILABILITY -> listOf(
        DayOfWeek.entries.filter { it in d.availableDays }.joinToString(" · ") { it.shortLabel },
        "${d.sessionsPerWeek} séance(s) par semaine · ${d.sessionDuration.label}",
    )
    ProfileSection.EQUIPMENT -> listOf(
        d.location.label,
        if (d.equipment.isEmpty()) "Poids du corps uniquement"
        else "Poids du corps, " + d.equipment.sorted().joinToString(", ") { it.label.lowercase() },
    )
    ProfileSection.PREFERENCES -> listOf(
        if (d.preferredTypes.isEmpty()) "Pas de préférence de type"
        else d.preferredTypes.sorted().joinToString(", ") { it.label },
        "Moment : ${d.preferredTime.label.lowercase()}",
        if (d.limitedAreas.isEmpty() && d.limitationNotes.isBlank()) "Aucune limitation déclarée"
        else "Limitations déclarées (confidentielles)",
    )
}
