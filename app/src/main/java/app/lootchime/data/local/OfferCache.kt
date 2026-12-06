package app.lootchime.data.local

import android.content.Context
import app.lootchime.data.model.Offer
import app.lootchime.data.model.OfferKind
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** The last lists fetched from the network, so the app opens instantly and works offline. */
class OfferCache(context: Context) {
    private val dir = File(context.applicationContext.filesDir, "offers").apply { mkdirs() }

    data class Entry(val offers: List<Offer>, val savedAt: Long)

    fun load(key: String): Entry? = runCatching {
        val root = JSONObject(File(dir, "$key.json").readText())
        val arr = root.getJSONArray("offers")
        Entry((0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }, root.getLong("at"))
    }.getOrNull()

    fun save(key: String, offers: List<Offer>) {
        runCatching {
            val arr = JSONArray().apply { offers.forEach { put(toJson(it)) } }
            File(dir, "$key.json").writeText(JSONObject().put("at", System.currentTimeMillis()).put("offers", arr).toString())
        }
    }

    private fun toJson(o: Offer) = JSONObject()
        .put("id", o.id).put("kind", o.kind.name).put("title", o.title)
        .put("platforms", JSONArray(o.platforms)).put("source", o.source).put("url", o.url)
        .put("image", o.imageUrl).put("fallback", o.fallbackImageUrl)
        .put("normal", o.normalPrice).put("sale", o.salePrice).put("savings", o.savingsPercent)
        .put("start", o.startMillis).put("end", o.endMillis)
        .put("description", o.description).put("instructions", o.instructions)
        .put("steam", o.steamAppId).put("game", o.cheapSharkGameId)
        .put("ratingText", o.steamRatingText).put("ratingPct", o.steamRatingPercent).put("ratingCount", o.steamRatingCount)
        .put("meta", o.metacriticScore).put("store", o.storeId).put("category", o.category).put("portrait", o.portraitUrl)

    private fun fromJson(j: JSONObject): Offer {
        fun int(k: String) = if (j.isNull(k) || !j.has(k)) null else j.optInt(k)
        fun long(k: String) = if (j.isNull(k) || !j.has(k)) null else j.optLong(k)
        val platforms = j.getJSONArray("platforms").let { a -> (0 until a.length()).map { a.getString(it) } }
        return Offer(
            id = j.getString("id"),
            kind = OfferKind.valueOf(j.getString("kind")),
            title = j.getString("title"),
            platforms = platforms,
            source = j.getString("source"),
            url = j.getString("url"),
            imageUrl = j.str("image"),
            fallbackImageUrl = j.str("fallback"),
            normalPrice = j.str("normal"),
            salePrice = j.str("sale"),
            savingsPercent = int("savings"),
            startMillis = long("start"),
            endMillis = long("end"),
            description = j.str("description"),
            instructions = j.str("instructions"),
            steamAppId = j.str("steam"),
            cheapSharkGameId = j.str("game"),
            steamRatingText = j.str("ratingText"),
            steamRatingPercent = int("ratingPct"),
            steamRatingCount = int("ratingCount"),
            metacriticScore = int("meta"),
            storeId = j.str("store"),
            category = j.str("category"),
            portraitUrl = j.str("portrait"),
        )
    }
}
