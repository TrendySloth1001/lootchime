package app.lootchime.ui.components

import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.lootchime.data.model.parseUsd
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** The currency prices are shown in, and how many of it one US dollar buys. */
data class DisplayCurrency(val code: String, val perUsd: Double)

/** Null means show prices as the stores give them (US dollars). */
val LocalCurrency = staticCompositionLocalOf<DisplayCurrency?> { null }

/** "$19.99" in the user's currency, e.g. "₹1,861". Anything that isn't a dollar price is left as is. */
@Composable
fun money(price: String): String = convertPrice(price, LocalCurrency.current)

@Composable
fun moneyUsd(usd: Double): String = convertPrice(app.lootchime.data.model.usd(usd), LocalCurrency.current)

fun convertPrice(price: String, currency: DisplayCurrency?): String {
    if (currency == null || !price.trim().startsWith("$")) return price
    val usd = parseUsd(price) ?: return price
    if (usd == 0.0) return price
    val value = usd * currency.perUsd
    val fmt = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
        this.currency = Currency.getInstance(currency.code)
        // Big numbers read better without cents: ₹1,861 rather than ₹1,860.94.
        if (value >= 100) maximumFractionDigits = 0
    }
    return fmt.format(value)
}

/**
 * Where the phone is, as an ISO country code like "IN". The SIM's country comes first, then the
 * mobile network's, then the language setting, because many phones run English (UK) or
 * English (US) wherever they are.
 */
object Region {
    var country: String = Locale.getDefault().country
        private set

    fun detect(context: Context) {
        val tm = context.getSystemService(TelephonyManager::class.java)
        country = listOfNotNull(tm?.simCountryIso, tm?.networkCountryIso, Locale.getDefault().country)
            .map { it.trim().uppercase() }
            .firstOrNull { it.length == 2 }
            ?: "US"
    }
}

/** The phone's own currency, from its region. */
fun localCurrencyCode(): String =
    runCatching { Currency.getInstance(Locale("", Region.country)).currencyCode }.getOrDefault("USD")
