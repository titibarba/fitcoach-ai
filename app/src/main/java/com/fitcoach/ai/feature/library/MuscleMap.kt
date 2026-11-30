package com.fitcoach.ai.feature.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fitcoach.ai.core.model.MuscleGroup
import com.fitcoach.ai.core.model.MuscleGroup.ABS
import com.fitcoach.ai.core.model.MuscleGroup.ADDUCTORS
import com.fitcoach.ai.core.model.MuscleGroup.BICEPS
import com.fitcoach.ai.core.model.MuscleGroup.CALVES
import com.fitcoach.ai.core.model.MuscleGroup.CHEST
import com.fitcoach.ai.core.model.MuscleGroup.FOREARMS
import com.fitcoach.ai.core.model.MuscleGroup.GLUTES
import com.fitcoach.ai.core.model.MuscleGroup.HAMSTRINGS
import com.fitcoach.ai.core.model.MuscleGroup.HIP_ABDUCTORS
import com.fitcoach.ai.core.model.MuscleGroup.HIP_FLEXORS
import com.fitcoach.ai.core.model.MuscleGroup.LATS
import com.fitcoach.ai.core.model.MuscleGroup.LOWER_BACK
import com.fitcoach.ai.core.model.MuscleGroup.NECK
import com.fitcoach.ai.core.model.MuscleGroup.OBLIQUES
import com.fitcoach.ai.core.model.MuscleGroup.QUADS
import com.fitcoach.ai.core.model.MuscleGroup.SHOULDERS
import com.fitcoach.ai.core.model.MuscleGroup.TRAPS
import com.fitcoach.ai.core.model.MuscleGroup.TRICEPS
import com.fitcoach.ai.core.model.MuscleGroup.UPPER_BACK
import com.fitcoach.ai.ui.label

/*
 * Illustration schématique (et non anatomique) des muscles sollicités, dessinée en vectoriel :
 * aucune image externe. Repère de 100 × 220 unités par silhouette, symétrique.
 */

private fun mirror(r: Rect) = Rect(100f - r.right, r.top, 100f - r.left, r.bottom)
private fun pair(l: Float, t: Float, r: Float, b: Float) = Rect(l, t, r, b).let { listOf(it, mirror(it)) }

private val FRONT: Map<MuscleGroup, List<Rect>> = linkedMapOf(
    NECK to listOf(Rect(44f, 27f, 56f, 36f)),
    SHOULDERS to pair(22f, 37f, 34f, 52f),
    CHEST to pair(34f, 41f, 49.5f, 60f),
    BICEPS to pair(19f, 52f, 29f, 80f),
    FOREARMS to pair(14f, 84f, 26f, 120f),
    ABS to listOf(Rect(42f, 62f, 58f, 102f)),
    OBLIQUES to pair(33f, 64f, 41f, 100f),
    HIP_FLEXORS to pair(36f, 104f, 46f, 118f),
    QUADS to pair(32f, 122f, 48f, 168f),
    ADDUCTORS to pair(45f, 122f, 49.5f, 150f),
    CALVES to pair(34f, 176f, 46f, 206f),
)

private val BACK: Map<MuscleGroup, List<Rect>> = linkedMapOf(
    NECK to listOf(Rect(44f, 27f, 56f, 36f)),
    TRAPS to listOf(Rect(36f, 33f, 64f, 47f)),
    SHOULDERS to pair(22f, 37f, 34f, 52f),
    UPPER_BACK to listOf(Rect(36f, 46f, 64f, 66f)),
    LATS to pair(30f, 52f, 42f, 88f),
    TRICEPS to pair(19f, 50f, 29f, 80f),
    FOREARMS to pair(14f, 84f, 26f, 120f),
    LOWER_BACK to listOf(Rect(42f, 86f, 58f, 104f)),
    HIP_ABDUCTORS to pair(29f, 100f, 36f, 116f),
    GLUTES to pair(33f, 104f, 49.5f, 126f),
    HAMSTRINGS to pair(32f, 128f, 48f, 170f),
    CALVES to pair(33f, 174f, 47f, 206f),
)

@Composable
fun MuscleMap(
    primary: MuscleGroup,
    secondary: Set<MuscleGroup>,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val highlight = colors.primary
    val body = colors.surfaceVariant
    val idle = colors.onSurfaceVariant.copy(alpha = 0.12f)
    val description = buildString {
        append("Illustration des muscles sollicités : ${primary.label} (principal)")
        if (secondary.isNotEmpty()) append(", " + secondary.joinToString(", ") { it.label })
    }
    Column(
        modifier.semantics { contentDescription = description }.testTag("muscle_map"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("Face" to FRONT, "Dos" to BACK).forEach { (title, regions) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Canvas(Modifier.fillMaxWidth().aspectRatio(100f / 220f)) {
                        val s = size.width / 100f
                        val wholeBody = primary == MuscleGroup.FULL_BODY || primary == MuscleGroup.CARDIO
                        drawSilhouette(s, if (wholeBody) highlight.copy(alpha = 0.35f) else body)
                        regions.forEach { (muscle, rects) ->
                            val c = when {
                                muscle == primary -> highlight
                                muscle in secondary -> highlight.copy(alpha = 0.45f)
                                else -> idle
                            }
                            rects.forEach { drawRegion(it, s, c) }
                        }
                        if (primary == MuscleGroup.CARDIO && title == "Face") drawHeart(s, colors.tertiary)
                    }
                    Text(title, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

private fun DrawScope.drawRegion(r: Rect, s: Float, color: Color) {
    val w = (r.right - r.left) * s
    val h = (r.bottom - r.top) * s
    drawRoundRect(color, Offset(r.left * s, r.top * s), Size(w, h), CornerRadius(minOf(w, h) / 2f))
}

private fun DrawScope.drawSilhouette(s: Float, color: Color) {
    drawCircle(color, radius = 11f * s, center = Offset(50f * s, 16f * s))
    listOf(
        Rect(44f, 25f, 56f, 38f),          // cou
        Rect(29f, 35f, 71f, 110f),         // tronc
        Rect(31f, 100f, 69f, 128f),        // bassin
    ).forEach { drawRegion(it, s, color) }
    (pair(18f, 38f, 31f, 84f) + pair(13f, 80f, 27f, 124f) + pair(31f, 118f, 49.5f, 172f) + pair(32f, 168f, 48f, 212f))
        .forEach { drawRegion(it, s, color) }
}

private fun DrawScope.drawHeart(s: Float, color: Color) {
    drawCircle(color, radius = 3.2f * s, center = Offset(53f * s, 49f * s))
    drawCircle(color, radius = 3.2f * s, center = Offset(58.5f * s, 49f * s))
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(50f * s, 50f * s); lineTo(61.5f * s, 50f * s); lineTo(55.75f * s, 57.5f * s); close()
    }
    drawPath(path, color)
}
