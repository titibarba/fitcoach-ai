package com.fitcoach.ai.feature.profile

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.designsystem.component.BigPrimaryButton
import com.fitcoach.ai.feature.profile.form.ProfileSectionForm
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.label

@Composable
fun ProfileEditScreen(onBack: () -> Unit, viewModel: ProfileEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onBack() }

    FitCoachScreen(title = state.section.label, screenTag = "profile_edit", onBack = onBack) {
        val draft = state.draft
        if (draft == null) {
            item { CircularProgressIndicator() }
        } else {
            item {
                ProfileSectionForm(
                    section = state.section,
                    draft = draft,
                    errors = state.errors,
                    onChange = viewModel::updateDraft,
                    modifier = ContentMaxWidth,
                )
            }
            item {
                BigPrimaryButton(
                    text = "Enregistrer",
                    onClick = { viewModel.save() },
                    icon = Icons.Filled.Check,
                    modifier = ContentMaxWidth.fillMaxWidth().testTag("profile_edit_save"),
                )
            }
        }
    }
}
