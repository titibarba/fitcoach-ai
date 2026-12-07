package com.fitcoach.ai.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Point d'un graphique : libellé d'axe court, libellé détaillé (sélection) et valeur. */
data class ChartEntry(val axisLabel: String, val detailLabel: String, val value: Double)

/** En-tête commun : valeur du point sélectionné (ou consigne) au-dessus du graphique. */
@Composable
private fun SelectionHeader(entries: List<ChartEntry>, selected: Int?, format: (Double) -> String, tag: String) {
    val text = selected?.let { entries.getOrNull(it) }?.let { "${it.detailLabel} : ${format(it.value)}" }
        ?: "Touchez le graphique pour voir une valeur"
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("${tag}_selection"),
    )
}

@Composable
private fun AxisLabels(entries: List<ChartEntry>) {
    if (entries.isEmpty()) return
    Row(Modifier.fillMaxWidth()) {
        val picks = listOf(0, entries.size / 2, entries.lastIndex).distinct()
        picks.forEachIndexed { i, idx ->
            Text(
                entries[idx].axisLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = when (i) { 0 -> TextAlign.Start; picks.lastIndex -> TextAlign.End; else -> TextAlign.Center },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun description(title: String, entries: List<ChartEntry>, format: (Double) -> String) =
    "$title. " + entries.joinToString("; ") { "${it.detailLabel} ${format(it.value)}" }

/** Graphique en barres interactif (toucher une barre affiche sa valeur). */
@Composable
fun BarChart(
    title: String,
    entries: List<ChartEntry>,
    color: Color,
    format: (Double) -> String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    var selected by remember(entries) { mutableStateOf<Int?>(entries.indexOfLast { it.value > 0 }.takeIf { it >= 0 }) }
    val max = (entries.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(1e-9)
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier.fillMaxWidth().testTag(tag)) {
        SelectionHeader(entries, selected, format, tag)
        Text("max ${format(max.takeIf { it > 1e-6 } ?: 0.0)}", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(vertical = 4.dp)
                .semantics { contentDescription = description(title, entries, format) }
                .pointerInput(entries) {
                    detectTapGestures { pos ->
                        if (entries.isNotEmpty()) selected = (pos.x / (size.width.toFloat() / entries.size)).toInt().coerceIn(0, entries.lastIndex)
                    }
                },
        ) {
            if (entries.isEmpty()) return@Canvas
            val slot = size.width / entries.size
            val barWidth = (slot * 0.7f).coerceAtMost(48.dp.toPx())
            entries.forEachIndexed { i, e ->
                val x = i * slot + (slot - barWidth) / 2
                drawRoundRect(track, Offset(x, 0f), Size(barWidth, size.height), CornerRadius(6.dp.toPx()))
                val h = (e.value / max * size.height).toFloat()
                if (h > 0f) {
                    drawRoundRect(
                        if (selected == i) color else color.copy(alpha = 0.6f),
                        Offset(x, size.height - h), Size(barWidth, h), CornerRadius(6.dp.toPx()),
                    )
                }
            }
        }
        AxisLabels(entries)
    }
}

/** Courbe interactive (toucher sélectionne le point le plus proche). */
@Composable
fun LineChart(
    title: String,
    entries: List<ChartEntry>,
    color: Color,
    format: (Double) -> String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    var selected by remember(entries) { mutableStateOf<Int?>(entries.lastIndex.takeIf { it >= 0 }) }
    val min = entries.minOfOrNull { it.value } ?: 0.0
    val max = entries.maxOfOrNull { it.value } ?: 0.0
    val span = (max - min).takeIf { it > 1e-9 } ?: 1.0
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.fillMaxWidth().testTag(tag)) {
        SelectionHeader(entries, selected, format, tag)
        Text("de ${format(min)} à ${format(max)}", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(vertical = 8.dp)
                .semantics { contentDescription = description(title, entries, format) }
                .pointerInput(entries) {
                    detectTapGestures { pos ->
                        if (entries.size == 1) selected = 0
                        else if (entries.isNotEmpty()) {
                            val step = size.width.toFloat() / entries.lastIndex
                            selected = entries.indices.minByOrNull { abs(it * step - pos.x) }
                        }
                    }
                },
        ) {
            if (entries.isEmpty()) return@Canvas
            listOf(0f, 0.5f, 1f).forEach { f -> drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1f) }
            fun pt(i: Int): Offset {
                val x = if (entries.size == 1) size.width / 2 else i * size.width / entries.lastIndex
                val y = size.height - ((entries[i].value - min) / span * size.height).toFloat()
                return Offset(x, if (max == min) size.height / 2 else y)
            }
            if (entries.size > 1) {
                val path = Path().apply { moveTo(pt(0).x, pt(0).y); for (i in 1..entries.lastIndex) lineTo(pt(i).x, pt(i).y) }
                drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
            }
            entries.indices.forEach { i ->
                drawCircle(color, radius = if (selected == i) 7.dp.toPx() else 4.dp.toPx(), center = pt(i))
            }
        }
        AxisLabels(entries)
    }
}
