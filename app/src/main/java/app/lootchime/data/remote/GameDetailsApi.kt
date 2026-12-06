package app.lootchime.data.remote

import app.lootchime.data.model.DealStores
import app.lootchime.data.model.GameDetails
import app.lootchime.data.model.Offer
import app.lootchime.data.model.Requirements
import app.lootchime.data.model.Screenshot
import app.lootchime.data.model.StorePrice
import app.lootchime.data.model.Video
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

object GameDetailsApi {
    /** The user's currency: Steam's price is fetched for the region that sells in it. */
    @Volatile var currency: String = "USD"


    /** Loads details for an offer. Never throws for missing pieces; only if nothing at all is reachable. */
    fun load(offer: Offer): GameDetails {
        val name = cleanTitle(offer.title)
        // Phone games aren't on Steam or PC stores; a title search would find the wrong game.
        if (offer.groups == setOf("Mobile")) return GameDetails(name = name)
        var steamAppId = offer.steamAppId
        var gameId = offer.cheapSharkGameId

        // 1. Work out which game this is on CheapShark / Steam.
        if (gameId == null) {
            runCatching { cheapSharkLookup(name) }.getOrNull()?.let { (gid, appId) ->
                gameId = gid
                if (steamAppId == null) steamAppId = appId
            }
        }
        if (steamAppId == null) steamAppId = runCatching { steamSearch(name) }.getOrNull()

        // 2. Steam store details.
        var details = runCatching { steamAppId?.let { steamDetails(it) } }.getOrNull()
            ?: GameDetails(name = name, steamAppId = steamAppId)

        // Key art for the page header.
        steamAppId?.let { id ->
            runCatching { steamHero(id) }.getOrNull()?.let { details = details.copy(heroImage = it) }
        }

        // 3. Ratings: prefer what the offer already carries, else ask CheapShark.
        details = details.copy(
            steamRatingText = offer.steamRatingText,
            steamRatingPercent = offer.steamRatingPercent,
            steamRatingCount = offer.steamRatingCount,
            metacriticScore = details.metacriticScore ?: offer.metacriticScore,
        )

        // 4. Prices across stores + lowest ever + (if needed) Steam rating.
        gameId?.let { gid ->
            runCatching { cheapSharkPrices(gid) }.getOrNull()?.let { (prices, lowest, cheapestDealId) ->
                details = details.copy(prices = prices, lowestEver = lowest?.first, lowestEverDate = lowest?.second)
                if (details.steamRatingText == null && cheapestDealId != null) {
                    runCatching { cheapSharkRating(cheapestDealId) }.getOrNull()?.let { r ->
                        details = details.copy(
                            steamRatingText = r.steamRatingText,
                            steamRatingPercent = r.steamRatingPercent,
                            steamRatingCount = r.steamRatingCount,
                            metacriticScore = details.metacriticScore ?: r.metacriticScore,
                        )
                    }
                }
            }
        }
        return details.copy(cheapSharkGameId = gameId)
    }

    /** "Ba Bị (itch.io)" → "Ba Bị"; "MAFIA HOTEL (Epic Games)" → "MAFIA HOTEL". */
    fun cleanTitle(title: String): String =
        title.replace(Regex("\\s*\\((?:[^)]*)\\)\\s*$"), "").replace(Regex("\\s*Giveaway$"), "").trim()

