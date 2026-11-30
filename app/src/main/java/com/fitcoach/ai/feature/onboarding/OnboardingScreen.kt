package com.fitcoach.ai.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.model.ProfileSection
import com.fitcoach.ai.feature.profile.form.ProfileSectionForm
import com.fitcoach.ai.feature.profile.form.summaryLines
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.label

@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(enabled = state.step.ordinal > 0) { viewModel.back() }
    OnboardingContent(
        state = state,
        onDraftChange = viewModel::updateDraft,
        onNext = viewModel::next,
        onBack = viewModel::back,
        onEdit = viewModel::goTo,
        onFinish = { viewModel.finish() },
    )
}

private fun OnboardingStep.title() = when (this) {
    OnboardingStep.WELCOME -> "Bienvenue"
    OnboardingStep.SUMMARY -> "Récapitulatif"
    else -> section!!.label
}

@Composable
fun OnboardingContent(
    state: OnboardingUiState,
    onDraftChange: (com.fitcoach.ai.core.model.ProfileDraft) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onEdit: (OnboardingStep) -> Unit,
    onFinish: () -> Unit,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.step) { scroll.scrollTo(0) }

    Scaffold(
        modifier = Modifier.testTag("screen_${Routes.ONBOARDING}"),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(
                Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LinearProgressIndicator(
                    progress = { state.stepNumber.toFloat() / state.stepCount },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Étape ${state.stepNumber} sur ${state.stepCount}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("onboarding_step_label"),
                )
                Text(state.step.title(), style = MaterialTheme.typography.headlineMedium)
            }
        },
        bottomBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.step.ordinal > 0) {
                    FilledTonalButton(
                        onClick = onBack,
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag("onboarding_back"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("Retour")
                    }
                }
                val isLast = state.step == OnboardingStep.SUMMARY
                Button(
                    onClick = if (isLast) onFinish else onNext,
                    enabled = !state.saving,
                    modifier = Modifier
                        .weight(if (state.step.ordinal > 0) 1.4f else 1f)
                        .heightIn(min = 56.dp)
                        .testTag(if (isLast) "onboarding_finish" else "onboarding_next"),
                ) {
                    if (state.saving) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            when (state.step) {
                                OnboardingStep.WELCOME -> "Commencer"
                                OnboardingStep.SUMMARY -> "Créer mon profil"
                                else -> "Suivant"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.size(8.dp))
                        Icon(
                            if (isLast) Icons.Filled.Check else Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("onboarding_content"),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (state.step) {
                    OnboardingStep.WELCOME -> WelcomeStep()
                    OnboardingStep.SUMMARY -> SummaryStep(state, onEdit)
                    else -> ProfileSectionForm(
                        section = state.step.section!!,
                        draft = state.draft,
                        errors = state.errors,
                        onChange = onDraftChange,
                    )
                }
                if (state.saveFailed) {
                    Text(
                        "L'enregistrement a échoué. Réessayez.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    Text(
        "Quelques questions pour construire un programme adapté à vos objectifs, à votre emploi du temps " +
            "et à votre matériel. Comptez environ 2 minutes. Tout reste modifiable ensuite dans votre profil.",
        style = MaterialTheme.typography.bodyLarge,
    )
    PrivacyPoint(Icons.Filled.PhoneAndroid, "Vos données restent sur votre appareil", "Aucun compte, aucun envoi automatique vers Internet.")
    PrivacyPoint(Icons.Filled.Lock, "Informations de santé facultatives", "Les limitations physiques sont chiffrées et ne servent qu'à adapter les exercices.")
    PrivacyPoint(Icons.Filled.Shield, "Vous gardez le contrôle", "Modification et suppression complète à tout moment depuis les paramètres.")
}

@Composable
private fun PrivacyPoint(icon: ImageVector, title: String, text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(start = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SummaryStep(state: OnboardingUiState, onEdit: (OnboardingStep) -> Unit) {
    Text("Vérifiez vos réponses avant de créer votre profil.", style = MaterialTheme.typography.bodyLarge)
    ProfileSection.entries.forEach { section ->
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, bottom = 12.dp, end = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(section.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { onEdit(OnboardingStep.entries.first { it.section == section }) },
                        modifier = Modifier.testTag("summary_edit_${section.name}"),
                    ) { Text("Modifier") }
                }
                summaryLines(section, state.draft).forEach {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
