package app.lootchime.ui.components

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lootchime.R
import coil.compose.AsyncImage

/** Brand logos for platforms (Simple Icons, CC0) and stores (CheapShark). */
object Logos {
    @DrawableRes
    fun platform(name: String): Int? {
        val s = name.lowercase()
        return when {
            "google play" in s || "play store" in s -> R.drawable.logo_googleplay
            "windows" in s -> R.drawable.logo_windows
            "macos" in s || s == "mac" || "ios" in s || "apple" in s -> R.drawable.logo_apple
            "linux" in s -> R.drawable.logo_linux
            "steam" in s -> R.drawable.logo_steam
            "gog" in s -> R.drawable.logo_gog
            "epic" in s -> R.drawable.logo_epic
            "playstation" in s || s.startsWith("ps") -> R.drawable.logo_playstation
            "xbox" in s -> R.drawable.logo_xbox
            "switch" in s || "nintendo" in s -> R.drawable.logo_switch
            "itch" in s -> R.drawable.logo_itch
            "android" in s -> R.drawable.logo_android
            "humble" in s -> R.drawable.logo_humble
            "ubisoft" in s || "uplay" in s -> R.drawable.logo_ubisoft
            else -> null
        }
    }

    /** CheapShark's 256 px logo for a store id ("1" = Steam). */
    fun store(storeId: String?): String? =
        storeId?.toIntOrNull()?.let { "https://www.cheapshark.com/img/stores/logos/${it - 1}.png" }
}

/** A platform's logo, or [fallback] when there isn't one. Tinted like an icon. */
@Composable
fun PlatformMark(
    name: String,
    fallback: ImageVector,
    modifier: Modifier = Modifier.size(18.dp),
    tint: Color = LocalContentColor.current,
) {
    val logo = Logos.platform(name)
    Icon(
        painter = if (logo != null) painterResource(logo) else rememberVectorPainter(fallback),
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}

/** A store's full-colour logo, or a storefront icon if it can't be loaded. */
@Composable
fun StoreLogo(storeId: String?, size: Dp, fallback: ImageVector = HugeIcons.Store01) {
    val url = Logos.store(storeId)
    var failed by remember(url) { mutableStateOf(url == null) }
    if (failed) {
        Icon(fallback, contentDescription = null, modifier = Modifier.size(size))
    } else {
        AsyncImage(
            model = url,
            contentDescription = null,
            onError = { failed = true },
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size / 4)),
        )
    }
}

/** Brand colours for store and console marks, as each company shows its own logo. */
private fun brandBrush(name: String): Brush? {
    val s = name.lowercase()
    return when {
        "steam" in s -> Brush.linearGradient(listOf(Color(0xFF111D2E), Color(0xFF1B6FA8)))
        "epic" in s -> SolidColor(Color(0xFF2A2A2A))
        "gog" in s -> Brush.linearGradient(listOf(Color(0xFF5C2D91), Color(0xFF9C3AAB)))
        "playstation" in s || s.startsWith("ps") -> SolidColor(Color(0xFF0070D1))
        "xbox" in s -> SolidColor(Color(0xFF107C10))
        "switch" in s || "nintendo" in s -> SolidColor(Color(0xFFE60012))
        else -> null
    }
}

/**
 * A store or console logo in its real colours: the white mark on the brand's colour in a circle.
 * Names with no brand colour fall back to the plain [PlatformMark].
 */
@Composable
fun BrandMark(name: String, size: Dp, fallback: ImageVector = HugeIcons.Store01) {
    val brush = brandBrush(name)
    val logo = Logos.platform(name)
    if (brush == null || logo == null) {
        PlatformMark(name, fallback, Modifier.size(size))
        return
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(brush),
    ) {
        androidx.compose.material3.Icon(
            painterResource(logo),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.58f),
        )
    }
}
