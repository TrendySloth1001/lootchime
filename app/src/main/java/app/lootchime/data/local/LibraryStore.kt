package app.lootchime.data.local

import android.content.Context
import app.lootchime.data.model.ClaimedGame
import app.lootchime.data.model.PricePoint
import app.lootchime.data.model.WatchedGame
import org.json.JSONArray
import org.json.JSONObject

/** The user's claimed games and price watches, as JSON in SharedPreferences. */
class LibraryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("library", Context.MODE_PRIVATE)

    // Claimed games

    fun claimed(): List<ClaimedGame> = read("claimed") { o ->
        ClaimedGame(
            offerId = o.getString("id"),
            title = o.getString("title"),
            imageUrl = o.str("image"),
            platform = o.optString("platform"),
            worthUsd = o.num("worth"),
            claimedAt = o.getLong("at"),
            url = o.optString("url"),
        )
    }.sortedByDescending { it.claimedAt }

    fun claimedIds(): Set<String> = claimed().map { it.offerId }.toSet()

    fun addClaimed(g: ClaimedGame) = saveClaimed(claimed().filterNot { it.offerId == g.offerId } + g)

    fun removeClaimed(offerId: String) = saveClaimed(claimed().filterNot { it.offerId == offerId })

    private fun saveClaimed(list: List<ClaimedGame>) = write("claimed", list) {
        JSONObject()
            .put("id", it.offerId).put("title", it.title).put("image", it.imageUrl)
            .put("platform", it.platform).put("worth", it.worthUsd).put("at", it.claimedAt).put("url", it.url)
    }

    // Price watches

    fun watched(): List<WatchedGame> = read("watched") { o ->
        WatchedGame(
            gameId = o.getString("id"),
            title = o.getString("title"),
            imageUrl = o.str("image"),
            steamAppId = o.str("steam"),
            targetUsd = o.num("target"),
            addedAt = o.getLong("at"),
            fromWishlist = o.optBoolean("wishlist"),
            currentUsd = o.num("current"),
            retailUsd = o.num("retail"),
            currentStoreId = o.str("store"),
            currentDealId = o.str("deal"),
            lowestEverUsd = o.num("lowest"),
            notifiedUsd = o.num("notified"),
            // "time:price,time:price"
            history = o.str("history")?.split(",")?.mapNotNull { p ->
                val (t, v) = p.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
                val at = t.toLongOrNull() ?: return@mapNotNull null
                v.toDoubleOrNull()?.let { PricePoint(at, it) }
            }.orEmpty(),
        )
    }

    fun watch(g: WatchedGame) = saveWatched(watched().filterNot { it.gameId == g.gameId } + g)

    /** Adds games that aren't watched yet; keeps existing watches (and their targets) as they are. */
    fun watchAll(games: List<WatchedGame>) {
        val current = watched()
        val have = current.map { it.gameId }.toSet()
        saveWatched(current + games.filter { it.gameId !in have }.distinctBy { it.gameId })
    }

    fun unwatch(gameId: String) = saveWatched(watched().filterNot { it.gameId == gameId })

    fun saveWatched(list: List<WatchedGame>) = write("watched", list) {
        JSONObject()
            .put("id", it.gameId).put("title", it.title).put("image", it.imageUrl).put("steam", it.steamAppId)
            .put("target", it.targetUsd).put("at", it.addedAt).put("wishlist", it.fromWishlist)
            .put("current", it.currentUsd).put("retail", it.retailUsd).put("store", it.currentStoreId)
            .put("deal", it.currentDealId).put("lowest", it.lowestEverUsd).put("notified", it.notifiedUsd)
            .put("history", it.history.joinToString(",") { p -> "${p.at}:${p.usd}" })
    }

    // Helpers

    private fun <T> read(key: String, map: (JSONObject) -> T): List<T> {
        val arr = JSONArray(prefs.getString(key, "[]") ?: "[]")
        return (0 until arr.length()).mapNotNull { runCatching { map(arr.getJSONObject(it)) }.getOrNull() }
    }

    private fun <T> write(key: String, list: List<T>, map: (T) -> JSONObject) {
        val arr = JSONArray()
        list.forEach { arr.put(map(it)) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}

internal fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

internal fun JSONObject.num(key: String): Double? = if (isNull(key) || !has(key)) null else optDouble(key).takeIf { !it.isNaN() }
