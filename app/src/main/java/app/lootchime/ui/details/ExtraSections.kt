@file:OptIn(ExperimentalLayoutApi::class)

package app.lootchime.ui.details

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawBehind
import app.lootchime.ui.components.BrandMark
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import app.lootchime.ui.components.HugeIcons
import android.net.Uri
import android.os.Build
import android.text.format.DateUtils
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.DeckStatus
import app.lootchime.data.model.GameExtras
import app.lootchime.data.model.NewsItem
import app.lootchime.data.model.Review
import app.lootchime.data.model.ReviewComment
import app.lootchime.data.remote.SteamExtrasApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.GroupedListItem
import app.lootchime.ui.components.Icon
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.NumberFormat

// The page backdrop

/**
 * The game's gallery as the page background: each picture slowly drifts and zooms, and they
 * crossfade every few seconds. As the page scrolls ([scrolled], 0..1) it blurs and darkens so the
 * sections on top stay readable.
 */
@Composable
fun GalleryBackdrop(images: List<String>, scrolled: Float, modifier: Modifier = Modifier) {
    val page = GroupedList.background
    var index by remember(images) { mutableIntStateOf(0) }
    LaunchedEffect(images) {
        if (images.size < 2) return@LaunchedEffect
        while (true) {
            delay(6_500)
            index = (index + 1) % images.size
        }
    }
    val drift = rememberInfiniteTransition(label = "drift")
    val zoom by drift.animateFloat(1.04f, 1.16f, infiniteRepeatable(tween(9_000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "zoom")
    val pan by drift.animateFloat(-1f, 1f, infiniteRepeatable(tween(13_000, easing = LinearEasing), RepeatMode.Reverse), label = "pan")

    Box(modifier.fillMaxSize().background(page)) {
        Crossfade(
            targetState = images.getOrNull(index),
            animationSpec = tween(1_400),
            label = "backdrop",
            modifier = Modifier
                .fillMaxSize()
                .then(if (Build.VERSION.SDK_INT >= 31 && scrolled > 0.05f) Modifier.blur((scrolled * 22).dp) else Modifier),
        ) { url ->
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan * size.width * 0.03f
                        },
                )
            }
        }
        // Dark at the top for the status bar, clear around the title, then a tint that keeps the
        // screenshot showing through behind the whole page.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.18f to Color.Black.copy(alpha = 0.05f),
                        0.45f to page.copy(alpha = 0.3f),
                        0.7f to page.copy(alpha = 0.62f),
                        1f to page.copy(alpha = 0.72f),
                    ),
                ),
        )
        // A little darker once reading starts, but the game stays visible.
        Box(Modifier.fillMaxSize().background(page.copy(alpha = 0.3f * scrolled)))
    }
}

// Quick facts under the action row

/** Pills with players online now, the Steam Deck rating and ProtonDB's Linux tier. */
fun LazyListScope.liveStatsSection(extras: GameExtras?) {
    val players = extras?.playersNow?.takeIf { it > 0 }
    val deck = extras?.deck
    if (players == null && deck == null) return
    item {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            players?.let { StatPill(HugeIcons.UserGroup, "${NumberFormat.getIntegerInstance().format(it)} playing now", live = true) }
            deck?.verdict?.let { StatPill(HugeIcons.GameController03, "Steam Deck ${it.label}", tone = deckTone(it)) }
            deck?.protonTier?.let { StatPill(HugeIcons.GameController03, "Linux: ${it.replaceFirstChar(Char::uppercase)}") }
        }
    }
}

@Composable
private fun deckTone(v: DeckStatus.Verdict): Color = when (v) {
    DeckStatus.Verdict.Verified -> Color(0xFF59BF40)
    DeckStatus.Verdict.Playable -> Color(0xFFE5B143)
    DeckStatus.Verdict.Unsupported -> MaterialTheme.colorScheme.error
}

