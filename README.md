# LootChime

An Android app for free games and PC game deals: what's free right now, what's discounted, whether today's price is really a deal, and an alert when something you want gets cheaper.

- **Free games**: the Epic Games Store's weekly free games (current and upcoming) plus giveaways and in-game loot from GamerPower, with countdowns.
- **Deals**: PC deals from CheapShark across 30+ stores, filtered by store and discount and sorted by deal rating, price, reviews or release.
- **Game pages**: Steam reviews with comments, Metacritic, live player counts, Steam Deck and ProtonDB ratings, screenshots, trailers and news.
- **Price history**: today, usual and lowest-ever price with a chart. Optionally, three years of history with your own IsThereAnyDeal key.
- **Alerts**: new free games, last call before an offer ends, price drops on watched games, and reminders. Each alert shows the store's logo, the game's banner and the discount.
- **Private**: no account, ads or analytics. Everything stays on the phone.

Privacy policy: https://trendysloth1001.github.io/lootchime/privacy.html

## Build

You need JDK 17 and the Android SDK (platform 36).

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug   # with a phone connected over adb
```

Release builds are shrunk with R8 and signed with the key named in `keystore.properties` (not in the repo):

```
storeFile=lootchime-upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

```bash
./gradlew :app:bundleRelease
```

## Project layout

```
app/src/main/java/app/lootchime/
├── LootChimeApplication.kt     region detection, schedules the background check
├── MainActivity.kt             splash, card-deal intro, Compose UI
├── MainViewModel.kt            screen state, loading, watch and reminder actions
├── data/
│   ├── model/                  offers, games, deals, library, reminders
│   ├── remote/                 Epic, GamerPower, CheapShark, Steam, GOG, ProtonDB, IsThereAnyDeal
│   └── local/                  settings, library, reminders, offer cache
├── notifications/              background check, rich alerts, reminder alarms
└── ui/                         deals, browse, library, reminders, game pages, settings, about, welcome
docs/                           website and privacy policy (GitHub Pages), branding, Play Store copy
tools/hugeicons_gen.py          generates HugeIcons.kt from the Hugeicons free set
```

## Data sources

[Epic Games Store](https://store.epicgames.com), [GamerPower](https://www.gamerpower.com), [CheapShark](https://www.cheapshark.com), [Steam](https://store.steampowered.com), [GOG](https://www.gog.com), [ProtonDB](https://www.protondb.com), [ExchangeRate-API](https://www.exchangerate-api.com) and, optionally, [IsThereAnyDeal](https://isthereanydeal.com).

LootChime is independent and not affiliated with any of these services or stores. Game names, artwork and logos belong to their owners.

## Credits

Built with Jetpack Compose, Material 3, Coil, Media3 and WorkManager. Icons from [Hugeicons](https://hugeicons.com) (MIT). Fonts: Plus Jakarta Sans and Sora (SIL Open Font License 1.1, see `docs/licenses`).

Made by [TrendySloth1001](https://github.com/TrendySloth1001).
