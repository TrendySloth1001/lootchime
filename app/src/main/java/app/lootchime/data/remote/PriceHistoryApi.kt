package app.lootchime.data.remote

import app.lootchime.data.model.PricePoint
import java.net.URLEncoder
import java.time.OffsetDateTime
import java.time.ZoneOffset
import org.json.JSONArray
import org.json.JSONObject

/** A game's past prices across PC stores, in US dollars. */
data class PriceLog(
    /** The cheapest price on offer anywhere after each change, oldest first. */
    val best: List<PricePoint>,
    /** The usual (undiscounted) price. */
    val regular: Double?,
    /** The cheapest it has ever been, when, and where. */
    val low: PricePoint?,
    val lowShop: String?,
    /** How many separate sales the log saw. */
    val sales: Int,
)

/**
 * Full price history from IsThereAnyDeal (docs.isthereanydeal.com). It needs the user's own free
 * API key, made at isthereanydeal.com/apps/my/; without one the app shows what CheapShark knows.
 */
object PriceHistoryApi {
    private const val BASE = "https://api.isthereanydeal.com"
    private const val YEARS = 3L

    fun load(key: String, steamAppId: String?, title: String): PriceLog? {
        val k = URLEncoder.encode(key.trim(), "UTF-8")
        val q = steamAppId?.let { "appid=$it" } ?: ("title=" + URLEncoder.encode(title, "UTF-8"))
        val game = JSONObject(Http.get("$BASE/games/lookup/v1?key=$k&$q"))
        if (!game.optBoolean("found")) return null
        val id = game.getJSONObject("game").getString("id")
        val since = URLEncoder.encode(OffsetDateTime.now(ZoneOffset.UTC).minusYears(YEARS).withNano(0).toString(), "UTF-8")
        val log = JSONArray(Http.get("$BASE/games/history/v2?key=$k&id=$id&country=US&since=$since"))
        return build((0 until log.length()).map { log.getJSONObject(it) })
    }

    /** Replays each shop's price changes, oldest first, keeping the cheapest price on offer. */
    private fun build(entries: List<JSONObject>): PriceLog? {
        data class Change(val at: Long, val shop: String, val price: Double, val regular: Double, val cut: Int)
        val changes = entries.mapNotNull { e ->
            val deal = e.optJSONObject("deal") ?: return@mapNotNull null
            val price = deal.optJSONObject("price")?.optDouble("amount") ?: return@mapNotNull null
            if (price.isNaN()) return@mapNotNull null
            Change(
                at = runCatching { OffsetDateTime.parse(e.getString("timestamp")).toInstant().toEpochMilli() }.getOrNull() ?: return@mapNotNull null,
                shop = e.optJSONObject("shop")?.optString("name").orEmpty(),
                price = price,
                regular = deal.optJSONObject("regular")?.optDouble("amount")?.takeIf { !it.isNaN() } ?: price,
                cut = deal.optInt("cut"),
            )
        }.sortedBy { it.at }
        if (changes.isEmpty()) return null
        val current = mutableMapOf<String, Change>()
        val best = mutableListOf<PricePoint>()
        var low: Change? = null
        var sales = 0
        var onSale = false
        for (c in changes) {
            current[c.shop] = c
            val min = current.values.minOf { it.price }
            if (best.lastOrNull()?.usd != min) best += PricePoint(c.at, min)
            if (low == null || c.price < low.price) low = c
            val sale = current.values.any { it.cut > 0 }
            if (sale && !onSale) sales++
            onSale = sale
        }
        // The usual price is the one most often seen at full price.
        val regular = changes.groupingBy { it.regular }.eachCount().maxByOrNull { it.value }?.key
        return PriceLog(best, regular, low?.let { PricePoint(it.at, it.price) }, low?.shop, sales)
    }
}