@Composable
private fun StatPill(icon: ImageVector, text: String, live: Boolean = false, tone: Color? = null) {
    Surface(shape = RoundedCornerShape(50), color = GroupedList.itemColor) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
            if (live) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF4ADE80)))
                Spacer(Modifier.width(8.dp))
            }
            Icon(icon, contentDescription = null, tint = tone ?: MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

// Reviews

private val Positive = Color(0xFF5BD18B)
private val Negative = Color(0xFFE5636A)

/** Steam's own wording for the score, coloured the way Steam colours it. */
private fun scoreTone(share: Float): Color = when {
    share >= 0.7f -> Positive
    share >= 0.4f -> Color(0xFFE5B143)
    else -> Negative
}

/** The score at a glance, then the most helpful reviews in a row. */
fun LazyListScope.reviewsSection(extras: GameExtras?, onOpen: (String) -> Unit, onSeeAll: () -> Unit) {
    val reviews = extras?.reviews.orEmpty()
    if (reviews.isEmpty()) return
    item { SectionTitle("Player reviews", trailing = "See all", onClick = onSeeAll) }
    item { ReviewSummary(extras!!, Modifier.padding(horizontal = 16.dp)) }
    item {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(reviews.take(8)) { r ->
                ReviewCard(r, onOpen, Modifier.width(300.dp).height(330.dp), maxLines = 6, onClick = onSeeAll)
            }
        }
    }
}

