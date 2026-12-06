package app.lootchime.data.remote

import android.text.Html
import app.lootchime.data.model.DeckStatus
import app.lootchime.data.model.GameExtras
import app.lootchime.data.model.NewsItem
import app.lootchime.data.model.Review
import app.lootchime.data.model.ReviewComment
import app.lootchime.data.model.SimilarGame
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject

/**
 * Public, keyless extras for a Steam game: reviews (Valve's IUserReviewsService, which replaced the
 * old store endpoint in October 2026), players online now, news, Steam Deck and ProtonDB ratings,
 * and Steam's "more like this". Each part is fetched on its own and may fail on its own.
 */
object SteamExtrasApi {
    suspend fun load(appId: String): GameExtras = coroutineScope {
        val reviews = async { runCatching { reviews(appId) }.getOrNull() }
        val players = async { runCatching { playersNow(appId) }.getOrNull() }
        val news = async { runCatching { news(appId) }.getOrDefault(emptyList()) }
        val deck = async { runCatching { deck(appId) }.getOrNull() }
        val similar = async { runCatching { similar(appId) }.getOrDefault(emptyList()) }
        val r = reviews.await()
        GameExtras(
            reviews = r?.list.orEmpty(),
            positive = r?.positive,
            negative = r?.negative,
            reviewSummary = r?.summary,
            playersNow = players.await(),
            news = news.await(),
            deck = deck.await(),
            similar = similar.await(),
        )
    }

    private class Reviews(val list: List<Review>, val positive: Int?, val negative: Int?, val summary: String?)

