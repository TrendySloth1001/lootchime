package app.lootchime.ui

/**
 * Something fetched from the network, plus whether a fetch is running and how the last one failed.
 * [savedAt] is when [data] was fetched; it's older than now when we're showing the offline copy.
 */
data class Loadable<T>(
    val data: T,
    val loading: Boolean = false,
    val error: String? = null,
    val savedAt: Long? = null,
)
