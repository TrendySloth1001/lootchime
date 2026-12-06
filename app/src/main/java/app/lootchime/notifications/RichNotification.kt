package app.lootchime.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import androidx.annotation.WorkerThread
import androidx.core.content.ContextCompat
import app.lootchime.R
import app.lootchime.data.local.AppSettings
import app.lootchime.ui.components.DisplayCurrency
import app.lootchime.ui.components.Logos
import app.lootchime.ui.components.convertPrice
import app.lootchime.ui.components.localCurrencyCode
import coil.executeBlocking
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult

/**
 * Game alerts that look like the app: the store's logo as the icon, the game's artwork as a
 * banner when expanded, and the price with the old one struck through and the discount.
 */
object RichNotification {

    class Content(
        val channel: String,
        val channelName: String,
        /** Same key, same notification: a newer alert for it replaces the old one. */
        val key: String,
        val title: String,
        val text: CharSequence,
        /** Shown in the header beside the app name, e.g. "Epic Games Store". */
        val storeLabel: String?,
        /** The store or platform whose logo becomes the icon, e.g. "Steam". */
        val store: String?,
        /** Artwork to try for the banner, best first; the first that loads is used. */
        val imageUrls: List<String>,
        val url: String,
        val actionLabel: String,
        /** A logo image for stores the app has no logo of its own for (CheapShark's store logos). */
        val storeLogoUrl: String? = null,
    )

    /** Downloads the banner, so call it off the main thread. */
    @WorkerThread
    fun post(context: Context, c: Content) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(c.channel) == null) {
            nm.createNotificationChannel(NotificationChannel(c.channel, c.channelName, NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            context, c.key.hashCode(),
            Intent(Intent.ACTION_VIEW, Uri.parse(c.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(context, c.channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(BRAND_GOLD)
            .setContentTitle(c.title)
            .setContentText(c.text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(
                Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_notification), c.actionLabel, open).build(),
            )
        c.storeLabel?.let(builder::setSubText)
        storeBadge(context, c.store, c.storeLogoUrl)?.let { builder.setLargeIcon(it) }

        val banner = c.imageUrls.distinct().firstNotNullOfOrNull { banner(context, it) }
        if (banner != null) {
            builder.setStyle(Notification.BigPictureStyle().bigPicture(banner).setSummaryText(c.text))
        } else {
            builder.setStyle(Notification.BigTextStyle().bigText(c.text))
        }
        nm.notify(c.key.hashCode(), builder.build())
    }

    /** "Free now · ₹1,674 · −100%", with the old price struck through. */
    fun priceLine(lead: String, now: String?, was: String?, percent: Int?, tail: String? = null): CharSequence {
        val s = SpannableStringBuilder()
        s.append(lead, StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        now?.let { s.append("  ").append(it, StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        was?.let { s.append("  ").append(it, StrikethroughSpan(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        percent?.takeIf { it > 0 }?.let { s.append("  −$it%") }
        tail?.let { s.append("  ·  ").append(it) }
        return s
    }

    /** Converts a store's "$19.99" into the currency picked in Settings, as the app does. */
    fun money(context: Context, price: String?): String? {
        if (price.isNullOrBlank() || price == "N/A") return null
        val settings = AppSettings(context)
        val code = settings.currency.let { if (it == "auto") localCurrencyCode() else it }
        val currency = settings.usdRates[code]?.let { DisplayCurrency(code, it) }
        return convertPrice(price, currency)
    }

    private fun banner(context: Context, url: String): Bitmap? = load(context, url, 1200, 675)

    private fun load(context: Context, url: String, w: Int, h: Int): Bitmap? = runCatching {
        val request = ImageRequest.Builder(context).data(url).size(w, h).allowHardware(false).build()
        val result = context.imageLoader.executeBlocking(request) as? SuccessResult
        (result?.drawable as? BitmapDrawable)?.bitmap
    }.getOrNull()

    /**
     * The store's white logo on its brand colour, in a circle, like the app's store marks. Stores
     * the app has no logo for get their [logoUrl] image on a dark circle instead.
     */
    private fun storeBadge(context: Context, store: String?, logoUrl: String?): Bitmap? {
        val size = 192
        val logo = store?.let { Logos.platform(it) }
        if (logo == null) {
            val image = logoUrl?.let { load(context, it, 256, 256) } ?: return null
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF231A3C.toInt() })
            val inset = (size * 0.2f).toInt()
            canvas.drawBitmap(image, null, android.graphics.Rect(inset, inset, size - inset, size - inset), Paint(Paint.FILTER_BITMAP_FLAG))
            return bmp
        }
        val name = store.lowercase()
        val colors = BRAND_COLORS.entries.firstOrNull { it.key in name }?.value ?: intArrayOf(0xFF3A1E8C.toInt(), 0xFF5B2EE0.toInt())
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            if (colors.size > 1) {
                shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), colors, null, Shader.TileMode.CLAMP)
            } else {
                color = colors[0]
            }
        }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        val drawable = ContextCompat.getDrawable(context, logo)?.mutate() ?: return bmp
        drawable.setTint(0xFFFFFFFF.toInt())
        val inset = (size * 0.21f).toInt()
        drawable.setBounds(inset, inset, size - inset, size - inset)
        drawable.draw(canvas)
        return bmp
    }

    private const val BRAND_GOLD = 0xFFFFC94D.toInt()

    /** The same colours as the store marks inside the app. */
    private val BRAND_COLORS = linkedMapOf(
        "steam" to intArrayOf(0xFF111D2E.toInt(), 0xFF1B6FA8.toInt()),
        "epic" to intArrayOf(0xFF2A2A2A.toInt()),
        "gog" to intArrayOf(0xFF5C2D91.toInt(), 0xFF9C3AAB.toInt()),
        "playstation" to intArrayOf(0xFF0070D1.toInt()),
        "xbox" to intArrayOf(0xFF107C10.toInt()),
        "switch" to intArrayOf(0xFFE60012.toInt()),
        "nintendo" to intArrayOf(0xFFE60012.toInt()),
        "humble" to intArrayOf(0xFFCC2929.toInt()),
        "itch" to intArrayOf(0xFFFA5C5C.toInt()),
        "ubisoft" to intArrayOf(0xFF0070FF.toInt()),
        "google play" to intArrayOf(0xFF01875F.toInt()),
    )
}
