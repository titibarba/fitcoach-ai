package com.fitcoach.ai.core.model

/** Mode d'affichage choisi par l'utilisateur. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Préférences applicatives légères, persistées dans DataStore.
 * Les données métier (profil, séances…) iront dans Room (phase 3).
 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val keepScreenOnDuringWorkout: Boolean = true,
    val onboardingCompleted: Boolean = false,
)
