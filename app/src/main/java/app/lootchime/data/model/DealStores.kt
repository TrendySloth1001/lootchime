package app.lootchime.data.model

object DealStores {
    /** Every CheapShark store id → display name (for labelling deals). */
    val NAMES = mapOf(
        "1" to "Steam", "2" to "GamersGate", "3" to "GreenManGaming", "4" to "Amazon", "5" to "GameStop",
        "6" to "Direct2Drive", "7" to "GOG", "8" to "EA App", "9" to "Get Games", "10" to "Shiny Loot",
        "11" to "Humble Store", "12" to "Desura", "13" to "Ubisoft", "14" to "IndieGameStand", "15" to "Fanatical",
        "16" to "Gamesrocket", "17" to "Games Republic", "18" to "SilaGames", "19" to "Playfield",
        "20" to "ImperialGames", "21" to "WinGameStore", "22" to "FunStockDigital", "23" to "GameBillet",
        "24" to "Voidu", "25" to "Epic", "26" to "Razer Game Store", "27" to "Gamesplanet", "28" to "Gamesload",
        "29" to "2Game", "30" to "IndieGala", "31" to "Blizzard Shop", "32" to "AllYouPlay", "33" to "DLGamer",
        "34" to "Noctre", "35" to "DreamGame",
    )

    /** Stores offered as filter chips (active PC stores). */
    val STORES = linkedMapOf(
        "1" to "Steam", "25" to "Epic", "7" to "GOG", "15" to "Fanatical",
        "3" to "GreenManGaming", "13" to "Ubisoft", "27" to "Gamesplanet", "30" to "IndieGala",
        "2" to "GamersGate", "21" to "WinGameStore", "23" to "GameBillet",
    )
}
