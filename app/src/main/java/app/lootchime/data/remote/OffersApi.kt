package app.lootchime.data.remote

import app.lootchime.data.model.DealSort
import app.lootchime.data.model.DealStores
import app.lootchime.data.model.Offer
import app.lootchime.data.model.OfferKind
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Locale
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

object OffersApi {
    /** All free games: Epic (now + upcoming, exact dates) merged with GamerPower giveaways. */
    fun fetchFreeGames(): List<Offer> {
        val errors = mutableListOf<String>()
        val epic = runCatching { fetchEpicFree() }.onFailure { errors += "Epic: ${it.message}" }.getOrDefault(emptyList())
        val gp = runCatching { fetchGamerPower() }.onFailure { errors += "GamerPower: ${it.message}" }.getOrDefault(emptyList())
        if (epic.isEmpty() && gp.isEmpty() && errors.isNotEmpty()) throw RuntimeException(errors.joinToString("; "))

        // Epic's own feed has exact times, so drop GamerPower's duplicate of an Epic game.
        val epicTitles = epic.map { normalize(it.title) }.toSet()
        val merged = epic + gp.filterNot { o -> o.groups == setOf("Epic") && normalize(o.title) in epicTitles }
        return merged.sortedWith(compareBy<Offer> { it.upcoming }.thenBy { it.endMillis ?: Long.MAX_VALUE })
    }

    private fun normalize(t: String) = t.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun fetchEpicFree(): List<Offer> {
        val root = JSONObject(Http.get("https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions?locale=en-US&country=US"))
        val elements = root.getJSONObject("data").getJSONObject("Catalog")
            .getJSONObject("searchStore").getJSONArray("elements")
        val out = mutableListOf<Offer>()
        for (i in 0 until elements.length()) {
            val e = elements.getJSONObject(i)
            val promos = e.optJSONObject("promotions") ?: continue
            val free = freeWindow(promos.optJSONArray("promotionalOffers"))
                ?: freeWindow(promos.optJSONArray("upcomingPromotionalOffers"))
                ?: continue
            val title = e.getString("title")
            if (title.startsWith("Mystery Game", ignoreCase = true)) continue
            val slug = epicSlug(e) ?: continue
            val price = e.optJSONObject("price")?.optJSONObject("totalPrice")
                ?.optJSONObject("fmtPrice")?.optString("originalPrice")
            out += Offer(
                id = "epic:" + e.getString("id"),
                kind = OfferKind.FREE,
                title = title,
                platforms = listOf("Epic Games Store"),
                source = "Epic Games Store",
                url = "https://store.epicgames.com/en-US/p/$slug",
                imageUrl = epicImage(e),
                normalPrice = price?.takeIf { it.isNotBlank() && it != "0" },
                salePrice = "Free",
                savingsPercent = 100,
                startMillis = free.first,
                endMillis = free.second,
                description = e.optString("description").takeIf { it.isNotBlank() && it != title },
                portraitUrl = epicImage(e, listOf("OfferImageTall", "DieselStoreFrontTall"), anyFallback = false),
            )
        }
        return out
    }

    /** Returns (start, end) of a 100%-off promotion in the given promo groups, if any. */
    private fun freeWindow(groups: JSONArray?): Pair<Long, Long>? {
        if (groups == null) return null
        for (g in 0 until groups.length()) {
            val offers = groups.getJSONObject(g).optJSONArray("promotionalOffers") ?: continue
            for (o in 0 until offers.length()) {
                val offer = offers.getJSONObject(o)
                val pct = offer.optJSONObject("discountSetting")?.optInt("discountPercentage", -1)
                if (pct == 0) {
                    return Instant.parse(offer.getString("startDate")).toEpochMilli() to
                        Instant.parse(offer.getString("endDate")).toEpochMilli()
                }
            }
        }
        return null
    }

