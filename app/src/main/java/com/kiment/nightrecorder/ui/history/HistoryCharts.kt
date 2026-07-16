package com.kiment.nightrecorder.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/** Un segment de barre empilée (valeur + couleur d'identité de la catégorie). */
data class BarSegment(val value: Float, val color: Color)

/**
 * Barres empilées, une barre par nuit (chronologique gauche → droite).
 * Style aligné sur [com.kiment.nightrecorder.ui.report.NoiseGraph] : marks
 * fins, coins arrondis côté haut, grille horizontale légère, libellés discrets.
 */
@Composable
fun StackedBarChart(
    bars: List<List<BarSegment>>,
    xLabels: List<String?>,
    modifier: Modifier = Modifier,
) {
    if (bars.isEmpty()) return

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val labelTextSizePx = with(density) { 11.sp.toPx() }

    val maxTotal = bars.maxOf { bar -> bar.sumOf { it.value.toDouble() } }.toFloat()
        .coerceAtLeast(1f)
    // Plafond « rond » : multiple de 1/2/5×10^k juste au-dessus du max.
    val step = niceStep(maxTotal)
    val top = ceil(maxTotal / step) * step

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp),
    ) {
        val bottomPad = labelTextSizePx * 1.8f
        val leftPad = labelTextSizePx * 2.6f
        val plotWidth = size.width - leftPad
        val plotHeight = size.height - bottomPad

        val labelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(
                (labelColor.alpha * 255).toInt(),
                (labelColor.red * 255).toInt(),
                (labelColor.green * 255).toInt(),
                (labelColor.blue * 255).toInt(),
            )
            textSize = labelTextSizePx
            isAntiAlias = true
        }

        // Grille + graduations.
        var grid = 0f
        while (grid <= top) {
            val gy = plotHeight * (1 - grid / top)
            drawLine(gridColor, Offset(leftPad, gy), Offset(size.width, gy), strokeWidth = 1f)
            drawContext.canvas.nativeCanvas.drawText(
                "${grid.toInt()}", 0f, gy + labelTextSizePx / 3, labelPaint,
            )
            grid += step
        }

        // Barres : gap de 2dp minimum entre voisines et entre segments.
        val gap = 2.dp.toPx()
        val slot = plotWidth / bars.size
        val barWidth = (slot - gap).coerceAtLeast(1f)
        bars.forEachIndexed { i, segments ->
            val x = leftPad + slot * i + gap / 2
            var yBottom = plotHeight
            segments.forEach { segment ->
                if (segment.value > 0f) {
                    val h = plotHeight * (segment.value / top)
                    drawRect(
                        segment.color,
                        topLeft = Offset(x, yBottom - h),
                        size = androidx.compose.ui.geometry.Size(barWidth, h),
                    )
                    yBottom -= h + gap
                }
            }
        }

        // Libellés x fournis (typiquement première et dernière nuit).
        xLabels.forEachIndexed { i, label ->
            if (label != null) {
                val cx = leftPad + slot * i + slot / 2
                val tx = (cx - labelPaint.measureText(label) / 2)
                    .coerceIn(leftPad, size.width - labelPaint.measureText(label))
                drawContext.canvas.nativeCanvas.drawText(label, tx, size.height, labelPaint)
            }
        }
    }
}

/** Pas de grille en progression 1-2-5 : au plus 4 lignes au-dessus de zéro. */
private fun niceStep(max: Float): Float {
    val steps = generateSequence(1f) { it * 10 }
        .flatMap { sequenceOf(it, it * 2, it * 5) }
    return steps.first { max / it <= 4f }
}
