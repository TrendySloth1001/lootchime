package app.lootchime.data.model

/** FREE: a giveaway. DEAL: a discount from CheapShark. STORE: any game from a store's catalogue. */
enum class OfferKind { FREE, DEAL, STORE }

data class Offer(
    val id: String,
    val kind: OfferKind,
    val title: String,
    val platforms: List<String>,
    val source: String,
    val url: String,
    val imageUrl: String?,
    val normalPrice: String?,
    val salePrice: String?,
    val savingsPercent: Int?,
    val startMillis: Long?,
    val endMillis: Long?,
    /** Extra info used by the game details page (any may be missing). */
    val description: String? = null,
    val instructions: String? = null,
    val steamAppId: String? = null,
    val cheapSharkGameId: String? = null,
    val steamRatingText: String? = null,
    val steamRatingPercent: Int? = null,
    val steamRatingCount: Int? = null,
    val metacriticScore: Int? = null,
    /** Smaller image to show if [imageUrl] fails to load. */
    val fallbackImageUrl: String? = null,
    /** CheapShark store id for deals, used for the store logo. */
    val storeId: String? = null,
    /** GamerPower's type for giveaways: "Game", "DLC", "Loot" or "Early Access". */
    val category: String? = null,
    /** Tall cover art (phone shaped), when the store has one. */
    val portraitUrl: String? = null,
) {
    val upcoming: Boolean get() = startMillis != null && startMillis > System.currentTimeMillis()
    val groups: Set<String> get() = platforms.map { PlatformGroups.of(it) }.toSet()

    /** In-game items and DLC rather than a whole game. */
    val isLoot: Boolean get() = category != null && category != "Game" && category != "Early Access"
}

/** Buckets the many raw platform names from the APIs into a few filter groups. */
object PlatformGroups {
    val ALL = listOf("Steam", "Epic", "GOG", "PlayStation", "Xbox", "Switch", "Mobile", "Other PC")

    fun of(raw: String): String {
        val p = raw.lowercase()
        return when {
            "steam" in p -> "Steam"
            "epic" in p -> "Epic"
            "gog" in p -> "GOG"
            "ps4" in p || "ps5" in p || "playstation" in p -> "PlayStation"
            "xbox" in p -> "Xbox"
            "switch" in p || "nintendo" in p -> "Switch"
            "android" in p || "ios" in p -> "Mobile"
            else -> "Other PC"
        }
    }
}