    private fun epicSlug(e: JSONObject): String? {
        e.optString("productSlug").takeIf { it.isNotBlank() && it != "null" }
            ?.let { return it.removeSuffix("/home") }
        for (key in listOf("offerMappings", "catalogNs")) {
            val arr = if (key == "catalogNs") e.optJSONObject("catalogNs")?.optJSONArray("mappings")
            else e.optJSONArray(key)
            if (arr != null && arr.length() > 0) {
                arr.getJSONObject(0).optString("pageSlug").takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return e.optString("urlSlug").takeIf { it.isNotBlank() }
    }

    private fun epicImage(
        e: JSONObject,
        prefs: List<String> = listOf("OfferImageWide", "DieselStoreFrontWide", "Thumbnail"),
        anyFallback: Boolean = true,
    ): String? {
        val imgs = e.optJSONArray("keyImages") ?: return null
        for (type in prefs) {
            for (i in 0 until imgs.length()) {
                val img = imgs.getJSONObject(i)
                if (img.optString("type") == type) return img.optString("url")
            }
        }
        return if (anyFallback && imgs.length() > 0) imgs.getJSONObject(0).optString("url") else null
    }

    /** Free in-game items and DLC from GamerPower, ending soonest first. */
    fun fetchLoot(): List<Offer> = fetchGamerPower("loot").sortedBy { it.endMillis ?: Long.MAX_VALUE }

    private fun fetchGamerPower(type: String = "game"): List<Offer> {
        val arr = JSONArray(Http.get("https://www.gamerpower.com/api/giveaways?type=$type"))
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return (0 until arr.length()).map { arr.getJSONObject(it) }
            .filter { it.optString("status") == "Active" }
            .map { g ->
                val end = g.optString("end_date").let { s ->
                    if (s.isBlank() || s == "N/A") null else runCatching { fmt.parse(s)?.time }.getOrNull()
                }
                val title = g.getString("title").replace(Regex("\\s*Giveaway$"), "")
                val platforms = g.optString("platforms").split(",").map { it.trim() }.filter { it.isNotBlank() }
                Offer(
                    id = "gp:" + g.getInt("id"),
                    kind = OfferKind.FREE,
                    title = title,
                    platforms = platforms,
                    source = "GamerPower",
                    url = giveawayUrl(g, title, platforms),
                    imageUrl = g.optString("image").ifBlank { g.optString("thumbnail") }.takeIf { it.isNotBlank() },
                    fallbackImageUrl = g.optString("thumbnail").takeIf { it.isNotBlank() },
                    normalPrice = g.optString("worth").takeIf { it.isNotBlank() && it != "N/A" },
                    salePrice = "Free",
                    savingsPercent = 100,
                    startMillis = null,
                    endMillis = end,
                    description = g.optString("description").takeIf { it.isNotBlank() },
                    instructions = g.optString("instructions").takeIf { it.isNotBlank() },
                    category = g.optString("type").takeIf { it.isNotBlank() },
                )
            }
    }

    /**
     * GamerPower sometimes returns a broken placeholder link ("…/open/n-a").
     * Fall back to a store search for the game instead.
     */
    private fun giveawayUrl(g: JSONObject, title: String, platforms: List<String>): String {
        fun ok(u: String) = u.isNotBlank() && !u.trimEnd('/').endsWith("/n-a")
        g.optString("open_giveaway_url").takeIf(::ok)?.let { return it }
        g.optString("gamerpower_url").takeIf(::ok)?.let { return it }
        val name = title.replace(Regex("\\s*\\([^)]*\\)\\s*$"), "")
        val q = URLEncoder.encode(name, "UTF-8")
        return if (platforms.any { it.contains("itch", ignoreCase = true) }) "https://itch.io/search?q=$q"
        else "https://www.google.com/search?q=" + URLEncoder.encode("$name free giveaway", "UTF-8")
    }

    /** Steam's wide 616x353 capsule; missing for some newer games, so callers keep a fallback. */
    private fun steamCapsule(appId: String) =
        "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$appId/capsule_616x353.jpg"

    /** PC deals from CheapShark. */
    fun fetchDeals(storeIds: Set<String>, minSavings: Int, search: String, sort: DealSort = DealSort.Best): List<Offer> {
        val params = buildList {
            add("pageSize=60")
            add("onSale=1")
            val by = if (search.isNotBlank() && sort == DealSort.Best) DealSort.Discount else sort
            add("sortBy=" + URLEncoder.encode(by.api, "UTF-8"))
            if (storeIds.isNotEmpty()) add("storeID=" + storeIds.joinToString(","))
            if (search.isNotBlank()) add("title=" + URLEncoder.encode(search.trim(), "UTF-8"))
        }.joinToString("&")
        val arr = JSONArray(Http.get("https://www.cheapshark.com/api/1.0/deals?$params"))
        return (0 until arr.length()).map { dealOffer(arr.getJSONObject(it)) }
            .filter { (it.savingsPercent ?: 0) >= minSavings }
            .distinctBy { it.title.lowercase() + it.source }
    }

    /** One CheapShark deal (or, with savings of 0, a full-price listing) as an offer. */
    internal fun dealOffer(d: JSONObject): Offer {
        val store = DealStores.NAMES[d.optString("storeID")] ?: "Other store"
        val steamId = d.optString("steamAppID").takeIf { it.isNotBlank() && it != "null" && it != "0" }
        val thumb = d.optString("thumb").takeIf { it.isNotBlank() }
        val savings = d.optString("savings").toDoubleOrNull()?.let { Math.round(it).toInt() } ?: 0
        return Offer(
            id = "deal:" + d.getString("dealID"),
            kind = OfferKind.DEAL,
            title = d.getString("title"),
            platforms = listOf(store),
            source = store,
            url = "https://www.cheapshark.com/redirect?dealID=" + d.getString("dealID"),
            imageUrl = steamId?.let { steamCapsule(it) } ?: thumb,
            fallbackImageUrl = thumb,
            normalPrice = ("$" + d.optString("normalPrice")).takeIf { savings > 0 },
            salePrice = d.optString("salePrice").let { if (it == "0.00") "Free" else "$$it" },
            savingsPercent = savings,
            startMillis = null,
            endMillis = null,
            steamAppId = steamId,
            storeId = d.optString("storeID").ifBlank { null },
            cheapSharkGameId = d.optString("gameID").takeIf { it.isNotBlank() },
            steamRatingText = d.optString("steamRatingText").takeIf { it.isNotBlank() && it != "null" },
            steamRatingPercent = d.optString("steamRatingPercent").toIntOrNull()?.takeIf { it > 0 },
            steamRatingCount = d.optString("steamRatingCount").toIntOrNull()?.takeIf { it > 0 },
            metacriticScore = d.optString("metacriticScore").toIntOrNull()?.takeIf { it > 0 },
        )
    }
}
