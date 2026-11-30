package io.github.volt997.healthcenter.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import kotlin.math.max
import kotlin.math.min

data class ChartPoint(
    val at: Instant,
    val value: Double,
)

data class ChartSeries(
    val label: String,
    val color: Color,
    val points: List<ChartPoint>,
)

/**
 * A small, honest line chart.
 *
 * No zero baseline is forced: weight moving from 72.4 to 72.1 should show a slope, not two
 * points on the ceiling of a chart anchored at zero. The range is padded from the readings
 * actually present, and only the three tick labels are drawn — enough to read a value without
 * turning the card into an analytics dashboard.
 */
@Composable
fun TrendChart(
    series: List<ChartSeries>,
    start: Instant,
    end: Instant,
    startLabel: String,
    endLabel: String,
    valueLabel: (Double) -> String,
    chartDescription: String,
    modifier: Modifier = Modifier,
) {
    val surfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val density = LocalDensity.current
    val axisPaint = remember(surfaceMuted, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceMuted.toArgb()
            textSize = with(density) { 10.sp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }

    val allPoints = series.flatMap { it.points }
    val values = allPoints.map { it.value }
    val rawMin = values.minOrNull() ?: 0.0
    val rawMax = values.maxOrNull() ?: 1.0
    val spread = rawMax - rawMin
    val padding = if (spread > 0.0) spread * 0.18 else max(rawMax * 0.06, 1.0)
    // Every metric this chart is used for is non-negative. Padding a small minimum below zero
    // would print a negative body-fat or weight tick, so the floor is zero.
    val yMin = max(0.0, min(rawMin - padding, rawMin - 1.0))
    val yMax = max(rawMax + padding, rawMax + 1.0)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .semantics { contentDescription = chartDescription },
    ) {
        val leftGutter = 38.dp.toPx()
        val rightGutter = 2.dp.toPx()
        val topGutter = 6.dp.toPx()
        val bottomGutter = 22.dp.toPx()
        val plotLeft = leftGutter
        val plotRight = size.width - rightGutter
        val plotTop = topGutter
        val plotBottom = size.height - bottomGutter
        val plotWidth = max(1f, plotRight - plotLeft)
        val plotHeight = max(1f, plotBottom - plotTop)
        val startMillis = start.toEpochMilli().toDouble()
        val endMillis = end.toEpochMilli().toDouble()
        val span = max(1.0, endMillis - startMillis)

        fun xFor(at: Instant): Float =
            plotLeft + (((at.toEpochMilli() - startMillis) / span).toFloat() * plotWidth)

        fun yFor(value: Double): Float =
            plotBottom - (((value - yMin) / (yMax - yMin)).toFloat() * plotHeight)

        val ticks = listOf(yMin, (yMin + yMax) / 2.0, yMax)
        axisPaint.textAlign = Paint.Align.LEFT
        ticks.forEach { tick ->
            val y = yFor(tick)
            drawLine(
                color = gridColor,
                start = Offset(plotLeft, y),
                end = Offset(plotRight, y),
                strokeWidth = 1.dp.toPx(),
            )
            drawContext.canvas.nativeCanvas.drawText(
                valueLabel(tick),
                0f,
                y + axisPaint.textSize / 3f,
                axisPaint,
            )
        }

        val baseline = plotBottom
        series.forEach { line ->
            if (line.points.isEmpty()) return@forEach
            val sorted = line.points.sortedBy { it.at }
            if (series.size == 1) {
                val area = Path().apply {
                    moveTo(xFor(sorted.first().at), baseline)
                    sorted.forEach { moveToOrLineTo(xFor(it.at), yFor(it.value)) }
                    lineTo(xFor(sorted.last().at), baseline)
                    close()
                }
                drawPath(
                    path = area,
                    brush = Brush.verticalGradient(
                        colors = listOf(line.color.copy(alpha = 0.18f), Color.Transparent),
                        startY = plotTop,
                        endY = baseline,
                    ),
                )
            }

            val path = Path().apply {
                sorted.forEachIndexed { index, point ->
                    val x = xFor(point.at)
                    val y = yFor(point.value)
                    if (index == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(
                path = path,
                color = line.color,
                style = Stroke(
                    width = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            sorted.forEach { point ->
                drawCircle(
                    color = line.color,
                    radius = 3.dp.toPx(),
                    center = Offset(xFor(point.at), yFor(point.value)),
                )
            }
        }

        axisPaint.textAlign = Paint.Align.LEFT
        drawContext.canvas.nativeCanvas.drawText(
            startLabel,
            plotLeft,
            size.height - 3.dp.toPx(),
            axisPaint,
        )
        axisPaint.textAlign = Paint.Align.RIGHT
        drawContext.canvas.nativeCanvas.drawText(
            endLabel,
            plotRight,
            size.height - 3.dp.toPx(),
            axisPaint,
        )
    }
}

private fun Path.moveToOrLineTo(x: Float, y: Float) {
    // The first point needs moveTo; every later point extends the same silhouette.
    if (isEmpty) moveTo(x, y) else lineTo(x, y)
}
