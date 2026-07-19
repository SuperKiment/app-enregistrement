package com.kiment.nightrecorder.ui.report

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiment.nightrecorder.data.db.NoiseSampleEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Bruit max par minute sur la nuit. Série unique : ligne 2dp + aire discrète,
 * grille horizontale légère, heures en abscisse.
 */
@Composable
fun NoiseGraph(
    samples: List<NoiseSampleEntity>,
    modifier: Modifier = Modifier,
) {
    if (samples.size < 2) return

    val lineColor = MaterialTheme.colorScheme.primary
    val fillColor = lineColor.copy(alpha = 0.15f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val labelTextSizePx = with(density) { 11.sp.toPx() }

    val minDb = floor((samples.minOf { it.maxDb } - 3) / 10) * 10
    val maxDb = ceil((samples.maxOf { it.maxDb } + 3) / 10) * 10
    val startMs = samples.first().minuteEpochMs
    val endMs = samples.last().minuteEpochMs
    val hourFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp),
    ) {
        val bottomPad = labelTextSizePx * 1.8f
        val leftPad = labelTextSizePx * 2.6f
        val plotWidth = size.width - leftPad
        val plotHeight = size.height - bottomPad

        fun x(epochMs: Long): Float =
            leftPad + plotWidth * (epochMs - startMs).toFloat() / (endMs - startMs).toFloat()

        fun y(db: Double): Float =
            (plotHeight * (1 - (db - minDb) / (maxDb - minDb))).toFloat()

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

        // Grille horizontale + graduations dB (pas de 10 dB, max 5 lignes).
        val stepDb = maxOf(10.0, ceil((maxDb - minDb) / 5 / 10) * 10)
        var gridDb = minDb
        while (gridDb <= maxDb) {
            val gy = y(gridDb)
            drawLine(gridColor, Offset(leftPad, gy), Offset(size.width, gy), strokeWidth = 1f)
            drawContext.canvas.nativeCanvas.drawText(
                "${gridDb.toInt()}", 0f, gy + labelTextSizePx / 3, labelPaint,
            )
            gridDb += stepDb
        }

        // Heures en abscisse : début, milieu, fin.
        for (t in listOf(startMs, (startMs + endMs) / 2, endMs)) {
            val text = hourFormat.format(Date(t))
            val tx = (x(t) - labelPaint.measureText(text) / 2)
                .coerceIn(leftPad, size.width - labelPaint.measureText(text))
            drawContext.canvas.nativeCanvas.drawText(text, tx, size.height, labelPaint)
        }

        // Aire puis ligne.
        val linePath = Path()
        samples.forEachIndexed { i, s ->
            val px = x(s.minuteEpochMs)
            val py = y(s.maxDb)
            if (i == 0) linePath.moveTo(px, py) else linePath.lineTo(px, py)
        }
        val areaPath = Path().apply {
            addPath(linePath)
            lineTo(x(endMs), plotHeight)
            lineTo(x(startMs), plotHeight)
            close()
        }
        drawPath(areaPath, fillColor)
        drawPath(linePath, lineColor, style = Stroke(width = 2.dp.toPx()))
    }
}
