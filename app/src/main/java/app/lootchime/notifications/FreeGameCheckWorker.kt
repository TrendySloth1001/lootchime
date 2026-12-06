package app.lootchime.notifications

import android.app.Notification
import android.content.Context
import app.lootchime.ui.components.timingText
import app.lootchime.ui.deals.cleanTitle
import app.lootchime.ui.deals.storeLabel
import app.lootchime.ui.deals.storeOf
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.lootchime.data.local.AppSettings
import app.lootchime.data.model.Offer
import app.lootchime.data.remote.OffersApi
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Runs every few hours: alerts about new free games, free games about to end, and price drops
 * on watched games.
 */
class FreeGameCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val settings = AppSettings(applicationContext)
        val offers = runCatching { OffersApi.fetchFreeGames() }.getOrElse { return@withContext Result.retry() }
        val newOnes = findNew(applicationContext, offers)
        settings.lastCheckMillis = System.currentTimeMillis()
        if (settings.notifyNewFree) notifyNew(applicationContext, newOnes)
        Alerts.lastCall(applicationContext, offers)
        runCatching { Alerts.checkPrices(applicationContext, notify = true) }
        Result.success()
    }

    companion object {
        private const val WORK_NAME = "free-game-check-v2"

        /** Work queued by builds before the package rename; its worker class no longer exists. */
        private const val LEGACY_WORK_NAME = "free-game-check"
        const val CHANNEL_NEW = "new_free_games"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<FreeGameCheckWorker>(4, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).apply {
                cancelUniqueWork(LEGACY_WORK_NAME)
                enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            }
        }

        /**
         * Returns offers on watched platforms not seen before, and records everything as seen.
         * The very first run only records (otherwise you'd get a flood of alerts on install).
         */
        fun findNew(context: Context, offers: List<Offer>): List<Offer> {
            val settings = AppSettings(context)
            val seen = settings.seenFreeIds
            val ids = offers.map { it.id }.toSet()
            settings.seenFreeIds = (seen.orEmpty() + ids).toList().takeLast(2000).toSet()
            if (seen == null) return emptyList()
            val watched = settings.watchedPlatforms
            return offers.filter { it.id !in seen && it.groups.any { g -> g in watched } }
        }

        /** One alert per game: store logo, the game's banner, and what it's normally worth. */
        fun notifyNew(context: Context, offers: List<Offer>) {
            offers.take(5).forEach { o ->
                val store = storeOf(o)
                RichNotification.post(
                    context,
                    RichNotification.Content(
                        channel = CHANNEL_NEW,
                        channelName = "New free games",
                        key = "new:" + o.id,
                        title = cleanTitle(o.title),
                        text = RichNotification.priceLine(
                            lead = if (o.upcoming) "Free soon" else "Free now",
                            now = null,
                            was = RichNotification.money(context, o.normalPrice),
                            percent = 100.takeIf { o.normalPrice != null },
                            tail = timingText(context, o),
                        ),
                        storeLabel = store?.let(::storeLabel) ?: o.platforms.firstOrNull(),
                        store = store ?: o.platforms.firstOrNull(),
                        imageUrls = listOfNotNull(o.imageUrl, o.fallbackImageUrl),
                        url = o.url,
                        actionLabel = if (o.upcoming) "View" else "Claim",
                    ),
                )
            }
        }
    }
}
