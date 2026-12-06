package app.lootchime.data.model

data class DealQuery(
    val stores: Set<String> = emptySet(),
    val minSavings: Int = 50,
    val search: String = "",
    val sort: DealSort = DealSort.Best,
)

/** CheapShark sort orders; CheapShark returns each one best-first. */
enum class DealSort(val label: String, val api: String) {
    Best("Best deals", "Deal Rating"),
    Discount("Biggest discount", "Savings"),
    Price("Lowest price", "Price"),
    Rating("Best reviewed", "Reviews"),
    Metacritic("Metacritic score", "Metacritic"),
    Newest("Newest games", "Release"),
    Recent("Just added", "Recent"),
}

/** Orders for the free games list. */
enum class FreeSort(val label: String) {
    EndingSoon("Ending soon"),
    Value("Highest value"),
    Title("A to Z"),
}
