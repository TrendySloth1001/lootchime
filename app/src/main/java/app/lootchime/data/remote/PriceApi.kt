package app.lootchime.data.remote

import app.lootchime.data.model.WatchedGame
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

/** Price watching (CheapShark), Steam wishlists and exchange rates. */
object PriceApi {

    /** Fills in today's best price and the lowest ever for each watched game. */
    fun refresh(games: List<WatchedGame>): List<WatchedGame> {
        val byId = mutableMapOf<String, JSONObject>()
        games.map { it.gameId }.distinct().chunked(25).forEach { chunk ->
            val root = JSONObject(Http.get("https://www.cheapshark.com/api/1.0/games?ids=" + chunk.joinToString(",")))
            root.keys().forEach { id -> root.optJSONObject(id)?.let { byId[id] = it } }
        }
        return games.map { g ->
            val j = byId[g.gameId] ?: return@map g
            val deals = j.optJSONArray("deals")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
            val best = deals.minByOrNull { it.optString("price").toDoubleOrNull() ?: Double.MAX_VALUE }
            g.copy(
                currentUsd = best?.optString("price")?.toDoubleOrNull() ?: g.currentUsd,
                retailUsd = best?.optString("retailPrice")?.toDoubleOrNull() ?: g.retailUsd,
                currentStoreId = best?.optString("storeID") ?: g.currentStoreId,
                currentDealId = best?.optString("dealID") ?: g.currentDealId,
                lowestEverUsd = j.optJSONObject("cheapestPriceEver")?.optString("price")?.toDoubleOrNull() ?: g.lowestEverUsd,
            )
        }
    }

    /** The CheapShark game for a Steam app, or null if no PC store CheapShark tracks sells it. */
    fun gameForSteamApp(appId: String): WatchedGame? {
        val arr = JSONArray(Http.get("https://www.cheapshark.com/api/1.0/games?steamAppID=$appId"))
        val g = arr.optJSONObject(0) ?: return null
        return WatchedGame(
            gameId = g.getString("gameID"),
            title = g.optString("external"),
            imageUrl = g.optString("thumb").takeIf { it.isNotBlank() },
            steamAppId = appId,
            targetUsd = null,
            addedAt = System.currentTimeMillis(),
            fromWishlist = true,
            currentUsd = g.optString("cheapest").toDoubleOrNull(),
        )
    }

    /**
     * Turns what the user typed into a SteamID64. Accepts the 17-digit id, a profile link
     * (…/profiles/7656… or …/id/name) or just the custom profile name.
     */
    fun resolveSteamId(input: String): String {
        val s = input.trim().trimEnd('/')
        Regex("(\\d{17})").find(s)?.let { return it.value }
        val name = Regex("/id/([^/?#]+)").find(s)?.groupValues?.get(1) ?: s.substringAfterLast('/')
        require(name.isNotBlank()) { "Enter your Steam profile link or name" }
        val xml = Http.get("https://steamcommunity.com/id/" + URLEncoder.encode(name, "UTF-8") + "/?xml=1")
        return Regex("<steamID64>(\\d{17})</steamID64>").find(xml)?.groupValues?.get(1)
            ?: throw IllegalArgumentException("Couldn't find a Steam profile called \"$name\"")
    }

    /** App ids on a public Steam wishlist, the user's ranked ones first. */
    fun wishlist(steamId: String): List<String> {
        val root = JSONObject(Http.get("https://api.steampowered.com/IWishlistService/GetWishlist/v1/?steamid=$steamId"))
        val items = root.optJSONObject("response")?.optJSONArray("items")
            ?: throw IllegalStateException("This wishlist is empty or private. Set Steam's Game details privacy to Public and try again.")
        return (0 until items.length()).map { items.getJSONObject(it) }
            .sortedWith(compareBy<JSONObject> { it.optInt("priority").let { p -> if (p == 0) Int.MAX_VALUE else p } }
                .thenByDescending { it.optLong("date_added") })
            .map { it.getInt("appid").toString() }
    }

    /** How many of each currency one US dollar buys (open.er-api.com, updated daily). */
    fun usdRates(): Map<String, Double> {
        val rates = JSONObject(Http.get("https://open.er-api.com/v6/latest/USD")).getJSONObject("rates")
        return rates.keys().asSequence().associateWith { rates.getDouble(it) }
    }
}
