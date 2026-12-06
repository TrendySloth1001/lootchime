package app.lootchime.notifications

import android.content.Context
import app.lootchime.data.local.AppSettings
import app.lootchime.data.local.LibraryStore
import app.lootchime.data.model.DealStores
import app.lootchime.data.model.Offer
import app.lootchime.data.model.WatchedGame
import app.lootchime.data.model.usd
import app.lootchime.data.remote.PriceApi
import app.lootchime.ui.components.Logos
import app.lootchime.ui.deals.cleanTitle
import app.lootchime.ui.deals.storeLabel
import app.lootchime.ui.deals.storeOf

/** The alerts the background check sends besides "new free game". */
object Alerts {
    private const val CHANNEL_LAST_CALL = "last_call"
    private const val CHANNEL_PRICE = "price_drops"

    /** How long before a free game ends we warn about it. The check runs every ~4 hours. */
    private const val LAST_CALL_WINDOW = 12 * 60 * 60_000L

    /** Warns about free games on watched platforms that end soon and aren't claimed yet. */
    fun lastCall(context: Context, offers: List<Offer>) {
        val settings = AppSettings(context)
        if (!settings.lastCallAlerts) return
        val claimed = LibraryStore(context).claimedIds()
        val sent = settings.lastCallSent
        val now = System.currentTimeMillis()
        val due = offers.filter { o ->
            val end = o.endMillis ?: return@filter false
            !o.upcoming && end > now && end - now < LAST_CALL_WINDOW &&
                o.id !in claimed && o.id !in sent && o.groups.any { it in settings.watchedPlatforms }
        }
        due.take(5).forEach { o ->
            val hours = ((o.endMillis!! - now) / 3_600_000L).coerceAtLeast(1)
            val store = storeOf(o)
            RichNotification.post(
                context,
                RichNotification.Content(
                    channel = CHANNEL_LAST_CALL,
                    channelName = "Last call for free games",
                    key = "last:" + o.id,
                    title = "Last call: " + cleanTitle(o.title),
                    text = RichNotification.priceLine(
                        lead = "Free",
                        now = null,
                        was = RichNotification.money(context, o.normalPrice),
                        percent = 100.takeIf { o.normalPrice != null },
                        tail = "ends in about $hours hour${if (hours > 1) "s" else ""}",
                    ),
                    storeLabel = store?.let(::storeLabel) ?: o.platforms.firstOrNull(),
                    store = store ?: o.platforms.firstOrNull(),
                    imageUrls = listOfNotNull(o.imageUrl, o.fallbackImageUrl),
                    url = o.url,
                    actionLabel = "Claim",
                ),
            )
        }
        settings.lastCallSent = (sent + due.map { it.id }).toList().takeLast(500).toSet()
    }

    /**
     * Refreshes watched prices and saves them. With [notify], alerts once per price for games at
     * their target (or lowest ever, when there's no target).
     */
    fun checkPrices(context: Context, notify: Boolean): List<WatchedGame> {
        val store = LibraryStore(context)
        val watched = store.watched()
        if (watched.isEmpty()) return watched
        val fresh = PriceApi.refresh(watched)
        val alert = notify && AppSettings(context).priceAlerts
        val updated = fresh.map { g ->
            when {
                !g.isHit -> g.copy(notifiedUsd = null)
                alert && g.notifiedUsd != g.currentUsd -> {
                    priceAlert(context, g)
                    g.copy(notifiedUsd = g.currentUsd)
                }
                else -> g
            }
        }
        // Merge into what's stored now, so games added, removed or retargeted meanwhile aren't lost.
        val byId = updated.associateBy { it.gameId }
        val merged = store.watched().map { cur ->
            byId[cur.gameId]?.copy(targetUsd = cur.targetUsd, history = cur.history)?.withPricePoint() ?: cur
        }
        store.saveWatched(merged)
        return merged
    }

    /** A watched game at its target or lowest price: store logo, banner, new price against the old. */
    internal fun priceAlert(context: Context, g: WatchedGame) {
        val price = g.currentUsd ?: return
        val where = g.currentStoreId?.let { DealStores.NAMES[it] }
        val why = if (g.targetUsd != null) "hit your target" else "lowest price ever"
        val offer = g.toOffer()
        RichNotification.post(
            context,
            RichNotification.Content(
                channel = CHANNEL_PRICE,
                channelName = "Price drops",
                key = "price:" + g.gameId,
                title = g.title,
                text = RichNotification.priceLine(
                    lead = if (price == 0.0) "Free" else "Price drop",
                    now = if (price == 0.0) null else RichNotification.money(context, usd(price)),
                    was = RichNotification.money(context, g.retailUsd?.let { usd(it) }),
                    percent = g.savingsPercent,
                    tail = why,
                ),
                storeLabel = where ?: "PC",
                store = where,
                imageUrls = listOfNotNull(
                    g.steamAppId?.let { "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$it/header.jpg" },
                    offer.imageUrl,
                    offer.fallbackImageUrl,
                ),
                url = offer.url,
                actionLabel = "View deal",
                storeLogoUrl = Logos.store(g.currentStoreId),
            ),
        )
    }
}
