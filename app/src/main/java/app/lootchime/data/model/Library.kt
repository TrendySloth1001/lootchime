package app.lootchime.data.model

/** A free game (or loot) the user marked as claimed. [worthUsd] is its normal price, if known. */
data class ClaimedGame(
    val offerId: String,
    val title: String,
    val imageUrl: String?,
    val platform: String,
    val worthUsd: Double?,
    val claimedAt: Long,
    val url: String,
)

/**
 * A game whose price the user watches. Prices are US dollars from CheapShark.
 * With no [targetUsd], the user is alerted when it hits its lowest price ever.
 */
/** A price seen at a moment, in US dollars. */
data class PricePoint(val at: Long, val usd: Double)

data class WatchedGame(
    val gameId: String,
    val title: String,
    val imageUrl: String?,
    val steamAppId: String?,
    val targetUsd: Double?,
    val addedAt: Long,
    val fromWishlist: Boolean = false,
    val currentUsd: Double? = null,
    val retailUsd: Double? = null,
    val currentStoreId: String? = null,
    val currentDealId: String? = null,
    val lowestEverUsd: Double? = null,
    /** Price we last alerted about, so the same price doesn't alert twice. */
    val notifiedUsd: Double? = null,
    /** Prices seen over time, oldest first, recorded on this phone since the game was watched. */
    val history: List<PricePoint> = emptyList(),
) {
    /** [history] plus the current price, if it changed or the last point is over 12 hours old. Keeps 180 points. */
    fun withPricePoint(now: Long = System.currentTimeMillis()): WatchedGame {
        val price = currentUsd ?: return this
        val last = history.lastOrNull()
        if (last != null && last.usd == price && now - last.at < 12 * 60 * 60_000L) return this
        return copy(history = (history + PricePoint(now, price)).takeLast(180))
    }

    val savingsPercent: Int?
        get() = if (currentUsd != null && retailUsd != null && retailUsd > 0) ((1 - currentUsd / retailUsd) * 100).toInt() else null

    /** True when the current price meets the target, or matches the lowest ever when there's no target. */
    val isHit: Boolean
        get() = currentUsd != null && (
            targetUsd?.let { currentUsd <= it } ?: (lowestEverUsd != null && currentUsd <= lowestEverUsd + 0.001)
        )

    /** An offer the game page can open. */
    fun toOffer() = Offer(
        id = "watch:$gameId",
        kind = OfferKind.DEAL,
        title = title,
        platforms = listOfNotNull(currentStoreId?.let { DealStores.NAMES[it] } ?: "PC"),
        source = currentStoreId?.let { DealStores.NAMES[it] } ?: "PC",
        url = currentDealId?.let { "https://www.cheapshark.com/redirect?dealID=$it" }
            ?: "https://www.cheapshark.com/search#q:${java.net.URLEncoder.encode(title, "UTF-8")}",
        imageUrl = steamAppId?.let { "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$it/capsule_616x353.jpg" } ?: imageUrl,
        fallbackImageUrl = imageUrl,
        normalPrice = retailUsd?.let { usd(it) },
        salePrice = currentUsd?.let { if (it == 0.0) "Free" else usd(it) },
        savingsPercent = savingsPercent,
        startMillis = null,
        endMillis = null,
        steamAppId = steamAppId,
        cheapSharkGameId = gameId,
        storeId = currentStoreId,
    )
}

fun usd(v: Double): String = "$" + String.format(java.util.Locale.US, "%.2f", v)

/** Parses "$19.99" (or "19.99") into dollars. */
fun parseUsd(s: String?): Double? = s?.trim()?.removePrefix("$")?.replace(",", "")?.toDoubleOrNull()
