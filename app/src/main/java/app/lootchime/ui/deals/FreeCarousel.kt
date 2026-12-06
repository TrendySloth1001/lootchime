package app.lootchime.ui.deals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.Offer
import app.lootchime.data.model.PlatformGroups
import app.lootchime.ui.components.BrandMark
import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.Icon
import app.lootchime.ui.components.money
import app.lootchime.ui.components.timingText
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue

/** Whole games free to keep right now, the best-known stores first, then the priciest. */
fun topFreeGames(free: List<Offer>, max: Int = 8): List<Offer> {
    val now = System.currentTimeMillis()
    val storeRank = listOf("Epic", "Steam", "GOG")
    return free
        .filter { !it.upcoming && !it.isLoot && (it.endMillis == null || it.endMillis > now) }
        .distinctBy { it.title.lowercase() }
        .sortedWith(
            compareBy<Offer> { o -> o.groups.minOfOrNull { g -> storeRank.indexOf(g).let { if (it < 0) 9 else it } } ?: 9 }
                .thenByDescending { o -> o.normalPrice?.filter { it.isDigit() || it == '.' }?.toDoubleOrNull() ?: 0.0 },
        )
        .take(max)
}

/**
 * "Free right now": a swipeable row of the top free games that moves on by itself every few
 * seconds while nobody is touching it. The next card peeks in from the side.
 */
@Composable
fun FreeCarousel(games: List<Offer>, onOpen: (Offer) -> Unit, modifier: Modifier = Modifier) {
    if (games.isEmpty()) return
    val pager = rememberPagerState { games.size }
    LaunchedEffect(games.size) {
        if (games.size < 2) return@LaunchedEffect
        while (true) {
            delay(5_000)
            // Wait for any swipe to finish, then move on.
            while (pager.isScrollInProgress) delay(500)
            pager.animateScrollToPage((pager.currentPage + 1) % games.size)
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 28.dp)) {
            Icon(HugeIcons.Gift, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Free right now", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${games.size} games", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { i ->
            val o = games[i]
            val offset = ((pager.currentPage - i) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
            FreeCard(
                o,
                onClick = { onOpen(o) },
                modifier = Modifier.graphicsLayer {
                    // The cards beside the current one sit a little smaller and dimmer.
                    val s = 1f - 0.06f * offset
                    scaleX = s
                    scaleY = s
                    alpha = 1f - 0.35f * offset
                },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
            repeat(games.size) { i ->
                val on = i == pager.currentPage
                val w by animateDpAsState(if (on) 20.dp else 6.dp, label = "dot")
                val c by animateColorAsState(
                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                    label = "dotColor",
                )
                Box(Modifier.height(6.dp).width(w).clip(CircleShape).background(c))
            }
        }
    }
}

@Composable
private fun FreeCard(o: Offer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = o.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f))),
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                Icon(HugeIcons.Gift, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("FREE", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text(
                cleanTitle(o.title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val store = storeOf(o)
                if (store != null) {
                    BrandMark(store, 20.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    listOfNotNull(store?.let(::storeLabel) ?: o.platforms.firstOrNull(), timingText(context, o)).joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                o.normalPrice?.takeIf { it.isNotBlank() && it != "N/A" }?.let {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        money(it),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.6f),
                        textDecoration = TextDecoration.LineThrough,
                    )
                }
            }
        }
    }
}

/** GamerPower titles end in the store's name, e.g. "Strange Antiquities (Epic Games)". */
private val STORE_SUFFIX = Regex("\\s*\\((Epic Games|Epic|Steam|GOG|GOG\\.com|Itch\\.io|Ubisoft|EA App|Origin|IndieGala|Fanatical|Humble[^)]*|Prime Gaming|Amazon[^)]*|Stove|Microsoft Store|Battle\\.net|Rockstar[^)]*)[^)]*\\)(\\s+(Key|Giveaway))?\\s*$", RegexOption.IGNORE_CASE)

internal fun cleanTitle(t: String) = t.replace(STORE_SUFFIX, "")

/** The store a free game is on, as a logo name, or null when there's no logo for it. */
internal fun storeOf(o: Offer): String? {
    o.groups.firstOrNull { it != "Other PC" && it != "Mobile" }?.let { return it }
    val hint = (STORE_SUFFIX.find(o.title)?.groupValues?.get(1) ?: o.url).lowercase()
    return when {
        "epic" in hint -> "Epic"
        "steam" in hint -> "Steam"
        "gog" in hint -> "GOG"
        else -> null
    }
}

internal fun storeLabel(group: String) = when (group) {
    "Epic" -> "Epic Games Store"
    else -> group
}
