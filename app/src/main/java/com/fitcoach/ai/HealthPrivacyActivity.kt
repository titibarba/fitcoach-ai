package com.fitcoach.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.fitcoach.ai.core.designsystem.theme.FitCoachTheme

/**
 * Explications affichées par Health Connect (« Pourquoi cette application demande-t-elle l'accès ? »).
 * Exigée par Health Connect pour pouvoir demander des autorisations.
 */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FitCoachTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp).testTag("health_privacy"),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Utilisation de vos données de santé", style = MaterialTheme.typography.headlineSmall)
                        HEALTH_PRIVACY_TEXT.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                        Button(onClick = { finish() }) { Text("Fermer") }
                    }
                }
            }
        }
    }

    companion object {
        val HEALTH_PRIVACY_TEXT = listOf(
            "FitCoach AI lit, uniquement si vous l'autorisez, votre fréquence cardiaque au repos et la durée de votre " +
                "sommeil des 30 derniers jours.",
            "Ces mesures servent seulement à adapter votre entraînement (par exemple, alléger une séance après une " +
                "nuit courte). Ce sont des indicateurs, pas un diagnostic médical.",
            "Elles sont conservées sur votre appareil, ne sont jamais vendues ni envoyées à un serveur. Elles ne sont " +
                "transmises à l'assistant IA que si vous l'avez explicitement autorisé dans ses réglages.",
            "FitCoach AI n'écrit jamais dans Health Connect.",
            "Vous pouvez retirer votre consentement à tout moment dans l'écran Récupération : les autorisations sont " +
                "retirées et les mesures importées supprimées. « Supprimer toutes mes données » efface aussi tout le reste.",
        )
    }
}
