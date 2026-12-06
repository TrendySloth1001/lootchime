package app.lootchime.data.model

/** One public Steam review, with what Steam shows about the person who wrote it. */
data class Review(
    val text: String,
    val recommended: Boolean,
    val helpfulVotes: Int,
    val hoursPlayed: Int,
    val postedAt: Long,
    val freeCopy: Boolean,
    val earlyAccess: Boolean,
    val funnyVotes: Int = 0,
    val comments: Int = 0,
    /** Hours played when the review was written. */
    val hoursAtReview: Int = 0,
    /** How many reviews the author has written on Steam. */
    val authorReviews: Int = 0,
    val boughtOnSteam: Boolean = false,
    val onSteamDeck: Boolean = false,
    /** The author's public Steam name and avatar, when their profile could be read. */
    val authorName: String? = null,
    val authorAvatar: String? = null,
    /** The review on Steam Community. */
    val url: String? = null,
    /** The author's SteamID64 and the game's app id, to load the review's comments. */
    val steamId: String? = null,
    val appId: String? = null,
)

/** A comment under a Steam review. */
data class ReviewComment(val author: String, val avatar: String?, val text: String, val postedAt: Long)

/** A news post or patch note from the game's Steam page. */
data class NewsItem(
    val title: String,
    val summary: String,
    val url: String,
    val image: String?,
    val postedAt: Long,
    /** Posted by the game's developer on its Steam page, rather than picked up from a news site. */
    val official: Boolean,
    /** Where it's from: "Rock, Paper, Shotgun", "SteamDB", or Steam's "Community Announcements". */
    val source: String = "",
    val author: String? = null,
    val patchNotes: Boolean = false,
    val readMinutes: Int = 1,
)

/** How well a game runs on Steam Deck (Valve's rating) and Linux (ProtonDB's community tier). */
data class DeckStatus(val verdict: Verdict?, val protonTier: String?) {
    enum class Verdict(val label: String) { Verified("Verified"), Playable("Playable"), Unsupported("Unsupported") }
}

/** A game Steam suggests as similar. */
data class SimilarGame(val appId: String, val image: String)

/** Extras about a Steam game, loaded after its details. Any part may be missing. */
data class GameExtras(
    val reviews: List<Review> = emptyList(),
    val positive: Int? = null,
    val negative: Int? = null,
    val reviewSummary: String? = null,
    val playersNow: Int? = null,
    val news: List<NewsItem> = emptyList(),
    val deck: DeckStatus? = null,
    val similar: List<SimilarGame> = emptyList(),
)
