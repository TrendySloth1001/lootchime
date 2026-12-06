package app.lootchime.data.model

data class StorePrice(
    val storeId: String?,
    val store: String,
    val price: String,
    val retail: String,
    val savings: Int,
    val url: String,
)

data class Requirements(val os: String, val minimum: String?, val recommended: String?)

data class Screenshot(val thumb: String, val full: String)

/** A store trailer. [stream] is an HLS playlist that Media3 can play. */
data class Video(val name: String, val thumb: String, val stream: String, val highlight: Boolean = false)

/** Everything we could find about a game. Any field may be missing. */
data class GameDetails(
    val name: String,
    val steamAppId: String? = null,
    val headerImage: String? = null,
    /** Wide key art without a logo (Steam's library hero), for the page backdrop. */
    val heroImage: String? = null,
    val shortDescription: String? = null,
    val aboutHtml: String? = null,
    val developers: List<String> = emptyList(),
    val publishers: List<String> = emptyList(),
    val releaseDate: String? = null,
    val comingSoon: Boolean = false,
    val genres: List<String> = emptyList(),
    val features: List<String> = emptyList(),
    val operatingSystems: List<String> = emptyList(),
    val metacriticScore: Int? = null,
    val metacriticUrl: String? = null,
    val steamRatingText: String? = null,
    val steamRatingPercent: Int? = null,
    val steamRatingCount: Int? = null,
    val ageRating: String? = null,
    val contentNotes: String? = null,
    val screenshots: List<Screenshot> = emptyList(),
    val videos: List<Video> = emptyList(),
    val requirements: List<Requirements> = emptyList(),
    val languagesHtml: String? = null,
    val controllerSupport: String? = null,
    val achievements: Int? = null,
    val website: String? = null,
    val steamPrice: String? = null,
    val prices: List<StorePrice> = emptyList(),
    val lowestEver: String? = null,
    val lowestEverDate: Long? = null,
    /** CheapShark's id for the game, needed to watch its price. */
    val cheapSharkGameId: String? = null,
) {
    val steamUrl: String? get() = steamAppId?.let { "https://store.steampowered.com/app/$it" }
}
