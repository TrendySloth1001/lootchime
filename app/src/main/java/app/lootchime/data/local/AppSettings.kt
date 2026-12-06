package app.lootchime.data.local

import android.content.Context
import app.lootchime.data.model.LinkTarget
import app.lootchime.data.model.PlatformGroups

/** User preferences + the set of free-game ids already seen (so we only alert on new ones). */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var notifyNewFree: Boolean
        get() = prefs.getBoolean("notify_new_free", true)
        set(v) = prefs.edit().putBoolean("notify_new_free", v).apply()

    /** Platform groups (see [PlatformGroups]) to alert about. */
    var watchedPlatforms: Set<String>
        get() = prefs.getStringSet("watched_platforms", null)?.toSet() ?: PlatformGroups.ALL.toSet()
        set(v) = prefs.edit().putStringSet("watched_platforms", v).apply()

    var seenFreeIds: Set<String>?
        get() = prefs.getStringSet("seen_free_ids", null)?.toSet()
        set(v) = prefs.edit().putStringSet("seen_free_ids", v).apply()

    /** Where store links open; [LinkTarget.Ask] shows the picker. */
    var linkTarget: LinkTarget
        get() = LinkTarget.decode(prefs.getString("link_target", null))
        set(v) = prefs.edit().putString("link_target", v.encode()).apply()

    /** Open links in a private (incognito) tab when the browser supports it. */
    var privateTabs: Boolean
        get() = prefs.getBoolean("private_tabs", false)
        set(v) = prefs.edit().putBoolean("private_tabs", v).apply()

    var lastCheckMillis: Long
        get() = prefs.getLong("last_check", 0)
        set(v) = prefs.edit().putLong("last_check", v).apply()

    /** Alert a few hours before an unclaimed free game on a watched platform ends. */
    var lastCallAlerts: Boolean
        get() = prefs.getBoolean("last_call_alerts", true)
        set(v) = prefs.edit().putBoolean("last_call_alerts", v).apply()

    /** Free-game ids we already sent a last-call alert for. */
    var lastCallSent: Set<String>
        get() = prefs.getStringSet("last_call_sent", null)?.toSet().orEmpty()
        set(v) = prefs.edit().putStringSet("last_call_sent", v).apply()

    /** Alert when a watched game's price drops to its target or lowest ever. */
    var priceAlerts: Boolean
        get() = prefs.getBoolean("price_alerts", true)
        set(v) = prefs.edit().putBoolean("price_alerts", v).apply()

    /** "auto" (from the phone's region) or an ISO currency code like "INR". */
    var currency: String
        get() = prefs.getString("currency", "auto") ?: "auto"
        set(v) = prefs.edit().putString("currency", v).apply()

    /** Cached exchange rates from US dollars, as "CODE=rate;CODE=rate". */
    var usdRates: Map<String, Double>
        get() = prefs.getString("usd_rates", "").orEmpty().split(';').mapNotNull {
            val (k, v) = it.split('=').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
            v.toDoubleOrNull()?.let { r -> k to r }
        }.toMap()
        set(v) = prefs.edit()
            .putString("usd_rates", v.entries.joinToString(";") { "${it.key}=${it.value}" })
            .putLong("usd_rates_at", System.currentTimeMillis())
            .apply()

    val usdRatesAt: Long get() = prefs.getLong("usd_rates_at", 0)

    /** The Steam profile the wishlist was last imported from. */
    var steamProfile: String?
        get() = prefs.getString("steam_profile", null)
        set(v) = prefs.edit().putString("steam_profile", v).apply()

    /** The user's own IsThereAnyDeal API key, for full price history. Blank when not set. */
    var itadKey: String
        get() = prefs.getString("itad_key", "").orEmpty()
        set(v) = prefs.edit().putString("itad_key", v.trim()).apply()

    /** The welcome page has been read and accepted (shown once, on first launch). */
    var acknowledged: Boolean
        get() = prefs.getBoolean("acknowledged", false)
        set(v) = prefs.edit().putBoolean("acknowledged", v).apply()
}