@Composable
private fun ReviewSummary(e: GameExtras, modifier: Modifier = Modifier) {
    val up = e.positive ?: return
    val down = e.negative ?: 0
    val total = (up + down).takeIf { it > 0 } ?: return
    val share = up.toFloat() / total
    val tone = scoreTone(share)
    val fmt = NumberFormat.getIntegerInstance()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(shape = RoundedCornerShape(24.dp), color = GroupedList.itemColor, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScoreRing(share, tone, Modifier.size(76.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(e.reviewSummary ?: "Player score", style = MaterialTheme.typography.titleLarge, color = tone, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrandMark("Steam", 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("${fmt.format(total)} English reviews", style = MaterialTheme.typography.bodyMedium, color = muted)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(Modifier.weight(share.coerceAtLeast(0.001f)).fillMaxSize().clip(RoundedCornerShape(50)).background(Positive))
                if (down > 0) Box(Modifier.weight((1 - share).coerceAtLeast(0.001f)).fillMaxSize().clip(RoundedCornerShape(50)).background(Negative))
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(HugeIcons.ThumbsUp, contentDescription = null, tint = Positive, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(fmt.format(up), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.weight(1f))
                Text(fmt.format(down), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(6.dp))
                Icon(HugeIcons.ThumbsDown, contentDescription = null, tint = Negative, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** The positive share as a ring, the number in the middle; it fills in when first shown. */
@Composable
private fun ScoreRing(share: Float, tone: Color, modifier: Modifier = Modifier) {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(share) { fill.animateTo(share, tween(1_000, easing = FastOutSlowInEasing)) }
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2
            val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
            drawArc(tone, -90f, 360f * fill.value, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${(share * 100).toInt()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text("%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

@Composable
private fun ReviewerAvatar(r: Review, size: androidx.compose.ui.unit.Dp) {
    val initial = (r.authorName?.firstOrNull { it.isLetterOrDigit() } ?: 'S').uppercaseChar().toString()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
    ) {
        Text(initial, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        if (r.authorAvatar != null) {
            AsyncImage(r.authorAvatar, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun VerdictPill(recommended: Boolean) {
    val tone = if (recommended) Positive else Negative
    Surface(shape = RoundedCornerShape(50), color = tone.copy(alpha = 0.16f), contentColor = tone) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
            Icon(if (recommended) HugeIcons.ThumbsUp else HugeIcons.ThumbsDown, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(if (recommended) "Recommended" else "Not recommended", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ReviewTag(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Counter(icon: ImageVector, value: Int, description: String) {
    if (value <= 0) return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 14.dp)) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(compact(value), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 7808 → "7.8K". */
private fun compact(n: Int): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000f).replace(".0M", "M")
    n >= 10_000 -> "${n / 1_000}K"
    n >= 1_000 -> "%.1fK".format(n / 1_000f).replace(".0K", "K")
    else -> "$n"
}

/**
 * One review: who wrote it (name, avatar, how many reviews, hours played), the verdict, the text
 * as a quote, then helpful, funny and comment counts and a link to it on Steam.
 */
@Composable
private fun ReviewCard(
    r: Review,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    onClick: (() -> Unit)? = null,
) {
    val fmt = NumberFormat.getIntegerInstance()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val fixedHeight = maxLines != Int.MAX_VALUE
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = GroupedList.itemColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier.then(if (onClick != null) Modifier.clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick) else Modifier),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ReviewerAvatar(r, 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        r.authorName ?: "Steam player",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            "${fmt.format(r.hoursPlayed)} h on record",
                            r.authorReviews.takeIf { it > 0 }?.let { "$it review" + if (it == 1) "" else "s" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                VerdictPill(r.recommended)
                Spacer(Modifier.width(8.dp))
                Text(
                    DateUtils.formatDateTime(null, r.postedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row {
                Icon(HugeIcons.QuoteDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(r.text, style = MaterialTheme.typography.bodyMedium, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
            }
            val tags = buildList {
                if (r.hoursAtReview > 0) add(HugeIcons.Clock01 to "${fmt.format(r.hoursAtReview)} h at review")
                if (r.boughtOnSteam) add(HugeIcons.CheckmarkBadge01 to "Bought on Steam")
                if (r.onSteamDeck) add(HugeIcons.GameController03 to "Played on Steam Deck")
                if (r.freeCopy) add(HugeIcons.Gift to "Free copy")
                if (r.earlyAccess) add(HugeIcons.Rocket01 to "Early Access")
            }
            if (tags.isNotEmpty() && !fixedHeight) {
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { (icon, text) -> ReviewTag(icon, text) }
                }
            }
            if (fixedHeight) Spacer(Modifier.weight(1f)) else Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Counter(HugeIcons.ThumbsUp, r.helpfulVotes, "helpful")
                Counter(HugeIcons.Laughing, r.funnyVotes, "funny")
                Counter(HugeIcons.Comment01, r.comments, "comments")
                Spacer(Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .then(if (r.url != null) Modifier.clickable { onOpen(r.url) } else Modifier)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    BrandMark("Steam", 16.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("Steam", style = MaterialTheme.typography.labelMedium, color = muted)
                    if (r.url != null) {
                        Spacer(Modifier.width(2.dp))
                        Icon(HugeIcons.LinkSquare02, contentDescription = "Open on Steam", tint = muted, modifier = Modifier.size(14.dp))
                    }
                }
            }
            if (!fixedHeight && r.comments > 0 && r.steamId != null && r.appId != null) {
                ReviewComments(r, onOpen)
            }
        }
    }
}

/** The review's newest comments, loaded when the reader opens them. */
@Composable
private fun ReviewComments(r: Review, onOpen: (String) -> Unit) {
    var open by remember(r) { mutableStateOf(false) }
    var loaded by remember(r) { mutableStateOf<List<ReviewComment>?>(null) }
    var failed by remember(r) { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (open && loaded == null && !failed) {
        LaunchedEffect(r) {
            val got = withContext(Dispatchers.IO) { runCatching { SteamExtrasApi.comments(r.steamId!!, r.appId!!) }.getOrNull() }
            if (got == null) failed = true else loaded = got
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .clickable { open = !open }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(HugeIcons.BubbleChat, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (open) "Hide comments" else "Show comments (${compact(r.comments)})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(if (open) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
    }
    if (!open) return
    val list = loaded
    when {
        failed -> Text("Couldn't load the comments.", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(top = 10.dp))
        list == null -> Text("Loading comments…", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(top = 10.dp))
        list.isEmpty() -> Text("No comments to show.", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(top = 10.dp))
        else -> Column(Modifier.padding(top = 6.dp)) {
            Text("Newest first", style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.padding(vertical = 6.dp))
            list.forEachIndexed { i, c ->
                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 40.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)))
                CommentRow(c)
            }
            if (r.comments > list.size && r.url != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpen(r.url) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Text("All ${NumberFormat.getIntegerInstance().format(r.comments)} comments on Steam", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                    Icon(HugeIcons.LinkSquare02, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun CommentRow(c: ReviewComment) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.padding(vertical = 10.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
        ) {
            Text((c.author.firstOrNull { it.isLetterOrDigit() } ?: 'S').uppercaseChar().toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            if (c.avatar != null) AsyncImage(c.avatar, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.author, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (c.postedAt > 0) {
                    Text(
                        " · " + DateUtils.getRelativeTimeSpanString(c.postedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(c.text, style = MaterialTheme.typography.bodySmall, maxLines = 8, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Every review we loaded, full length, with all the reviewer's details. */
@Composable
fun ReviewsPage(title: String, extras: GameExtras, onOpen: (String) -> Unit, onBack: () -> Unit) {
    SubPage("Player reviews", title, onBack) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ReviewSummary(extras, Modifier.padding(bottom = 4.dp)) }
            items(extras.reviews) { ReviewCard(it, onOpen) }
            item {
                Text(
                    "The most helpful English reviews on Steam. Names and avatars are from each reviewer's public Steam profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
    }
}

// Online videos

/** Buttons that open YouTube searches for the game's trailer, gameplay and reviews. */
fun LazyListScope.watchOnlineSection(title: String, onOpen: (String) -> Unit) {
    if (title.isBlank()) return
    val searches = listOf(
        Triple("Trailers", HugeIcons.PlayCircle, "official trailer") to "Official and launch trailers",
        Triple("Gameplay", HugeIcons.Video01, "gameplay") to "See it played, start to finish",
        Triple("Video reviews", HugeIcons.MessageEdit01, "review") to "Is it worth it? Critics weigh in",
        Triple("Tips & guides", HugeIcons.Tv01, "beginner guide") to "Walkthroughs and beginner tips",
    )
    item { SectionTitle("Watch online") }
    itemsIndexed(searches) { i, (s, sub) ->
        val (label, icon, q) = s
        GroupedListItem(
            index = i, count = searches.size,
            modifier = Modifier.padding(horizontal = 16.dp),
            headline = { Text(label, fontWeight = FontWeight.SemiBold) },
            supporting = { Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leading = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(YouTubeRed.copy(alpha = 0.16f)),
                ) { Icon(icon, contentDescription = null, tint = YouTubeRed, modifier = Modifier.size(22.dp)) }
            },
            trailing = { Icon(HugeIcons.LinkSquare02, contentDescription = "Open on YouTube", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
            onClick = { onOpen("https://www.youtube.com/results?search_query=" + Uri.encode("$title $q")) },
        )
    }
}

private val YouTubeRed = Color(0xFFFF4E45)

// News

/** What kind of post it is, with its icon and colour. */
private data class NewsKind(val label: String, val icon: ImageVector, val tone: Color)

private fun kindOf(n: NewsItem): NewsKind = when {
    n.patchNotes -> NewsKind("Patch notes", HugeIcons.Wrench01, Color(0xFF4FD1C5))
    n.official -> NewsKind("Announcement", HugeIcons.Megaphone01, Color(0xFFE5B143))
    else -> NewsKind("News", HugeIcons.News01, Color(0xFF7AA7FF))
}

/** "Steam" for the developer's own posts, else the site's name. */
private fun sourceName(n: NewsItem) = if (n.official) "Official" else n.source.ifBlank { "News" }

@Composable
private fun KindPill(k: NewsKind, onImage: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (onImage) Color.Black.copy(alpha = 0.55f) else k.tone.copy(alpha = 0.16f),
        contentColor = k.tone,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
            Icon(k.icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(k.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

/** The source's mark: Steam's logo for official posts, a lettered badge for news sites. */
@Composable
private fun SourceMark(n: NewsItem, size: androidx.compose.ui.unit.Dp) {
    if (n.official) {
        BrandMark("Steam", size)
        return
    }
    val name = n.source.ifBlank { "News" }
    val hue = (name.hashCode() and 0xFFFFFF).let { ((it % 360) + 360) % 360 }.toFloat()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.hsv(hue, 0.45f, 0.55f)),
    ) {
        Text(name.first { it.isLetterOrDigit() }.uppercase(), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun NewsMeta(n: NewsItem, color: Color, showSource: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showSource) {
            SourceMark(n, 18.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            listOfNotNull(
                sourceName(n).takeIf { showSource },
                n.author?.takeIf { showSource && n.official },
                DateUtils.getRelativeTimeSpanString(n.postedAt).toString(),
                "${n.readMinutes} min read",
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The newest post: its picture filling the card, the kind on top, the headline over a fade. */
@Composable
private fun FeaturedNews(n: NewsItem, fallbackImage: String?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = GroupedList.itemColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable(onClick = onClick),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                NewsImage(n, fallbackImage, Modifier.fillMaxSize())
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))),
                )
                Row(Modifier.padding(14.dp)) {
                    KindPill(kindOf(n), onImage = true)
                }
                Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Text(
                        n.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    NewsMeta(n, Color.White.copy(alpha = 0.8f))
                }
            }
            if (n.summary.isNotBlank()) {
                Text(
                    n.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp),
                )
            }
            ReadOn(n, Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp))
        }
    }
}

/** The post's picture; some sites refuse to serve theirs to apps, so a failed one shows the game's art. */
@Composable
private fun NewsImage(n: NewsItem, fallbackImage: String?, modifier: Modifier) {
    var model by remember(n.image, fallbackImage) { mutableStateOf(n.image ?: fallbackImage) }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onError = { if (fallbackImage != null && model != fallbackImage) model = fallbackImage },
        modifier = modifier,
    )
}

/** "Read on Rock, Paper, Shotgun ↗" */
@Composable
private fun ReadOn(n: NewsItem, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(
            "Read on " + if (n.official) "Steam" else n.source.ifBlank { "the web" },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(4.dp))
        Icon(HugeIcons.LinkSquare02, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
    }
}

/** A compact row: thumbnail, kind and time, headline, source. */
@Composable
private fun NewsRow(n: NewsItem, fallbackImage: String?, showDivider: Boolean, onClick: () -> Unit) {
    val k = kindOf(n)
    val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .drawBehind {
                if (showDivider) drawLine(divider, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 1.dp.toPx())
            }
            .padding(vertical = 14.dp),
    ) {
        NewsImage(
            n, fallbackImage,
            Modifier
                .width(104.dp)
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(k.icon, contentDescription = null, tint = k.tone, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    k.label + " · " + DateUtils.getRelativeTimeSpanString(n.postedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = k.tone,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceMark(n, 14.dp)
                Spacer(Modifier.width(5.dp))
                Text(
                    sourceName(n) + " · ${n.readMinutes} min read",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The newest post as a large card, then the next few as compact rows. */
fun LazyListScope.newsSection(extras: GameExtras?, fallbackImage: String?, onOpen: (String) -> Unit, onSeeAll: () -> Unit) {
    val news = extras?.news.orEmpty()
    if (news.isEmpty()) return
    item { SectionTitle("Latest updates", trailing = "See all", onClick = onSeeAll) }
    item { FeaturedNews(news.first(), fallbackImage, Modifier.padding(horizontal = 16.dp)) { onOpen(news.first().url) } }
    val rest = news.drop(1).take(3)
    if (rest.isNotEmpty()) item {
        Column(Modifier.padding(horizontal = 16.dp).padding(top = 4.dp)) {
            rest.forEachIndexed { i, n -> NewsRow(n, fallbackImage, showDivider = i < rest.lastIndex) { onOpen(n.url) } }
        }
    }
}

/** All recent news and patch notes, each with its picture, summary and source. */
@Composable
fun NewsPage(title: String, extras: GameExtras, fallbackImage: String?, onOpen: (String) -> Unit, onBack: () -> Unit) {
    SubPage("Latest updates", title, onBack) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(extras.news) { n -> FeaturedNews(n, fallbackImage) { onOpen(n.url) } }
            item {
                Text(
                    "From the game's Steam news feed: the developer's announcements and patch notes, and stories from news sites.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
    }
}

// Similar games

/** Steam's "more like this", as a row of capsules that open the game here. */
fun LazyListScope.similarSection(extras: GameExtras?, onOpenSimilar: (appId: String, image: String) -> Unit) {
    val similar = extras?.similar.orEmpty()
    if (similar.isEmpty()) return
    item { SectionTitle("More like this") }
    item {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(similar) { g ->
                AsyncImage(
                    model = g.image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(220.dp)
                        .aspectRatio(616f / 353f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onOpenSimilar(g.appId, g.image) },
                )
            }
        }
    }
}