    /** The most helpful reviews (filter 3), skipping one-liners when there are enough longer ones. */
    private suspend fun reviews(appId: String): Reviews {
        val root = JSONObject(
            Http.get("https://api.steampowered.com/IUserReviewsService/GetAppReviews/v1/?appid=$appId&num_per_page=40&filter=3&language=english")
        ).getJSONObject("response")
        val summary = root.optJSONObject("query_summary")
        val arr = root.optJSONArray("reviews")
        val all = (0 until (arr?.length() ?: 0)).map { arr!!.getJSONObject(it) }.map { r ->
            val author = r.optJSONObject("author")
            val steamId = author?.optString("steamid")?.takeIf { it.isNotBlank() }
            Review(
                text = r.optString("review").replace(Regex("\\[/?[a-z0-9*]+(=[^]]*)?]"), "").trim(), // BBCode tags
                recommended = r.optBoolean("voted_up"),
                helpfulVotes = r.optInt("votes_up"),
                hoursPlayed = (author?.optInt("playtime_forever") ?: 0) / 60,
                postedAt = r.optLong("timestamp_created") * 1000,
                freeCopy = r.optBoolean("received_for_free"),
                earlyAccess = r.optBoolean("written_during_early_access"),
                funnyVotes = r.optInt("votes_funny"),
                comments = r.optInt("comment_count"),
                hoursAtReview = (author?.optInt("playtime_at_review") ?: 0) / 60,
                authorReviews = author?.optInt("num_reviews") ?: 0,
                boughtOnSteam = r.optBoolean("steam_purchase"),
                onSteamDeck = r.optBoolean("primarily_steam_deck"),
                url = steamId?.let { "https://steamcommunity.com/profiles/$it/recommended/$appId/" },
                steamId = steamId,
                appId = appId,
            ) to steamId
        }.filter { it.first.text.isNotBlank() && !textArt(it.first.text) }
        val meaty = all.filter { it.first.text.length >= 60 }
        val picked = (if (meaty.size >= 5) meaty else all).take(20)
        // Names and avatars come from each author's public profile; a failed lookup keeps the review.
        val list = coroutineScope {
            picked.map { (review, steamId) ->
                async(Dispatchers.IO) {
                    val who = steamId?.let { runCatching { profile(it) }.getOrNull() }
                    review.copy(authorName = who?.first, authorAvatar = who?.second)
                }
            }.awaitAll()
        }
        return Reviews(
            list = list,
            positive = summary?.optInt("total_positive"),
            negative = summary?.optInt("total_negative"),
            summary = summary?.optString("review_score_desc")?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * Pictures drawn with characters (braille dots, box lines, block shades, rows of symbols) are
     * popular in Steam reviews but turn into noise on a phone.
     */
    private fun textArt(text: String): Boolean {
        val chars = text.filterNot { it.isWhitespace() }
        if (chars.isEmpty()) return false
        val drawing = chars.count { it.code in 0x2500..0x259F || it.code in 0x2800..0x28FF || it.code in 0x25A0..0x25FF }
        val symbols = chars.count { !it.isLetterOrDigit() }
        return drawing >= 12 || drawing > chars.length * 0.05 || (chars.length > 40 && symbols > chars.length * 0.45)
    }

    /**
     * The newest comments under a review, from the public comment feed Steam Community's own review
     * page loads (no sign-in needed). Comments in text art are left out.
     */
    fun comments(steamId: String, appId: String, count: Int = 10): List<ReviewComment> {
        val root = JSONObject(
            Http.post(
                "https://steamcommunity.com/comment/Recommendation/render/$steamId/$appId/",
                "start=0&count=$count&feature2=-1",
            )
        )
        if (!root.optBoolean("success")) return emptyList()
        val html = root.optString("comments_html")
        return Regex("class=\"commentthread_comment [\\s\\S]*?(?=class=\"commentthread_comment |\\z)").findAll(html).mapNotNull { m ->
            val b = m.value
            val author = Regex("commentthread_author_link\"[^>]*>\\s*<bdi>([\\s\\S]*?)</bdi>").find(b)?.groupValues?.get(1)
                ?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString().trim() } ?: return@mapNotNull null
            val raw = Regex("class=\"commentthread_comment_text\"[^>]*>([\\s\\S]*?)</div>").find(b)?.groupValues?.get(1) ?: return@mapNotNull null
            val text = Html.fromHtml(raw.replace(Regex("<br\\s*/?>"), "\n"), Html.FROM_HTML_MODE_LEGACY).toString()
                .replace("\uFFFC", "").replace(Regex("[ \\t]+"), " ").replace(Regex("\n{3,}"), "\n\n").trim()
            if (text.isBlank() || textArt(text)) return@mapNotNull null
            ReviewComment(
                author = author,
                // The first picture may be an avatar frame; the avatar itself is on Steam's avatar host.
                avatar = Regex("<img src=\"(https://avatars[^\"]+)\"").find(b)?.groupValues?.get(1),
                text = text,
                postedAt = (Regex("data-timestamp=\"(\\d+)\"").find(b)?.groupValues?.get(1)?.toLongOrNull() ?: 0) * 1000,
            )
        }.toList()
    }

    /** A Steam user's public name and medium avatar, from their profile's XML feed (no key needed). */
    private fun profile(steamId: String): Pair<String?, String?> {
        val xml = Http.get("https://steamcommunity.com/profiles/$steamId/?xml=1")
        fun tag(name: String) = Regex("<$name><!\\[CDATA\\[(.*?)]]></$name>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
        return tag("steamID") to tag("avatarMedium")
    }

    private fun playersNow(appId: String): Int? =
        JSONObject(Http.get("https://api.steampowered.com/ISteamUserStats/GetNumberOfCurrentPlayers/v1/?appid=$appId"))
            .optJSONObject("response")?.takeIf { it.optInt("result") == 1 }?.optInt("player_count")

    /** Recent news, the developer's own announcements first. */
    private fun news(appId: String): List<NewsItem> {
        val arr = JSONObject(Http.get("https://api.steampowered.com/ISteamNews/GetNewsForApp/v2/?appid=$appId&count=30&maxlength=0&format=json"))
            .getJSONObject("appnews").getJSONArray("newsitems")
        return (0 until arr.length()).map { arr.getJSONObject(it) }.map { n ->
            val raw = n.optString("contents")
            // A picture from the post: Steam's own image tag, an HTML <img>, or a BBCode [img].
            val image = Regex("\\{STEAM_CLAN_(?:LOC_)?IMAGE\\}/([^\\s\"\\[\\]]+\\.(?:png|jpe?g|gif|webp))").find(raw)?.groupValues?.get(1)
                ?.let { "https://clan.akamai.steamstatic.com/images/$it" }
                ?: Regex("<img[^>]+src=\"(https://[^\"]+)\"").find(raw)?.groupValues?.get(1)
                ?: Regex("\\[img(?:\\s+src=\")?\\]?(https://[^\\]\"\\[]+)").find(raw)?.groupValues?.get(1)
            // Steam's own short summary glues lines together, so the full text is fetched and tidied
            // here: "\\[ MAPS ]" headings, [p] paragraphs and [*] bullets become spacing and "•".
            val bb = raw
                .replace(Regex("\\\\\\[\\s*([^\\]\\\\]+?)\\s*\\\\?]"), " $1: ")
                .replace(Regex("\\[\\*]"), " • ")
                .replace(Regex("\\[/?(p|h\\d|list|olist|br|hr|quote|table|tr|td)[^]]*]"), " ")
                .replace(Regex("\\{STEAM_CLAN_(?:LOC_)?IMAGE\\}/\\S+"), "")
                .replace(Regex("\\[/?[a-z0-9*]+(?:[= ][^]]*)?]"), "")
            val text = Html.fromHtml(bb, Html.FROM_HTML_MODE_LEGACY).toString()
                .replace("\uFFFC", "") // where an <img> was
                .replace(Regex("https?://\\S+"), "")
                .replace(Regex("\\s+"), " ")
                .replace(Regex("^[\\s•:]+"), "")
                .trim()
            val words = text.split(' ').count { it.isNotBlank() }
            val short = text.let { if (it.length > 400) it.take(400).substringBeforeLast(' ') + "…" else it }
            NewsItem(
                title = n.optString("title").trim(),
                summary = short,
                url = n.optString("url"),
                image = image,
                postedAt = n.optLong("date") * 1000,
                official = n.optString("feedname") == "steam_community_announcements",
                source = n.optString("feedlabel"),
                author = n.optString("author").trim().takeIf { it.isNotBlank() },
                patchNotes = n.optJSONArray("tags")?.let { t -> (0 until t.length()).any { t.optString(it) == "patchnotes" } } == true,
                readMinutes = (words / 220).coerceAtLeast(1),
            )
        }.filter { it.title.isNotBlank() && latinScript(it.title) }.sortedByDescending { it.official }.take(8).sortedByDescending { it.postedAt }
    }

    /** Third-party feeds come in any language; keep headlines written mostly in Latin letters. */
    private fun latinScript(s: String): Boolean {
        val letters = s.filter { it.isLetter() }
        return letters.isEmpty() || letters.count { it.code < 0x250 } >= letters.length * 0.7
    }

    private fun deck(appId: String): DeckStatus? {
        val verdict = runCatching {
            val cat = JSONObject(Http.get("https://store.steampowered.com/saleaction/ajaxgetdeckappcompatibilityreport?nAppID=$appId&l=english"))
                .optJSONObject("results")?.optInt("resolved_category") ?: 0
            when (cat) {
                3 -> DeckStatus.Verdict.Verified
                2 -> DeckStatus.Verdict.Playable
                1 -> DeckStatus.Verdict.Unsupported
                else -> null
            }
        }.getOrNull()
        val tier = runCatching {
            JSONObject(Http.get("https://www.protondb.com/api/v1/reports/summaries/$appId.json")).optString("tier").takeIf { it.isNotBlank() }
        }.getOrNull()
        return if (verdict == null && tier == null) null else DeckStatus(verdict, tier)
    }

    /** Steam's "more like this" page: games sharing this one's most-used tags. */
    private fun similar(appId: String): List<SimilarGame> {
        val html = Http.get("https://store.steampowered.com/recommended/morelike/app/$appId/")
        return Regex("class=\"similar_grid_capsule\"[^>]*data-ds-appid=\"(\\d+)\"[\\s\\S]*?<img src=\"([^\"]+)\"")
            .findAll(html)
            .map { SimilarGame(it.groupValues[1], it.groupValues[2]) }
            .filter { it.appId != appId }
            .distinctBy { it.appId }
            .take(12)
            .toList()
    }

}
