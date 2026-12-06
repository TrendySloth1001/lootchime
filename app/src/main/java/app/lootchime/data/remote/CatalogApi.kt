package app.lootchime.data.remote

import android.text.Html
import app.lootchime.data.model.CatalogQuery
import app.lootchime.data.model.CatalogSource
import app.lootchime.data.model.Offer
import app.lootchime.data.model.OfferKind
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

/**
 * Whole store catalogues, not only deals: Steam's store search, GOG's catalogue and, for Epic,
 * CheapShark's listings of the Epic Games Store. None needs a key.
 */
object CatalogApi {
    data class Page(val offers: List<Offer>, val total: Int)

    const val STEAM_PAGE = 25
    const val GOG_PAGE = 24
    const val EPIC_PAGE = 60

    fun search(q: CatalogQuery, page: Int): Page = when (q.source) {
        CatalogSource.Steam -> steam(q, page)
        CatalogSource.Epic -> epic(q, page)
        CatalogSource.Gog -> gog(q, page)
        CatalogSource.PlayStation -> Page(emptyList(), 0)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // Steam

    /**
     * The Steam region that prices games in [currency], so they're Steam's real prices there rather
     * than a conversion. Currencies Steam doesn't sell in fall back to US dollars, which the app
     * converts.
     */
    fun steamRegion(currency: String): String = STEAM_REGIONS[currency] ?: "us"

    private val STEAM_REGIONS = mapOf(
        "USD" to "us", "GBP" to "gb", "EUR" to "de", "CHF" to "ch", "PLN" to "pl", "BRL" to "br",
        "JPY" to "jp", "NOK" to "no", "IDR" to "id", "MYR" to "my", "PHP" to "ph", "SGD" to "sg",
        "THB" to "th", "VND" to "vn", "KRW" to "kr", "UAH" to "ua", "MXN" to "mx", "CAD" to "ca",
        "AUD" to "au", "NZD" to "nz", "CNY" to "cn", "INR" to "in", "CLP" to "cl", "PEN" to "pe",
        "COP" to "co", "ZAR" to "za", "HKD" to "hk", "TWD" to "tw", "SAR" to "sa", "AED" to "ae",
        "ILS" to "il", "KZT" to "kz", "KWD" to "kw", "QAR" to "qa", "CRC" to "cr", "UYU" to "uy",
    )

    private fun steam(q: CatalogQuery, page: Int): Page {
        val params = buildList {
            add("start=${page * STEAM_PAGE}")
            add("count=$STEAM_PAGE")
            add("infinite=1")
            add("category1=998") // games only, no soundtracks or DLC
            add("cc=" + steamRegion(q.currency))
            add("l=english")
            if (q.term.isNotBlank()) add("term=" + enc(q.term.trim()))
            q.company?.let { add("publisher=" + enc(it)) }
            q.genre?.let { add("tags=${it.steamTag}") }
            if (q.onSale) add("specials=1")
            if (q.freeOnly) add("maxprice=free")
            q.sort.steam?.let { add("sort_by=$it") }
            // Steam takes one filter: upcoming games win over the top-sellers order.
            if (q.comingSoon) add("filter=comingsoon") else q.sort.steamFilter?.let { add("filter=$it") }
        }.joinToString("&")
        val root = JSONObject(Http.get("https://store.steampowered.com/search/results/?$params"))
        val html = root.optString("results_html")
        val rows = html.split("<a href=\"https://store.steampowered.com/").drop(1)
        return Page(rows.mapNotNull { steamRow(it, q.comingSoon) }, root.optInt("total_count"))
    }

    private fun find(row: String, regex: String) = Regex(regex, RegexOption.DOT_MATCHES_ALL).find(row)?.groupValues?.get(1)?.trim()

    private fun text(s: String?) = s?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString().trim() }?.takeIf { it.isNotBlank() }

    /** "₹524.00" → "₹524", like the app's own converted prices; "£4.99" and "59,99€" stay as they are. */
    private fun wholePrice(p: String?): String? = p?.replace(Regex("[.,]00(?=\\D*$)"), "")

    private fun steamRow(row: String, upcoming: Boolean): Offer? {
        // Bundles and packages have no single app id.
        val appId = find(row, "data-ds-appid=\"(\\d+)\"") ?: return null
        val title = text(find(row, "<span class=\"title\">(.*?)</span>")) ?: return null
        val final = wholePrice(text(find(row, "class=\"discount_final_price[^\"]*\">(.*?)</div>")))
        val original = wholePrice(text(find(row, "class=\"discount_original_price\">(.*?)</div>")))
        val pct = find(row, "data-discount=\"(\\d+)\"")?.toIntOrNull() ?: 0
        val review = find(row, "data-tooltip-html=\"([^\"]*)\"")?.let { text(it.replace("&lt;br&gt;", "<br>")) }
        val os = buildList {
            if (row.contains("platform_img win")) add("Windows")
            if (row.contains("platform_img mac")) add("macOS")
            if (row.contains("platform_img linux")) add("Linux")
        }
        val released = text(find(row, "search_released[^>]*>(.*?)</div>"))
        // Free games always say "Free"; no price at all means not priced yet in this region
        // (often an unreleased game): show when it comes out instead.
        val free = final?.startsWith("Free", ignoreCase = true) == true
        return Offer(
            id = "steam:$appId",
            kind = OfferKind.STORE,
            title = title,
            platforms = listOf("Steam") + os,
            source = "Steam",
            url = "https://store.steampowered.com/app/$appId/",
            imageUrl = "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$appId/capsule_616x353.jpg",
            fallbackImageUrl = find(row, "<div class=\"search_capsule\"><img src=\"([^\"]+)\""),
            normalPrice = original,
            salePrice = if (free) "Free" else final ?: released ?: "Coming soon",
            savingsPercent = pct,
            startMillis = null,
            endMillis = null,
            steamAppId = appId,
            // "Very Positive\n81% of the 1,234 user reviews…"
            steamRatingText = review?.lineSequence()?.firstOrNull(),
            steamRatingPercent = review?.let { Regex("(\\d+)%").find(it)?.groupValues?.get(1)?.toIntOrNull() },
            steamRatingCount = review?.let { Regex("of the ([\\d,]+)").find(it)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull() },
            description = released?.let {
                when {
                    !upcoming -> "Released $it"
                    it.startsWith("coming", ignoreCase = true) -> it
                    else -> "Coming $it"
                }
            },
        )
    }

