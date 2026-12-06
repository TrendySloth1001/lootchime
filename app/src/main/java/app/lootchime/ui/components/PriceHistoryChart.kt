package app.lootchime.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.PricePoint
import java.text.DateFormat
import java.util.Date

/**
 * Prices are steps, not slopes: a price holds until the next one is seen, so the line moves
 * flat and then jumps, and runs on to today. Lower is better, so it's drawn as it is.
 */
private fun steps(history: List<PricePoint>, now: Long): List<Pair<Long, Double>> = buildList {
    history.forEachIndexed { i, p ->
        if (i > 0) add(p.at to history[i - 1].usd)
        add(p.at to p.usd)
    }
    history.lastOrNull()?.let { if (now > it.at) add(now to it.usd) }
}

/**
 * The prices this phone has seen for a watched game, with the user's target as a dashed line.
 * With one price so far it says when tracking began instead of drawing a flat line.
 */
@Composable
fun PriceHistoryChart(history: List<PricePoint>, targetUsd: Double?, modifier: Modifier = Modifier, showTitle: Boolean = true) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (history.size < 2) {
        Text(
            history.firstOrNull()?.let { "Price history starts ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it.at))} and fills in as prices change." }
                ?: "Price history fills in as prices are checked.",
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = modifier,
        )
        return
    }
    val low = history.minOf { it.usd }
    val high = history.maxOf { it.usd }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (showTitle) "Price history" else "", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                "Low ${if (low == 0.0) "Free" else moneyUsd(low)} · High ${moneyUsd(high)}",
                style = MaterialTheme.typography.labelMedium,
                color = muted,
            )
        }
        Sparkline(history, targetUsd, Modifier.fillMaxWidth().height(96.dp), strokeWidth = 3.dp, fill = true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val fmt = DateFormat.getDateInstance(DateFormat.MEDIUM)
            Text(fmt.format(Date(history.first().at)), style = MaterialTheme.typography.labelSmall, color = muted)
            Text("Today", style = MaterialTheme.typography.labelSmall, color = muted)
        }
    }
}

/** A small step line of [history]; drawn left to right when it first appears. */
@Composable
fun Sparkline(
    history: List<PricePoint>,
    targetUsd: Double? = null,
    modifier: Modifier = Modifier.size(width = 64.dp, height = 24.dp),
    strokeWidth: Dp = 2.dp,
    fill: Boolean = false,
) {
    val line = MaterialTheme.colorScheme.primary
    val target = MaterialTheme.colorScheme.tertiary
    val reveal = remember(history) { Animatable(0f) }
    LaunchedEffect(history) { reveal.animateTo(1f, tween(900)) }
    val now = remember(history) { System.currentTimeMillis() }
    val pts = remember(history, now) { steps(history, now) }
    Canvas(modifier) {
        if (pts.size < 2) return@Canvas
        val t0 = pts.first().first
        val span = (pts.last().first - t0).coerceAtLeast(1)
        val prices = pts.map { it.second } + listOfNotNull(targetUsd)
        // A scale at least 20% of the price tall, so a cent of rounding doesn't look like a crash.
        val minRange = (prices.max() * 0.2).coerceAtLeast(0.5)
        val mid = (prices.max() + prices.min()) / 2
        val span0 = maxOf(prices.max() - prices.min(), minRange)
        val lo = (mid - span0 / 2).coerceAtLeast(0.0)
        val hi = lo + span0
        val range = hi - lo
        val pad = strokeWidth.toPx()
        fun x(t: Long) = (t - t0).toFloat() / span * size.width
        fun y(p: Double) = pad + ((hi - p) / range).toFloat() * (size.height - 2 * pad)
        val path = Path().apply {
            moveTo(x(pts[0].first), y(pts[0].second))
            pts.drop(1).forEach { lineTo(x(it.first), y(it.second)) }
        }
        clipRect(right = size.width * reveal.value) {
            if (fill) {
                val area = Path().apply {
                    addPath(path)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(line.copy(alpha = 0.28f), line.copy(alpha = 0f))))
            }
            drawPath(path, line, style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(line, radius = strokeWidth.toPx() * 1.6f, center = Offset(x(pts.last().first), y(pts.last().second)))
        }
        targetUsd?.let {
            val ty = y(it)
            drawLine(
                target, Offset(0f, ty), Offset(size.width, ty), strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
        }
    }
}
