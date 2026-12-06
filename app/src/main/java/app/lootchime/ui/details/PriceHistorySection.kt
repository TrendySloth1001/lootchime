package app.lootchime.ui.details

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.GameDetails
import app.lootchime.data.model.PricePoint
import app.lootchime.data.model.WatchedGame
import app.lootchime.data.model.parseUsd
import app.lootchime.data.remote.PriceLog
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.Icon
import app.lootchime.ui.components.moneyUsd
import app.lootchime.ui.components.LocalCurrency
import app.lootchime.ui.components.convertPrice
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val Down = Color(0xFF5BD18B)
private val Amber = Color(0xFFF2B84B)
private const val DAY = 24 * 60 * 60_000L

/** Everything known about a game's price, from whichever sources have it. */
private class PriceStory(
    val now: Double?,
    val usual: Double?,
    val low: PricePoint?,
    val lowShop: String?,
    /** A real price line: IsThereAnyDeal's log, or what this phone tracked. */
    val line: List<PricePoint>,
    val fromLog: Boolean,
    val sales: Int?,
)

private fun story(d: GameDetails?, watched: WatchedGame?, log: PriceLog?): PriceStory? {
    val storeNow = d?.prices?.mapNotNull { if (it.price == "Free") 0.0 else parseUsd(it.price) }?.minOrNull()
    val storeUsual = d?.prices?.mapNotNull { parseUsd(it.retail) }?.maxOrNull()
    val now = storeNow ?: watched?.currentUsd ?: log?.best?.lastOrNull()?.usd
    val csLow = parseUsd(d?.lowestEver)?.let { PricePoint(d?.lowestEverDate ?: 0, it) }
    val low = listOfNotNull(log?.low, csLow, watched?.lowestEverUsd?.let { PricePoint(0, it) })
        .minWithOrNull(compareBy<PricePoint> { it.usd }.thenByDescending { it.at })
    val line = log?.best?.takeIf { it.size >= 2 } ?: watched?.history?.takeIf { it.size >= 2 }.orEmpty()
    val usual = log?.regular ?: storeUsual ?: watched?.retailUsd
    if (now == null && low == null && line.isEmpty()) return null
    return PriceStory(
        now = now, usual = usual?.takeIf { it > 0 }, low = low,
        lowShop = log?.lowShop?.takeIf { log.low == low },
        line = line, fromLog = log?.best?.size?.let { it >= 2 } == true, sales = log?.sales,
    )
}

/**
 * The game's price over time for every game with PC store prices: a chart of what's known (the
 * full log with an IsThereAnyDeal key, else this phone's tracked prices, else the lowest ever and
 * today's price against the usual price), a buy verdict, and the price alert.
 */
fun LazyListScope.priceHistorySection(
    d: GameDetails?,
    watched: WatchedGame?,
    log: PriceLog?,
    canWatch: Boolean,
    fullHistory: Boolean,
    onEdit: () -> Unit,
) {
    val s = story(d, watched, log) ?: return
    item { SectionTitle("Price history", trailing = if (watched != null) "Edit alert" else null, onClick = if (watched != null) onEdit else null) }
    item {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = GroupedList.itemColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Figures(s)
                Verdict(s)
                PriceChart(s, watched?.targetUsd, Modifier.fillMaxWidth().height(170.dp))
                s.usual?.let { usual -> if (s.now != null && s.low != null && usual > s.low.usd) RangeBar(s.low.usd, usual, s.now) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Footer(s, watched, canWatch, fullHistory, onEdit)
            }
        }
    }
}

@Composable
private fun Figures(s: PriceStory) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text("Today", style = MaterialTheme.typography.labelMedium, color = muted)
            Text(
                s.now?.let { price(it) } ?: "—",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        s.usual?.let { Figure("Usual", price(it), muted) }
        s.low?.let { Figure("Lowest ever", price(it.usd), Down, Modifier.padding(start = 20.dp)) }
    }
}

