package app.lootchime

import android.app.Application
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.lootchime.data.local.AppSettings
import app.lootchime.data.local.LibraryStore
import app.lootchime.data.local.OfferCache
import app.lootchime.data.local.ReminderStore
import app.lootchime.data.model.CatalogQuery
import app.lootchime.data.model.GameExtras
import app.lootchime.data.model.CatalogSource
import app.lootchime.data.model.ClaimedGame
import app.lootchime.data.model.DealQuery
import app.lootchime.data.model.FreeSort
import app.lootchime.data.model.GameDetails
import app.lootchime.data.model.Offer
import app.lootchime.data.model.OfferKind
import app.lootchime.data.model.Reminder
import app.lootchime.data.model.WatchedGame
import app.lootchime.data.model.parseUsd
import app.lootchime.data.model.usd
import app.lootchime.data.remote.CatalogApi
import app.lootchime.data.remote.GameDetailsApi
import app.lootchime.data.remote.Http
import app.lootchime.data.remote.OffersApi
import app.lootchime.data.remote.PriceApi
import app.lootchime.data.remote.SteamExtrasApi
import app.lootchime.data.remote.PriceHistoryApi
import app.lootchime.data.remote.PriceLog
import app.lootchime.notifications.Alerts
import app.lootchime.notifications.FreeGameCheckWorker
import app.lootchime.notifications.ReminderScheduler
import app.lootchime.ui.Loadable
import app.lootchime.ui.components.DAY
import app.lootchime.ui.components.DisplayCurrency
import app.lootchime.ui.components.cleanTitle
import app.lootchime.ui.components.formatTimePlain
import app.lootchime.ui.components.localCurrencyCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Holds the app's screen state and talks to the network, storage and alarms. */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private companion object {
        const val FREE = "free"
        const val DEALS = "deals"
        const val LOOT = "loot"

        /** Wishlists can be huge; each game is one request to CheapShark. */
        const val MAX_WISHLIST = 150
    }

    private val context get() = getApplication<Application>()
    private val store = ReminderStore(app)
    private val library = LibraryStore(app)
    private val cache = OfferCache(app)
    val settings = AppSettings(app)
    val snackbar = SnackbarHostState()

    var reminders by mutableStateOf(emptyList<Reminder>())
        private set
    var free by mutableStateOf(Loadable(emptyList<Offer>()))
        private set
    var deals by mutableStateOf(Loadable(emptyList<Offer>()))
        private set
    var loot by mutableStateOf(Loadable(emptyList<Offer>()))
        private set
    var freeFilter by mutableStateOf(emptySet<String>())
    var freeSort by mutableStateOf(FreeSort.EndingSoon)
    var showLoot by mutableStateOf(false)
        private set

    // Library: claimed games and price watches.
    var claimed by mutableStateOf(emptyList<ClaimedGame>())
        private set
    val claimedIds by derivedStateOf { claimed.map { it.offerId }.toSet() }
    var watched by mutableStateOf(Loadable(emptyList<WatchedGame>()))
        private set

    /** "Importing 12 of 80" while a Steam wishlist import runs. */
    var importProgress by mutableStateOf<String?>(null)
        private set

    /** Prices are converted to this currency for display; null keeps US dollars. */
    var currency by mutableStateOf<DisplayCurrency?>(null)
        private set
    var showSearch by mutableStateOf(false)

    // Browse: whole store catalogues, a page at a time.
    var catalogQuery by mutableStateOf(CatalogQuery())
        private set
    var catalog by mutableStateOf(Loadable(emptyList<Offer>()))
        private set
    var catalogTotal by mutableStateOf(0)
        private set
    private var catalogPage = 0
    private var catalogJob: Job? = null

    /** Set to jump to the Library tab (e.g. from Settings → Import Steam wishlist). */
    var openLibrary by mutableStateOf(false)
    var searchDeals by mutableStateOf(Loadable(emptyList<Offer>()))
        private set
    private var searchJob: Job? = null
    var dealQuery by mutableStateOf(DealQuery())
        private set
    var detailOffer by mutableStateOf<Offer?>(null)
        private set
    var details by mutableStateOf(Loadable<GameDetails?>(null))
        private set
    /** Reviews, players online, news, Steam Deck rating and similar games for the open game. */
    var extras by mutableStateOf<GameExtras?>(null)
        private set

    /** Years of prices from IsThereAnyDeal, when the user has added their key. */
    var priceLog by mutableStateOf<PriceLog?>(null)
        private set
    /** Games opened from another game's "More like this", so Back returns to them. */
    private val detailStack = ArrayDeque<Offer>()
    var showSettings by mutableStateOf(false)
    var showAddReminder by mutableStateOf(false)

    /** A link waiting for the user to pick a browser, or null. */
    var linkToOpen by mutableStateOf<String?>(null)

    /** A free game whose claim page we opened; we ask whether it was claimed when the user comes back. */
    private var pendingClaim: Offer? = null

    init {
        refreshReminders()
        claimed = library.claimed()
        watched = Loadable(library.watched())
        // Show the last results straight away; fresh ones replace them when they arrive.
        cache.load(FREE)?.let { free = Loadable(it.offers, savedAt = it.savedAt) }
        cache.load(DEALS)?.let { deals = Loadable(it.offers, savedAt = it.savedAt) }
        loadFree()
        loadDeals()
        loadCurrency()
    }

    fun refreshReminders() {
        reminders = store.all()
    }

    fun loadFree() {
        free = free.copy(loading = true, error = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { OffersApi.fetchFreeGames().also { FreeGameCheckWorker.findNew(context, it); cache.save(FREE, it) } }
            }
            free = result.fold(
                { Loadable(it, savedAt = System.currentTimeMillis()) },
                { free.copy(loading = false, error = it.message ?: "Couldn't load free games") },
            )
        }
    }

    fun showLoot(on: Boolean) {
        showLoot = on
        if (on && loot.data.isEmpty() && !loot.loading) {
            cache.load(LOOT)?.let { loot = Loadable(it.offers, savedAt = it.savedAt) }
            loadLoot()
        }
    }

    fun loadLoot() {
        loot = loot.copy(loading = true, error = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { OffersApi.fetchLoot().also { cache.save(LOOT, it) } } }
            loot = result.fold(
                { Loadable(it, savedAt = System.currentTimeMillis()) },
                { loot.copy(loading = false, error = it.message ?: "Couldn't load loot") },
            )
        }
    }

    fun updateDealQuery(query: DealQuery) {
        dealQuery = query
        loadDeals()
    }

    fun loadDeals() {
        deals = deals.copy(loading = true, error = null)
        val q = dealQuery
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    OffersApi.fetchDeals(q.stores, q.minSavings, q.search, q.sort)
                        .also { if (q == DealQuery()) cache.save(DEALS, it) }
                }
            }
            if (q != dealQuery) return@launch // a newer query superseded this one
            deals = result.fold(
                { Loadable(it, savedAt = System.currentTimeMillis()) },
                { deals.copy(loading = false, error = it.message ?: "Couldn't load deals") },
            )
        }
    }

    fun openDetails(offer: Offer) {
        detailStack.clear()
        show(offer)
    }

    /** Opens a game from the one on screen; Back comes back to it. */
    fun openSimilar(appId: String, image: String?) {
        detailOffer?.let { detailStack.addLast(it) }
        show(
            Offer(
                id = "steam:$appId", kind = OfferKind.STORE, title = "", platforms = listOf("Steam"), source = "Steam",
                url = "https://store.steampowered.com/app/$appId/", imageUrl = image, normalPrice = null, salePrice = null,
                savingsPercent = 0, startMillis = null, endMillis = null, steamAppId = appId,
            ),
        )
    }

    private fun show(offer: Offer) {
        detailOffer = offer
        details = Loadable(null, loading = true)
        extras = null
        priceLog = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { GameDetailsApi.load(offer) } }
            if (detailOffer?.id != offer.id) return@launch // user moved on
            details = result.fold(
                { Loadable(it) },
                { Loadable(null, error = it.message ?: "Couldn't load details") },
            )
            val key = settings.itadKey
            if (key.isNotBlank()) launch {
                val d = details.data
                val log = withContext(Dispatchers.IO) {
                    runCatching { PriceHistoryApi.load(key, d?.steamAppId ?: offer.steamAppId, d?.name?.ifBlank { null } ?: offer.title) }.getOrNull()
                }
                if (detailOffer?.id == offer.id) priceLog = log
            }
            val appId = details.data?.steamAppId ?: return@launch
            val more = withContext(Dispatchers.IO) { runCatching { SteamExtrasApi.load(appId) }.getOrNull() }
            if (detailOffer?.id == offer.id) extras = more
        }
    }

    fun closeDetails() {
        if (detailStack.isNotEmpty()) show(detailStack.removeLast()) else detailOffer = null
    }

    /** Deals matching [query] from CheapShark, after a short pause in typing. */
    fun searchDeals(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            searchDeals = Loadable(emptyList())
            return
        }
        searchDeals = searchDeals.copy(loading = true, error = null)
        searchJob = viewModelScope.launch {
            delay(400)
            val result = withContext(Dispatchers.IO) { runCatching { OffersApi.fetchDeals(emptySet(), 0, query) } }
            searchDeals = result.fold({ Loadable(it) }, { Loadable(emptyList(), error = it.message ?: "Search failed") })
        }
    }

    fun updateCatalog(query: CatalogQuery) {
        if (query == catalogQuery && catalog.data.isNotEmpty()) return
        catalogQuery = query
        loadCatalog(reset = true)
    }

    /** Loads the first page, or with [reset] false the next one. */
    fun loadCatalog(reset: Boolean = true) {
        val q = catalogQuery
        if (!q.source.hasCatalogue) {
            catalog = Loadable(emptyList())
            catalogTotal = 0
            // PlayStation's panel lists free PlayStation games and items, which are mostly loot.
            if (loot.data.isEmpty() && !loot.loading) {
                cache.load(LOOT)?.let { loot = Loadable(it.offers, savedAt = it.savedAt) }
                loadLoot()
            }
            return
        }
        if (!reset && (catalog.loading || catalog.data.size >= catalogTotal)) return
        val page = if (reset) 0 else catalogPage + 1
        catalogJob?.cancel()
        catalog = if (reset) Loadable(emptyList(), loading = true) else catalog.copy(loading = true, error = null)
        catalogJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { CatalogApi.search(q, page) } }
            if (q != catalogQuery) return@launch
            result.fold(
                {
                    catalogPage = page
                    catalogTotal = it.total
                    val all = (if (reset) emptyList() else catalog.data) + it.offers
                    catalog = Loadable(all.distinctBy { o -> o.id }, savedAt = System.currentTimeMillis())
                },
                { catalog = catalog.copy(loading = false, error = it.message ?: "Couldn't load games") },
            )
        }
    }

    // Claimed games

    fun isClaimed(offer: Offer) = offer.id in claimedIds

    fun setClaimed(offer: Offer, on: Boolean) {
        if (on) {
            library.addClaimed(
                ClaimedGame(
                    offerId = offer.id,
                    title = offer.title,
                    imageUrl = offer.imageUrl ?: offer.fallbackImageUrl,
                    platform = offer.platforms.joinToString(", "),
                    worthUsd = parseUsd(offer.normalPrice),
                    claimedAt = System.currentTimeMillis(),
                    url = offer.url,
                )
            )
        } else {
            library.removeClaimed(offer.id)
        }
        claimed = library.claimed()
    }

    /** The live offer for a claimed game if it's still listed, else one rebuilt from what we saved. */
    fun offerFor(g: ClaimedGame): Offer = (free.data + loot.data).firstOrNull { it.id == g.offerId } ?: Offer(
        id = g.offerId, kind = OfferKind.FREE, title = g.title, platforms = g.platform.split(", ").filter { it.isNotBlank() },
        source = g.platform, url = g.url, imageUrl = g.imageUrl, normalPrice = g.worthUsd?.let { usd(it) },
        salePrice = "Free", savingsPercent = 100, startMillis = null, endMillis = null,
    )

    fun unclaim(game: ClaimedGame) {
        library.removeClaimed(game.offerId)
        claimed = library.claimed()
    }

    /** Called when the user opens a free game's claim page. */
    fun claimStarted(offer: Offer) {
        if (offer.kind == OfferKind.FREE && !isClaimed(offer)) pendingClaim = offer
    }

    /** Back in the app after a claim page: offer to mark the game claimed. */
    fun onResumed() {
        refreshReminders()
        val offer = pendingClaim ?: return
        pendingClaim = null
        viewModelScope.launch {
            val r = snackbar.showSnackbar(
                "Got ${cleanTitle(offer.title)}?",
                actionLabel = "Mark claimed",
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (r == SnackbarResult.ActionPerformed) setClaimed(offer, true)
        }
    }

    // Price watch

    fun watchedGame(gameId: String?) = gameId?.let { id -> watched.data.firstOrNull { it.gameId == id } }

    fun watch(offer: Offer, gameId: String, steamAppId: String?, targetUsd: Double?) {
        val existing = watchedGame(gameId)
        library.watch(
            (existing ?: WatchedGame(
                gameId = gameId,
                title = cleanTitle(offer.title),
                imageUrl = offer.fallbackImageUrl ?: offer.imageUrl,
                steamAppId = steamAppId ?: offer.steamAppId,
                targetUsd = targetUsd,
                addedAt = System.currentTimeMillis(),
                currentUsd = parseUsd(offer.salePrice) ?: if (offer.salePrice == "Free") 0.0 else null,
                retailUsd = parseUsd(offer.normalPrice),
                currentStoreId = offer.storeId,
            )).copy(targetUsd = targetUsd, notifiedUsd = null).withPricePoint()
        )
        watched = watched.copy(data = library.watched())
        showMessage(if (existing == null) "Watching ${cleanTitle(offer.title)}" else "Price alert updated")
        refreshWatched()
    }

    fun unwatch(gameId: String) {
        val before = watchedGame(gameId)
        library.unwatch(gameId)
        watched = watched.copy(data = library.watched())
        before ?: return
        viewModelScope.launch {
            val r = snackbar.showSnackbar("Stopped watching ${before.title}", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) {
                library.watch(before)
                watched = watched.copy(data = library.watched())
            }
        }
    }

    fun refreshWatched() {
        if (watched.loading) return
        watched = watched.copy(loading = true, error = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { Alerts.checkPrices(context, notify = false) } }
            watched = result.fold(
                { Loadable(it, savedAt = System.currentTimeMillis()) },
                { watched.copy(loading = false, error = it.message ?: "Couldn't update prices") },
            )
        }
    }

    /** Watches every game on a public Steam wishlist that PC stores sell. */
    fun importWishlist(profile: String) {
        if (importProgress != null) return
        importProgress = "Finding your profile…"
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val steamId = PriceApi.resolveSteamId(profile)
                    val apps = PriceApi.wishlist(steamId).take(MAX_WISHLIST)
                    val have = library.watched().mapNotNull { it.steamAppId }.toSet()
                    val todo = apps.filter { it !in have }
                    var added = 0
                    todo.forEachIndexed { i, app ->
                        withContext(Dispatchers.Main) { importProgress = "Importing ${i + 1} of ${todo.size}…" }
                        runCatching { PriceApi.gameForSteamApp(app) }.getOrNull()?.let {
                            library.watchAll(listOf(it))
                            added++
                        }
                        delay(250) // be gentle with CheapShark
                    }
                    settings.steamProfile = profile.trim()
                    added to apps.size
                }
            }
            importProgress = null
            watched = watched.copy(data = library.watched())
            result.fold(
                { (added, total) ->
                    showMessage(
                        if (added == 0) "No new games to watch from your wishlist ($total checked)"
                        else "Watching $added game${if (added > 1) "s" else ""} from your wishlist"
                    )
                    refreshWatched()
                },
                { showMessage(it.message ?: "Couldn't import the wishlist") },
            )
        }
    }

    // Currency

    fun setCurrency(code: String) {
        settings.currency = code
        loadCurrency()
    }

    private fun loadCurrency() {
        val code = settings.currency.let { if (it == "auto") localCurrencyCode() else it }
        GameDetailsApi.currency = code
        // Browse asks Steam for its own prices in this currency, so reload what's shown.
        if (catalogQuery.currency != code) {
            catalogQuery = catalogQuery.copy(currency = code)
            if (catalog.data.isNotEmpty() || catalog.loading) loadCatalog(reset = true)
        }
        if (code == "USD") {
            currency = null
            return
        }
        currency = settings.usdRates[code]?.let { DisplayCurrency(code, it) }
        if (System.currentTimeMillis() - settings.usdRatesAt < DAY && currency?.code == code) return
        viewModelScope.launch {
            val rates = withContext(Dispatchers.IO) { runCatching { PriceApi.usdRates() }.getOrNull() } ?: return@launch
            settings.usdRates = rates
            currency = rates[code]?.let { DisplayCurrency(code, it) }
        }
    }

    val currencyCodes: List<String> get() = settings.usdRates.keys.sorted()

    /** Giveaway links are redirects; find the real store link so it opens in the right app (e.g. the Play Store). */
    fun resolveLink(url: String, onResolved: (String) -> Unit) {
        if (!url.contains("gamerpower.com/open/")) return onResolved(url)
        viewModelScope.launch {
            onResolved(withContext(Dispatchers.IO) { Http.finalUrl(url) })
        }
    }

    fun showMessage(text: String) {
        viewModelScope.launch { snackbar.showSnackbar(text, withDismissAction = true) }
    }

    fun addReminder(title: String, note: String, time: Long, url: String?) {
        val r = store.add(title, note, time, url)
        ReminderScheduler.schedule(context, r)
        refreshReminders()
        showMessage("Reminder set for ${formatTimePlain(context, time)}")
    }

    fun toggleDone(r: Reminder) {
        val updated = r.copy(done = !r.done)
        store.update(updated)
        if (updated.done) ReminderScheduler.cancel(context, r.id) else ReminderScheduler.schedule(context, updated)
        refreshReminders()
    }

    fun deleteReminder(r: Reminder) {
        ReminderScheduler.cancel(context, r.id)
        store.delete(r.id)
        refreshReminders()
        viewModelScope.launch {
            val result = snackbar.showSnackbar("Reminder deleted", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) {
                store.restore(r)
                ReminderScheduler.schedule(context, r)
                refreshReminders()
            }
        }
    }

    /** Fires a "new free game" alert now and schedules a real reminder alarm one minute out. */
    fun sendTestAlerts() {
        val sample = free.data.firstOrNull { !it.upcoming } ?: Offer(
            id = "test", kind = OfferKind.FREE, title = "Test game", platforms = listOf("Steam"),
            source = "Test", url = "https://store.epicgames.com/free-games", imageUrl = null,
            normalPrice = "$19.99", salePrice = "Free", savingsPercent = 100, startMillis = null, endMillis = null,
        )
        val watchedSample = library.watched().firstOrNull { it.currentUsd != null }
        viewModelScope.launch(Dispatchers.IO) {
            // Same look as the real alerts: a new free game, and a price drop for a watched game.
            FreeGameCheckWorker.notifyNew(context, listOf(sample.copy(id = "test:" + System.currentTimeMillis())))
            watchedSample?.let { runCatching { Alerts.priceAlert(context, it) } }
        }
        addReminder(
            "⏰ Test reminder: ${sample.title}",
            "If you see this, scheduled reminders work.",
            System.currentTimeMillis() + 60_000,
            sample.url,
        )
    }
}
