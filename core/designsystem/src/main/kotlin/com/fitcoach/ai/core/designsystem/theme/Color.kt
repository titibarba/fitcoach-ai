package com.fitcoach.ai.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// Palette « Volt & Graphite » : accent énergique sur fond sobre.
internal val Volt = Color(0xFFC6F432)
internal val VoltDeep = Color(0xFF4A6100)
internal val Graphite = Color(0xFF0F1113)

// Clair
internal val LightPrimary = VoltDeep
internal val LightOnPrimary = Color(0xFFFFFFFF)
internal val LightPrimaryContainer = Volt
internal val LightOnPrimaryContainer = Color(0xFF141F00)
internal val LightSecondary = Color(0xFF3D5A98)
internal val LightOnSecondary = Color(0xFFFFFFFF)
internal val LightSecondaryContainer = Color(0xFFDAE2FF)
internal val LightOnSecondaryContainer = Color(0xFF001A42)
internal val LightTertiary = Color(0xFFA23F12)
internal val LightOnTertiary = Color(0xFFFFFFFF)
internal val LightTertiaryContainer = Color(0xFFFFDBCE)
internal val LightOnTertiaryContainer = Color(0xFF380D00)
internal val LightBackground = Color(0xFFF7F8F2)
internal val LightOnBackground = Color(0xFF1A1C17)
internal val LightSurface = Color(0xFFF7F8F2)
internal val LightOnSurface = Color(0xFF1A1C17)
internal val LightSurfaceVariant = Color(0xFFE1E4D4)
internal val LightOnSurfaceVariant = Color(0xFF45483C)
internal val LightOutline = Color(0xFF75786B)
internal val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
internal val LightSurfaceContainerLow = Color(0xFFF1F2EB)
internal val LightSurfaceContainer = Color(0xFFEBEDE5)
internal val LightSurfaceContainerHigh = Color(0xFFE5E7DF)
internal val LightSurfaceContainerHighest = Color(0xFFE0E2DA)

// Sombre
internal val DarkPrimary = Volt
internal val DarkOnPrimary = Color(0xFF243300)
internal val DarkPrimaryContainer = Color(0xFF364A00)
internal val DarkOnPrimaryContainer = Color(0xFFE0FF8F)
internal val DarkSecondary = Color(0xFFB1C5FF)
internal val DarkOnSecondary = Color(0xFF032C67)
internal val DarkSecondaryContainer = Color(0xFF24427E)
internal val DarkOnSecondaryContainer = Color(0xFFDAE2FF)
internal val DarkTertiary = Color(0xFFFFB598)
internal val DarkOnTertiary = Color(0xFF5B1B00)
internal val DarkTertiaryContainer = Color(0xFF812800)
internal val DarkOnTertiaryContainer = Color(0xFFFFDBCE)
internal val DarkBackground = Graphite
internal val DarkOnBackground = Color(0xFFE3E3DC)
internal val DarkSurface = Graphite
internal val DarkOnSurface = Color(0xFFE3E3DC)
internal val DarkSurfaceVariant = Color(0xFF45483C)
internal val DarkOnSurfaceVariant = Color(0xFFC5C8B8)
internal val DarkOutline = Color(0xFF8F9284)
internal val DarkSurfaceContainerLowest = Color(0xFF0A0B0D)
internal val DarkSurfaceContainerLow = Color(0xFF17191B)
internal val DarkSurfaceContainer = Color(0xFF1C1E20)
internal val DarkSurfaceContainerHigh = Color(0xFF26292A)
internal val DarkSurfaceContainerHighest = Color(0xFF313435)

/** Couleurs sémantiques par type d'entraînement (indépendantes du schéma dynamique). */
object TrainingColors {
    val Strength = Color(0xFF5B7CFA)
    val Cardio = Color(0xFFFF7A45)
    val Mobility = Color(0xFF2EC4B6)
    val Recovery = Color(0xFFA78BFA)
    val Nutrition = Color(0xFFF2B705)
}