@Composable
private fun Figure(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.End, modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

/** Whether today is a good day to buy, judged against the usual and lowest prices. */
@Composable
private fun Verdict(s: PriceStory) {
    val now = s.now ?: return
    val low = s.low?.usd
    val usual = s.usual
    val off = if (usual != null && usual > 0) ((1 - now / usual) * 100).roundToInt() else 0
    val lowDate = s.low?.at?.takeIf { it > 0 }?.let { " on " + date(it) }.orEmpty()
    val (color, icon, headline, detail) = when {
        now == 0.0 -> Quad(Down, HugeIcons.CheckmarkBadge01, "Free right now", "Claim it while it lasts.")
        low != null && now <= low + 0.01 -> Quad(Down, HugeIcons.CheckmarkBadge01, "Lowest price ever", "It has never been cheaper. A great time to buy.")
        low != null && now <= low * 1.15 + 0.5 -> Quad(Down, HugeIcons.ChartDecrease, "Close to its lowest", "Only ${price(now - low)} above its record low of ${price(low)}$lowDate.")
        off > 0 -> Quad(Amber, HugeIcons.Tag01, "$off% off the usual price", low?.let { "It has been as low as ${price(it)}$lowDate. Worth watching for a deeper cut." } ?: "Watch it to catch a deeper cut.")
        else -> Quad(MaterialTheme.colorScheme.onSurfaceVariant, HugeIcons.Clock01, "Full price", low?.let { "It has sold for ${price(it)}$lowDate. Wait for a sale." } ?: "No discount right now.")
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(color.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

/**
 * Prices over time on a scale from zero, with the usual price as a dashed line. A real price line
 * is drawn as steps; without one, the lowest ever and today's price stand as marked points, so
 * nothing in between is made up.
 */
@Composable
private fun PriceChart(s: PriceStory, targetUsd: Double?, modifier: Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val target = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall
    val reveal = remember(s) { Animatable(0f) }
    LaunchedEffect(s) { reveal.animateTo(1f, tween(1100)) }
    val today = remember { System.currentTimeMillis() }
    val currency = LocalCurrency.current
    // Canvas labels can't call composables, so the currency is read here.
    fun usdText(v: Double) = if (v == 0.0) "Free" else convertPrice(app.lootchime.data.model.usd(v), currency)

    Canvas(modifier) {
        val axisH = 22.dp.toPx()
        val top = 18.dp.toPx()
        val h = size.height - axisH - top
        val w = size.width
        val known = s.line.map { it.at } + listOfNotNull(s.low?.at?.takeIf { it > 0 })
        val t0 = minOf(known.minOrNull() ?: today, today - 90 * DAY).let { it - (today - it) / 20 }
        val t1 = today
        val prices = s.line.map { it.usd } + listOfNotNull(s.now, s.usual, s.low?.usd, targetUsd)
        val hi = (prices.maxOrNull() ?: 1.0).coerceAtLeast(1.0) * 1.12
        fun x(t: Long) = ((t - t0).toFloat() / (t1 - t0).coerceAtLeast(1)) * w
        fun y(p: Double) = top + (1 - (p / hi).toFloat()) * h

        // Gridlines at the base and halfway.
        listOf(0.0, hi / 2).forEach { drawLine(grid, Offset(0f, y(it)), Offset(w, y(it)), 1.dp.toPx()) }

        // Usual price.
        s.usual?.let { u ->
            drawLine(muted.copy(alpha = 0.7f), Offset(0f, y(u)), Offset(w, y(u)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            val t = measurer.measure("Usual " + usdText(u), label.copy(color = muted))
            drawText(t, topLeft = Offset(w - t.size.width, y(u) - t.size.height - 2.dp.toPx()))
        }
        targetUsd?.let { tg ->
            drawLine(target, Offset(0f, y(tg)), Offset(w, y(tg)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
        }

        clipRect(right = w * reveal.value) {
            if (s.line.size >= 2) {
                val pts = buildList {
                    s.line.forEachIndexed { i, p ->
                        if (i > 0) add(p.at to s.line[i - 1].usd)
                        add(p.at to p.usd)
                    }
                    add(today to (s.now ?: s.line.last().usd))
                }
                val path = Path().apply {
                    moveTo(x(pts[0].first), y(pts[0].second))
                    pts.drop(1).forEach { lineTo(x(it.first), y(it.second)) }
                }
                val area = Path().apply {
                    addPath(path)
                    lineTo(x(today), y(0.0))
                    lineTo(x(pts[0].first), y(0.0))
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(primary.copy(alpha = 0.30f), primary.copy(alpha = 0f)), startY = top, endY = y(0.0)))
                drawPath(path, primary, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            // Lowest ever, as a marked point with a stem.
            s.low?.takeIf { it.at > 0 && it.at >= t0 }?.let { lo ->
                val c = Offset(x(lo.at), y(lo.usd))
                drawLine(Down.copy(alpha = 0.5f), c, Offset(c.x, y(0.0)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
                drawCircle(Down.copy(alpha = 0.25f), 9.dp.toPx(), c)
                drawCircle(Down, 4.5.dp.toPx(), c)
                val t = measurer.measure("Low " + usdText(lo.usd), label.copy(color = Down, fontWeight = FontWeight.Bold))
                val lx = (c.x - t.size.width / 2).coerceIn(0f, w - t.size.width)
                val ly = (c.y - t.size.height - 10.dp.toPx()).coerceAtLeast(0f)
                drawText(t, topLeft = Offset(lx, ly))
            }
        }
        // Today.
        s.now?.let { n ->
            val c = Offset(x(today), y(n))
            if (s.line.size < 2) drawLine(primary.copy(alpha = 0.5f), c, Offset(c.x, y(0.0)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
            drawCircle(primary.copy(alpha = 0.25f * reveal.value), 10.dp.toPx(), c)
            drawCircle(primary, 5.dp.toPx() * reveal.value, c)
        }

        // Dates along the bottom.
        val style = TextStyle(color = muted, fontSize = label.fontSize)
        val first = measurer.measure(monthYear(t0), style)
        drawText(first, topLeft = Offset(0f, size.height - first.size.height))
        val mid = measurer.measure(monthYear((t0 + t1) / 2), style)
        drawText(mid, topLeft = Offset(w / 2 - mid.size.width / 2, size.height - mid.size.height))
        val last = measurer.measure("Today", style)
        drawText(last, topLeft = Offset(w - last.size.width, size.height - last.size.height))
    }
}

/** Where today's price sits between the lowest ever and the usual price. */
@Composable
private fun RangeBar(low: Double, usual: Double, now: Double) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val f = ((now - low) / (usual - low)).toFloat().coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier.fillMaxWidth().height(6.dp).background(
                    Brush.horizontalGradient(listOf(Down, Amber, Color(0xFFE5636A))),
                    RoundedCornerShape(3.dp),
                ),
            )
            Box(
                Modifier
                    .offset(x = (maxWidth - 14.dp) * f)
                    .size(14.dp)
                    .background(Color.White, CircleShape)
                    .padding(3.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
        Row(Modifier.fillMaxWidth()) {
            Text("Record low", style = MaterialTheme.typography.labelSmall, color = muted)
            Spacer(Modifier.weight(1f))
            Text("Usual price", style = MaterialTheme.typography.labelSmall, color = muted)
        }
    }
}

@Composable
private fun Footer(s: PriceStory, watched: WatchedGame?, canWatch: Boolean, fullHistory: Boolean, onEdit: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (watched != null) HugeIcons.Notification01 else HugeIcons.ChartLineData01, contentDescription = null, tint = muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    watched != null -> watched.targetUsd?.let { "Alert when it's ${moneyUsd(it)} or less" } ?: "Alert at its lowest price ever"
                    else -> "Not watching this game's price"
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                when {
                    s.fromLog -> "IsThereAnyDeal · last 3 years" + (s.sales?.takeIf { it > 0 }?.let { " · $it sale${if (it > 1) "s" else ""}" } ?: "") +
                        (s.lowShop?.takeIf { it.isNotBlank() }?.let { " · low at $it" } ?: "")
                    s.line.isNotEmpty() -> "Tracked on this phone since ${date(s.line.first().at)}" + if (!fullHistory) " · full history in Settings" else ""
                    fullHistory -> "CheapShark · no longer history found for this game"
                    else -> "CheapShark · add an IsThereAnyDeal key in Settings for full history"
                },
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
        }
        if (watched == null && canWatch) TextButton(onClick = onEdit) { Text("Watch") }
    }
}

@Composable
private fun price(usd: Double): String = if (usd == 0.0) "Free" else moneyUsd(usd)


private fun date(at: Long): String = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(at))
private fun monthYear(at: Long): String = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(at))
