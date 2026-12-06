package app.lootchime.data.remote

import java.net.HttpURLConnection
import java.net.URL

/** Minimal blocking HTTP client. Call it from a background dispatcher. */
object Http {
    // CheapShark rejects requests without a descriptive User-Agent.
    private const val USER_AGENT = "LootChime/1.1 (Android; personal hobby app)"

    fun get(url: String): String = getWithHeaders(url).first

    /** The body plus the response headers (names lower-cased). */
    fun getWithHeaders(url: String): Pair<String, Map<String, String>> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.setRequestProperty("Accept", "application/json")
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw RuntimeException("HTTP $code from ${URL(url).host}")
            val headers = conn.headerFields.entries
                .filter { it.key != null }
                .associate { it.key.lowercase() to it.value.joinToString(",") }
            return conn.inputStream.bufferedReader().use { it.readText() } to headers
        } finally {
            conn.disconnect()
        }
    }

    /** Posts a form ([body] already URL-encoded) and returns the response body. */
    fun post(url: String, body: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        try {
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            if (code !in 200..299) throw RuntimeException("HTTP $code from ${URL(url).host}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** Follows redirects (up to 5) and returns where a link really goes, or the link itself on failure. */
    fun finalUrl(url: String): String {
        var current = url
        repeat(5) {
            val conn = runCatching { URL(current).openConnection() as HttpURLConnection }.getOrNull() ?: return current
            try {
                conn.instanceFollowRedirects = false
                conn.requestMethod = "HEAD"
                conn.connectTimeout = 8_000
                conn.readTimeout = 8_000
                conn.setRequestProperty("User-Agent", USER_AGENT)
                val code = runCatching { conn.responseCode }.getOrNull() ?: return current
                if (code !in 300..399) return current
                val next = conn.getHeaderField("Location") ?: return current
                current = URL(URL(current), next).toString()
            } finally {
                conn.disconnect()
            }
        }
        return current
    }
}
