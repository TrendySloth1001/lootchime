package app.lootchime.data.model

/**
 * Where the Browse tab looks for games. Epic's own store API sits behind a bot check, so Epic comes
 * from CheapShark's Epic listings (no company or genre filters there). PlayStation has no public
 * catalogue at all, so it shows free PlayStation games and links into the PlayStation Store.
 */
enum class CatalogSource(val label: String, val searchHint: String, val hasCatalogue: Boolean, val hasCompanyAndGenre: Boolean) {
    Steam("Steam", "Search all Steam games", true, true),
    Epic("Epic Games", "Search the Epic Games Store", true, false),
    Gog("GOG", "Search all GOG games", true, true),
    PlayStation("PlayStation", "Search the PlayStation Store", false, false),
    ;

    /** Whether the store can list games that aren't out yet (CheapShark has no upcoming Epic games). */
    val hasUpcoming get() = this == Steam || this == Gog
}

/** A search of a store's whole catalogue, discounted or not. */
data class CatalogQuery(
    val source: CatalogSource = CatalogSource.Steam,
    val term: String = "",
    /** A publisher name as the store spells it, e.g. "Ubisoft". */
    val company: String? = null,
    val genre: Genre? = null,
    val onSale: Boolean = false,
    val freeOnly: Boolean = false,
    /** Only games that aren't out yet (Steam and GOG). */
    val comingSoon: Boolean = false,
    val sort: CatalogSort = CatalogSort.Popular,
    /** The currency the user picked; Steam is asked for its own prices in that currency where it has them. */
    val currency: String = "USD",
)

/**
 * Sort orders, with Steam's and GOG's spelling of each. Steam's default order is by relevance, which
 * without a search term is roughly popularity across the whole store; its top-sellers list is a
 * filter that leaves out most of the catalogue, so it's a separate choice.
 */
enum class CatalogSort(
    val label: String,
    val steam: String?,
    val gog: String,
    /** CheapShark's sortBy, and whether to reverse it. */
    val cheapShark: String,
    val cheapSharkDesc: Boolean = false,
    val steamFilter: String? = null,
) {
    Popular("Popular", null, "desc:trending", "Reviews"),
    TopSellers("Top sellers", null, "desc:bestselling", "Deal Rating", steamFilter = "topsellers"),
    Newest("Newest", "Released_DESC", "desc:releaseDate", "Release"),
    Reviews("Best reviewed", "Reviews_DESC", "desc:reviewsRating", "Metacritic"),
    PriceLow("Lowest price", "Price_ASC", "asc:price", "Price"),
    PriceHigh("Highest price", "Price_DESC", "desc:price", "Price", cheapSharkDesc = true),
    Name("A to Z", "Name_ASC", "asc:title", "Title"),
}

/** Genres with Steam's tag id and GOG's slug. */
enum class Genre(val label: String, val steamTag: Int, val gog: String) {
    Action("Action", 19, "action"),
    Adventure("Adventure", 21, "adventure"),
    Rpg("RPG", 122, "rpg"),
    Strategy("Strategy", 9, "strategy"),
    Simulation("Simulation", 599, "simulation"),
    Sports("Sports", 701, "sports"),
    Racing("Racing", 699, "racing"),
    Shooter("Shooter", 1774, "shooter"),
    Puzzle("Puzzle", 1664, "puzzle"),
    Horror("Horror", 1667, "horror"),
    OpenWorld("Open world", 1695, "open-world"),
    Survival("Survival", 1662, "survival"),
    Platformer("Platformer", 1625, "platformer"),
    Fighting("Fighting", 1743, "fighting"),
    Casual("Casual", 597, "casual"),
    Indie("Indie", 492, "indie"),
    Arcade("Arcade", 1773, "arcade"),
    Card("Card & board", 1666, "card-game"),
}

/** A publisher, spelled exactly as Steam lists it (its filter needs the exact name), with its logo. */
data class Company(val name: String, private val avatar: String?) {
    /** The publisher's own logo from its Steam page, if we know it. */
    val logoUrl: String? get() = avatar?.let { "https://avatars.fastly.steamstatic.com/${it}_full.jpg" }
}

/** Big publishers. */
val COMPANIES = listOf(
    Company("Ubisoft", "d2c19d5c0ceaec27045e4831067741dd0401e951"),
    Company("Electronic Arts", "e7e4149b48b3b5936d8e1db49bbf4aaaaab204c2"),
    Company("Square Enix", "2fe0615e013c887e87dd230e8268afdd15416f12"),
    Company("SEGA", "93aafaeb1ee958cc14bb78344df71c92d9734980"),
    Company("Bethesda Softworks", "94307444005acb73afbadda08f17eb5692376efb"),
    Company("Xbox Game Studios", "160d7b7d4811951be05e64e821cc93698fccf310"),
    Company("PlayStation Publishing LLC", "3c4a4d6ce88295ae09ad273cdd299407f96308f6"),
    Company("CAPCOM Co., Ltd.", "6b62a91eb5a093261d8831d1908717bab0d687e9"),
    Company("BANDAI NAMCO Entertainment", "97ea9619ba3076b8549c1484bef9308a67f0c64d"),
    Company("2K", "53b80fbb1f3c5e6833a5587177ee4bdbe8f52030"),
    Company("Activision", "0ad068fdaaf771e51eef328c907cd1fa4b6d6a49"),
    Company("Rockstar Games", "d83a1786f23929deb5f20326f128bbc13a9a1e85"),
    Company("Warner Bros. Games", "c937e83864cd3fce220fc91348c1367656b90443"),
    Company("KONAMI", "d6926a5abca48096abf5a84c7c08b197ff658e80"),
    Company("Valve", "7ba781b5f0b8a99d4cc0b0b0dcaa22df73db7db2"),
    Company("CD PROJEKT RED", "e50b2b2519ed8315081c51fbfa6b896998f4d81a"),
    Company("Paradox Interactive", "8e76e8626137272949479ef01cb78268ced22dee"),
    Company("THQ Nordic", "60cefdca3dddffcd8acabf489140d19c0033b88c"),
    Company("Devolver Digital", "f25857f17e2a956399e80c6bbc2a577214c5a0ea"),
    Company("Focus Entertainment", "6e2116ab6a5f217e7da52ae1ff61be4f6d13b2ae"),
    Company("Annapurna Interactive", "8890fff0af5cfb754f035a59dd6c19818837b722"),
    Company("Team17", "6c6fbad12938bbf4691950b29f652fd2cad165f2"),
    Company("NetEase Games", null),
)

fun companyNamed(name: String?): Company? = COMPANIES.firstOrNull { it.name == name }