    // Epic, through CheapShark (Epic's own store API is behind a bot check)

    private fun epic(q: CatalogQuery, page: Int): Page {
        val params = buildList {
            add("storeID=$EPIC_STORE")
            add("pageSize=$EPIC_PAGE")
            add("pageNumber=$page")
            add("sortBy=" + enc(q.sort.cheapShark))
            if (q.sort.cheapSharkDesc) add("desc=1")
            if (q.term.isNotBlank()) add("title=" + enc(q.term.trim()))
            if (q.onSale) add("onSale=1")
            if (q.freeOnly) add("upperPrice=0")
        }.joinToString("&")
        val (body, headers) = Http.getWithHeaders("https://www.cheapshark.com/api/1.0/deals?$params")
        val arr = JSONArray(body)
        val offers = (0 until arr.length()).map { OffersApi.dealOffer(arr.getJSONObject(it)) }
        // CheapShark gives a page count, not a game count.
        val pages = headers["x-total-page-count"]?.toIntOrNull() ?: (page + 1)
        val total = if (pages <= page + 1) page * EPIC_PAGE + offers.size else pages * EPIC_PAGE
        return Page(offers, total)
    }

    private const val EPIC_STORE = "25"

    // GOG

    /** GOG's filter wants a slug: "CD PROJEKT RED" → "cd-projekt-red". */
    private fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private fun gog(q: CatalogQuery, page: Int): Page {
        val params = buildList {
            add("limit=$GOG_PAGE")
            add("page=${page + 1}")
            add("productType=in:game,pack")
            add("countryCode=US")
            add("currencyCode=USD")
            add("order=" + q.sort.gog)
            if (q.term.isNotBlank()) add("query=like:" + enc(q.term.trim()))
            q.company?.let { add("publishers=in:" + slug(it)) }
            q.genre?.let { add("genres=in:" + it.gog) }
            if (q.onSale) add("discounted=eq:true")
            if (q.freeOnly) add("price=between:0,0")
            if (q.comingSoon) add("releaseStatuses=in:upcoming")
        }.joinToString("&")
        val root = JSONObject(Http.get("https://catalog.gog.com/v1/catalog?$params"))
        val arr = root.getJSONArray("products")
        val offers = (0 until arr.length()).map { arr.getJSONObject(it) }.map { p ->
            val price = p.optJSONObject("price")
            val final = price?.optString("final")?.takeIf { it.isNotBlank() && it != "null" }
            val base = price?.optString("base")?.takeIf { it.isNotBlank() && it != "null" }
            val pct = price?.optString("discount")?.takeIf { it != "null" }
                ?.let { Regex("(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 0
            val os = p.optJSONArray("operatingSystems")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
                .map { when (it) { "windows" -> "Windows"; "osx" -> "macOS"; else -> it.replaceFirstChar(Char::uppercase) } }
            val free = p.optBoolean("isFree") || final == "$0.00"
            Offer(
                id = "gog:" + p.optString("id", p.optString("slug")),
                kind = OfferKind.STORE,
                title = p.getString("title"),
                platforms = listOf("GOG") + os,
                source = "GOG",
                url = p.optString("storeLink").ifBlank { "https://www.gog.com/en/game/" + p.optString("slug") },
                imageUrl = p.optString("coverHorizontal").takeIf { it.isNotBlank() },
                normalPrice = base?.takeIf { pct > 0 },
                salePrice = if (free) "Free" else final ?: gogDate(p.optString("releaseDate")) ?: "Coming soon",
                savingsPercent = pct,
                startMillis = null,
                endMillis = null,
                description = gogDate(p.optString("releaseDate"))?.let { if (q.comingSoon) "Coming $it" else "Released $it" },
            )
        }
        return Page(offers, root.optInt("productCount"))
    }

    /** GOG writes dates as "2027.03.10"; show them like Steam does, "Mar 10, 2027". */
    private fun gogDate(s: String?): String? = runCatching {
        val d = java.time.LocalDate.parse(s!!.take(10), java.time.format.DateTimeFormatter.ofPattern("yyyy.MM.dd"))
        d.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.ENGLISH))
    }.getOrNull()
}