    private fun norm(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    /** Returns (CheapShark gameID, steamAppID?) for an exact title match. */
    private fun cheapSharkLookup(name: String): Pair<String, String?>? {
        val arr = JSONArray(Http.get("https://www.cheapshark.com/api/1.0/games?title=${enc(name)}&exact=1&limit=5"))
        for (i in 0 until arr.length()) {
            val g = arr.getJSONObject(i)
            if (norm(g.optString("external")) == norm(name)) {
                return g.getString("gameID") to g.optString("steamAppID").takeIf { it.isNotBlank() && it != "null" }
            }
        }
        return null
    }

    /** Finds a Steam app whose name matches exactly (avoids showing the wrong game). */
    private fun steamSearch(name: String): String? {
        val items = JSONObject(Http.get("https://store.steampowered.com/api/storesearch/?term=${enc(name)}&l=english&cc=US"))
            .optJSONArray("items") ?: return null
        for (i in 0 until items.length()) {
            val it = items.getJSONObject(i)
            if (norm(it.optString("name")) == norm(name)) return it.get("id").toString()
        }
        return null
    }

    private fun steamDetails(appId: String): GameDetails? {
        val root = JSONObject(Http.get("https://store.steampowered.com/api/appdetails?appids=$appId&cc=${CatalogApi.steamRegion(currency)}&l=english"))
            .optJSONObject(appId) ?: return null
        if (!root.optBoolean("success")) return null
        val d = root.getJSONObject("data")

        fun names(key: String, field: String? = null): List<String> {
            val arr = d.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull {
                if (field == null) arr.optString(it) else arr.optJSONObject(it)?.optString(field)
            }.filter { it.isNotBlank() }
        }

        val platforms = d.optJSONObject("platforms")
        val os = buildList {
            if (platforms?.optBoolean("windows") == true) add("Windows")
            if (platforms?.optBoolean("mac") == true) add("macOS")
            if (platforms?.optBoolean("linux") == true) add("Linux")
        }

        fun req(key: String, label: String): Requirements? {
            val r = d.optJSONObject(key) ?: return null
            val min = r.optString("minimum").takeIf { it.isNotBlank() }
            val rec = r.optString("recommended").takeIf { it.isNotBlank() }
            return if (min == null && rec == null) null else Requirements(label, min, rec)
        }

        val shots = d.optJSONArray("screenshots")?.let { arr ->
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .map { Screenshot(it.optString("path_thumbnail"), it.optString("path_full")) }
        }.orEmpty()

        val meta = d.optJSONObject("metacritic")
        val release = d.optJSONObject("release_date")

        return GameDetails(
            name = d.optString("name"),
            steamAppId = appId,
            headerImage = d.optString("header_image").takeIf { it.isNotBlank() },
            shortDescription = d.optString("short_description").takeIf { it.isNotBlank() },
            aboutHtml = d.optString("about_the_game").takeIf { it.isNotBlank() },
            developers = names("developers"),
            publishers = names("publishers"),
            releaseDate = release?.optString("date")?.takeIf { it.isNotBlank() },
            comingSoon = release?.optBoolean("coming_soon") == true,
            genres = names("genres", "description"),
            features = names("categories", "description"),
            operatingSystems = os,
            metacriticScore = meta?.optInt("score")?.takeIf { it > 0 },
            metacriticUrl = meta?.optString("url")?.takeIf { it.isNotBlank() },
            ageRating = ageRating(d),
            contentNotes = d.optJSONObject("content_descriptors")?.optString("notes")?.takeIf { it.isNotBlank() && it != "null" },
            screenshots = shots,
            videos = d.optJSONArray("movies")?.let { arr ->
                (0 until arr.length()).map { arr.getJSONObject(it) }.mapNotNull { m ->
                    val stream = m.optString("hls_h264").ifBlank { return@mapNotNull null }
                    Video(
                        name = m.optString("name").ifBlank { "Trailer" },
                        thumb = m.optString("thumbnail"),
                        stream = stream,
                        highlight = m.optBoolean("highlight"),
                    )
                }
            }.orEmpty(),
            requirements = listOfNotNull(
                req("pc_requirements", "Windows"),
                req("mac_requirements", "macOS"),
                req("linux_requirements", "Linux"),
            ),
            languagesHtml = d.optString("supported_languages").takeIf { it.isNotBlank() },
            controllerSupport = d.optString("controller_support").takeIf { it.isNotBlank() }
                ?.replaceFirstChar { it.uppercase() },
            achievements = d.optJSONObject("achievements")?.optInt("total")?.takeIf { it > 0 },
            website = d.optString("website").takeIf { it.isNotBlank() && it != "null" },
            steamPrice = if (d.optBoolean("is_free")) "Free to play"
            else d.optJSONObject("price_overview")?.optString("final_formatted"),
        )
    }

    /** URL of the app's library hero artwork (hi-res when available), or null if it has none. */
    private fun steamHero(appId: String): String? {
        val input = """{"ids":[{"appid":$appId}],"context":{"language":"english","country_code":"US"},"data_request":{"include_assets":true}}"""
        val item = JSONObject(Http.get("https://api.steampowered.com/IStoreBrowseService/GetItems/v1/?input_json=${enc(input)}"))
            .optJSONObject("response")?.optJSONArray("store_items")?.optJSONObject(0) ?: return null
        val assets = item.optJSONObject("assets") ?: return null
        val file = assets.optString("library_hero_2x").ifBlank { assets.optString("library_hero") }.ifBlank { return null }
        val format = assets.optString("asset_url_format").ifBlank { return null }
        return "https://shared.akamai.steamstatic.com/store_item_assets/" + format.replace("\${FILENAME}", file)
    }

    /** Picks the most widely recognised age rating Steam gives us. */
    private fun ageRating(d: JSONObject): String? {
        val ratings = d.optJSONObject("ratings")
        val order = listOf("pegi" to "PEGI", "esrb" to "ESRB", "usk" to "USK", "oflc" to "ACB", "cero" to "CERO")
        if (ratings != null) {
            for ((key, label) in order) {
                val r = ratings.optJSONObject(key)?.optString("rating")?.takeIf { it.isNotBlank() } ?: continue
                return "$label ${r.uppercase()}"
            }
        }
        val age = d.optString("required_age").toIntOrNull() ?: 0
        return if (age > 0) "$age+" else null
    }

    /** Returns (prices by store, lowest ever (price, date)?, cheapest deal id?). */
    private fun cheapSharkPrices(gameId: String): Triple<List<StorePrice>, Pair<String, Long>?, String?> {
        val g = JSONObject(Http.get("https://www.cheapshark.com/api/1.0/games?id=$gameId"))
        val deals = g.optJSONArray("deals") ?: JSONArray()
        val prices = (0 until deals.length()).map { deals.getJSONObject(it) }.map { d ->
            StorePrice(
                storeId = d.optString("storeID").ifBlank { null },
                store = DealStores.NAMES[d.optString("storeID")] ?: "Other store",
                price = d.optString("price").let { if (it == "0.00") "Free" else "$$it" },
                retail = "$" + d.optString("retailPrice"),
                savings = d.optString("savings").toDoubleOrNull()?.let { Math.round(it).toInt() } ?: 0,
                url = "https://www.cheapshark.com/redirect?dealID=" + d.optString("dealID"),
            )
        }.sortedBy { it.price.removePrefix("$").toDoubleOrNull() ?: 0.0 }
        val ever = g.optJSONObject("cheapestPriceEver")?.let {
            ("$" + it.optString("price")) to it.optLong("date") * 1000
        }
        val cheapestDeal = (0 until deals.length()).map { deals.getJSONObject(it) }
            .minByOrNull { it.optString("price").toDoubleOrNull() ?: Double.MAX_VALUE }
            ?.optString("dealID")
        return Triple(prices, ever, cheapestDeal)
    }

    private data class Rating(val steamRatingText: String?, val steamRatingPercent: Int?, val steamRatingCount: Int?, val metacriticScore: Int?)

    private fun cheapSharkRating(dealId: String): Rating? {
        // dealID from the API is already URL-encoded.
        val info = JSONObject(Http.get("https://www.cheapshark.com/api/1.0/deals?id=$dealId")).optJSONObject("gameInfo") ?: return null
        return Rating(
            info.optString("steamRatingText").takeIf { it.isNotBlank() && it != "null" },
            info.optString("steamRatingPercent").toIntOrNull()?.takeIf { it > 0 },
            info.optString("steamRatingCount").toIntOrNull()?.takeIf { it > 0 },
            info.optString("metacriticScore").toIntOrNull()?.takeIf { it > 0 },
        )
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
