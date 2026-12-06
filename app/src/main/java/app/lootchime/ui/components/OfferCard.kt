package app.lootchime.ui.components

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.Offer
import app.lootchime.data.model.OfferKind
import coil.compose.AsyncImage

/**
 * A game as its own card. Big artwork with the discount, countdown and remind button on it fades
 * into the card, so the title and price sit on the bottom of the picture.
 * [index] and [count] give its place in the list, for the spacing between cards.
 */
@Composable
fun OfferCard(
    o: Offer,
    index: Int,
    count: Int,
    onOpen: () -> Unit,
    onRemind: () -> Unit,
    modifier: Modifier = Modifier,
    claimed: Boolean = false,
) {
    val card = GroupedList.itemColor
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, label = "press")
    Surface(
        onClick = onOpen,
        interactionSource = interaction,
        shape = RoundedCornerShape(28.dp),
        color = card,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = if (index < count - 1) 14.dp else 0.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        BoxWithConstraints {
            val imageHeight = maxWidth * 9f / 16f
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(imageHeight)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                CardArtwork(o)
                // Darken the top for the chips, and melt the bottom into the card.
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.3f),
                                0.25f to Color.Transparent,
                                0.5f to Color.Transparent,
                                0.78f to card.copy(alpha = 0.85f),
                                1f to card,
                            )
                        ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                ) {
                    DealBadge(o)
                    if (claimed) ClaimedChip() else Countdown(o)
                }
                GlassButton(onClick = onRemind, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)) {
                    Icon(HugeIcons.BellPlus, contentDescription = "Remind me", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = imageHeight - 54.dp, bottom = 16.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        cleanTitle(o.title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Source(o, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.width(12.dp))
                Price(o)
            }
        }
    }
}

/**
 * The game's artwork. Falls back to the smaller image if the big one is missing, and shows
 * small images uncropped over a blurred copy instead of stretching them.
 */
@Composable
private fun BoxScope.CardArtwork(o: Offer) {
    var model by remember(o.id) { mutableStateOf(o.imageUrl ?: o.fallbackImageUrl) }
    var small by remember(model) { mutableStateOf(false) }
    if (small) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(24.dp) else Modifier)
                .graphicsLayer { alpha = 0.7f },
        )
    }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = if (small) ContentScale.Fit else ContentScale.Crop,
        onSuccess = { small = it.painter.intrinsicSize.width < 360f },
        onError = { if (model != o.fallbackImageUrl && o.fallbackImageUrl != null) model = o.fallbackImageUrl },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun DealBadge(o: Offer, modifier: Modifier = Modifier) {
    val pct = o.savingsPercent ?: 0
    val text = when {
        o.kind == OfferKind.FREE || o.salePrice == "Free" -> "FREE"
        pct > 0 -> "−$pct%"
        else -> return
    }
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
        )
    }
}

/** "Ends in 2d 4h" / "Starts in 3d" on dark glass; red when under a day is left. */
@Composable
private fun Countdown(o: Offer) {
    val now = System.currentTimeMillis()
    val (label, left) = when {
        o.upcoming -> "Starts in" to o.startMillis!! - now
        o.endMillis != null && o.endMillis > now -> "Ends in" to o.endMillis - now
        else -> return
    }
    val urgent = !o.upcoming && left < DAY
    GlassChip(HugeIcons.Clock01, "$label ${duration(left)}", if (urgent) Color(0xE6D93A3A) else Color.Black.copy(alpha = 0.5f))
}

@Composable
private fun ClaimedChip() = GlassChip(HugeIcons.CheckmarkCircle02, "Claimed", Color(0xE62E7D32))

@Composable
private fun GlassChip(icon: ImageVector, text: String, background: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun GlassButton(onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.38f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
    ) { content() }
}

/** Store logo (deals) or platform logos (free games), then a short label. */
@Composable
private fun Source(o: Offer, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (o.kind == OfferKind.DEAL) {
            StoreLogo(o.storeId, 18.dp)
        } else {
            val marks = o.platforms.filter { Logos.platform(it) != null }.distinctBy { Logos.platform(it) }.take(3)
            if (marks.isEmpty()) PlatformMark("", HugeIcons.Computer, Modifier.size(16.dp), muted)
            marks.forEach { PlatformMark(it, HugeIcons.Computer, Modifier.size(16.dp), muted) }
        }
        Text(
            if (o.kind == OfferKind.DEAL) o.source else o.platforms.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        o.steamRatingPercent?.let {
            Text("·", color = muted, style = MaterialTheme.typography.bodySmall)
            Icon(HugeIcons.ThumbsUp, contentDescription = null, tint = muted, modifier = Modifier.size(13.dp))
            Text("$it%", style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

@Composable
private fun Price(o: Offer) {
    Column(horizontalAlignment = Alignment.End) {
        o.normalPrice?.takeIf { it != o.salePrice }?.let {
            Text(
                money(it),
                style = MaterialTheme.typography.bodySmall,
                textDecoration = TextDecoration.LineThrough,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        o.salePrice?.let {
            Text(money(it), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

private val StoreSuffix = Regex(
    "\\s*[(\\[](steam|epic|epic games( store)?|gog|itch\\.?io|ubisoft|ea app|origin|pc|drm-free|indiegala|" +
        "xbox|playstation|ps4|ps5|switch|android|ios|prime gaming|battle\\.net)[)\\]]\\s*$",
    RegexOption.IGNORE_CASE,
)

/** Drops store tags like "(itch.io)" or "(Steam)" from giveaway titles; the card shows the store already. */
fun cleanTitle(title: String): String = title.replace(StoreSuffix, "").ifBlank { title }
