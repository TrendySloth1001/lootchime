package app.lootchime.ui.components

import android.content.Context
import android.text.format.DateFormat
import app.lootchime.data.model.Offer
import app.lootchime.data.model.OfferKind
import java.util.Calendar
import java.util.Date

const val HOUR = 60 * 60_000L

const val DAY = 24 * HOUR

internal fun timingText(context: Context, o: Offer): String? {
    val now = System.currentTimeMillis()
    return when {
        o.upcoming -> "Starts ${formatTimePlain(context, o.startMillis!!)} · in ${duration(o.startMillis - now)}"
        o.endMillis != null && o.endMillis > now -> "Ends in ${duration(o.endMillis - now)}"
        else -> null
    }
}

internal fun duration(ms: Long): String {
    val d = ms / DAY
    val h = (ms % DAY) / HOUR
    val m = (ms % HOUR) / 60_000
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        else -> "${m}m"
    }
}

internal fun reminderTitle(o: Offer): String = when {
    o.kind == OfferKind.FREE && o.upcoming -> "🎮 Free now: ${o.title}"
    o.kind == OfferKind.FREE -> "🎮 Claim free: ${o.title}"
    o.kind == OfferKind.STORE && (o.savingsPercent ?: 0) == 0 -> "🎮 ${o.title}"
    else -> "🏷️ Deal: ${o.title}"
}

internal fun reminderNote(o: Offer): String = buildString {
    append(o.platforms.joinToString(", "))
    if ((o.savingsPercent ?: 0) in 1..99) append(" · ${o.salePrice} (was ${o.normalPrice}, -${o.savingsPercent}%)")
    else if (o.kind == OfferKind.STORE) o.salePrice?.let { append(" · $it") }
    else o.normalPrice?.let { append(" · worth $it") }
}

fun formatTimePlain(context: Context, millis: Long): String {
    val date = Date(millis)
    return DateFormat.getMediumDateFormat(context).format(date) + " " + DateFormat.getTimeFormat(context).format(date)
}

fun tomorrowAt9(): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, 1)
    set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis
