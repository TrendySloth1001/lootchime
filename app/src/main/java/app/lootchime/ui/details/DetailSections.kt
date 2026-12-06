@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.lootchime.ui.details

import app.lootchime.ui.components.HugeIcons
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import app.lootchime.ui.components.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.GameDetails
import app.lootchime.data.model.Offer
import app.lootchime.data.model.OfferKind
import app.lootchime.data.model.Video
import app.lootchime.ui.components.GroupedItem
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.GroupedListItem
import app.lootchime.ui.components.PlatformMark
import app.lootchime.ui.components.StoreLogo
import app.lootchime.ui.components.money
import coil.compose.AsyncImage
import java.text.NumberFormat
import java.util.Date

fun LazyListScope.ratingsSection(d: GameDetails) {
    if (d.steamRatingText == null && d.metacriticScore == null && d.ageRating == null) return
    item { SectionTitle("Ratings") }
    item {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = GroupedList.itemColor,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Row(Modifier.height(IntrinsicSize.Min).padding(vertical = 16.dp)) {
                val cells = buildList<@Composable RowScope.() -> Unit> {
                    if (d.steamRatingText != null) add {
                        RatingCell(
                            value = d.steamRatingPercent?.let { "$it%" } ?: "—",
                            label = d.steamRatingText,
                            sub = d.steamRatingCount?.let { "${NumberFormat.getIntegerInstance().format(it)} reviews" } ?: "Steam",
                            icon = HugeIcons.ThumbsUp,
                        )
                    }
                    d.metacriticScore?.let { score ->
                        add {
                            RatingCell(
                                value = "$score",
                                label = "Metacritic",
                                sub = when { score >= 75 -> "Favorable"; score >= 50 -> "Mixed"; else -> "Unfavorable" },
                                badge = when { score >= 75 -> Color(0xFF2E7D32); score >= 50 -> Color(0xFFE6A100); else -> Color(0xFFC62828) },
                            )
                        }
                    }
                    d.ageRating?.let { age -> add { RatingCell(value = age, label = "Age rating", sub = null) } }
                }
                cells.forEachIndexed { i, cell ->
                    if (i > 0) {
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    cell()
                }
            }
        }
    }
    d.contentNotes?.let { item { Note(it) } }
}

/** One centred column of the ratings card: a big value, what it is, and a hint. */
@Composable
private fun RowScope.RatingCell(
    value: String,
    label: String,
    sub: String?,
    icon: ImageVector? = null,
    badge: Color? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(36.dp)) {
            icon?.let {
                Icon(it, contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
            }
            if (badge != null) {
                Surface(color = badge, contentColor = Color.White, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        value,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 1.dp),
                    )
                }
            } else {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2)
        sub?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

fun LazyListScope.platformsSection(offer: Offer, d: GameDetails) {
    val all = (d.operatingSystems + offer.platforms.filterNot { it.equals("PC", true) })
        .distinctBy { it.lowercase() }
    if (all.isEmpty()) return
    item { SectionTitle("Platforms") }
    item {
        FlowRow(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            all.forEach { p -> PlatformChip(p) }
        }
    }
}

@Composable
private fun PlatformChip(name: String) {
    Surface(shape = CircleShape, color = GroupedList.itemColor) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        ) {
            PlatformMark(name, platformIcon(name), tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(8.dp))
            Text(name, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun platformIcon(p: String): ImageVector {
    val s = p.lowercase()
    return when {
        s == "windows" -> HugeIcons.Computer
        s == "macos" -> HugeIcons.Laptop
        s == "linux" -> HugeIcons.Computer
        "android" in s || "ios" in s || "mobile" in s -> HugeIcons.SmartPhone01
        "ps" in s || "xbox" in s || "switch" in s || "nintendo" in s || "playstation" in s -> HugeIcons.GameController03
        else -> HugeIcons.Store01
    }
}

/** Trailers then screenshots in a snapping carousel; "See all" opens the gallery page. */
fun LazyListScope.mediaSection(
    d: GameDetails,
    onPlay: (Video) -> Unit,
    onView: (Int) -> Unit,
    onSeeAll: () -> Unit,
) {
    if (d.screenshots.isEmpty() && d.videos.isEmpty()) return
    item {
        SectionTitle("Gallery", trailing = "${d.videos.size + d.screenshots.size}", onClick = onSeeAll)
    }
    item {
        val state = rememberLazyListState()
        val width = (LocalConfiguration.current.screenWidthDp - 56).dp
        LazyRow(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Only the main trailer here; the rest are on the gallery page.
            (d.videos.firstOrNull { it.highlight } ?: d.videos.firstOrNull())?.let { v ->
                item { VideoTile(v, Modifier.width(width)) { onPlay(v) } }
            }
            itemsIndexed(d.screenshots) { i, shot ->
                MediaTile(shot.thumb, width, onClick = { onView(i) })
            }
        }
    }
}

@Composable
private fun MediaTile(url: String, width: Dp, onClick: () -> Unit, overlay: @Composable BoxScope.() -> Unit = {}) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(width)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        overlay()
    }
}

fun LazyListScope.aboutSection(offer: Offer, d: GameDetails, onMore: () -> Unit) {
    val short = d.shortDescription ?: offer.description
    if (short == null && d.aboutHtml == null) return
    item {
        val full = d.aboutHtml?.let { html(it) }
        val summary = short?.let { html(it) } ?: full!!
        val hasMore = full != null && squash(full.text) != squash(summary.text)

        SectionTitle("About this game", onClick = if (hasMore) onMore else null)
        Card(
            onClick = onMore,
            enabled = hasMore,
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = GroupedList.itemColor,
                disabledContainerColor = GroupedList.itemColor,
                disabledContentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(summary, style = MaterialTheme.typography.bodyLarge, maxLines = 5, overflow = TextOverflow.Ellipsis)
                if (d.genres.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        d.genres.forEach { g ->
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(g, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
                if (hasMore) {
                    Spacer(Modifier.height(12.dp))
                    Text("Read full description", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

fun LazyListScope.claimSection(offer: Offer) {
    val instructions = offer.instructions
    if (offer.kind != OfferKind.FREE || instructions.isNullOrBlank()) return
    val steps = instructions.split("\n").map { it.trim() }.filter { it.isNotBlank() }
        .map { it.replace(Regex("^\\d+[.)]\\s*"), "") }
    item { SectionTitle("How to claim") }
    itemsIndexed(steps) { i, step ->
        GroupedItem(i, steps.size, Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(16.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

fun LazyListScope.requirementsSection(d: GameDetails) {
    if (d.requirements.isEmpty()) return
    item { SectionTitle("System requirements") }
    item {
        var selected by remember { mutableStateOf(0) }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (d.requirements.size > 1) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    d.requirements.forEachIndexed { i, r ->
                        SegmentedButton(
                            selected = selected == i,
                            onClick = { selected = i },
                            shape = SegmentedButtonDefaults.itemShape(i, d.requirements.size),
                            colors = SegmentedButtonDefaults.colors(inactiveContainerColor = Color.Transparent),
                        ) { Text(r.os) }
                    }
                }
            }
            val r = d.requirements[selected.coerceIn(0, d.requirements.lastIndex)]
            r.minimum?.let { RequirementCard("Minimum", it) }
            r.recommended?.let { RequirementCard("Recommended", it) }
        }
    }
}

@Composable
private fun RequirementCard(title: String, htmlText: String) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = GroupedList.itemColor),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            val cleaned = htmlText.replace(Regex("<strong>\\s*(Minimum|Recommended):?\\s*</strong>\\s*(<br\\s*/?>)?", RegexOption.IGNORE_CASE), "")
            Text(html(cleaned), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

fun LazyListScope.pricesSection(context: Context, d: GameDetails, onOpen: (String) -> Unit) {
    if (d.prices.isEmpty() && d.lowestEver == null) return
    item { SectionTitle("Prices") }
    val count = d.prices.size + if (d.lowestEver != null) 1 else 0
    itemsIndexed(d.prices) { i, p ->
        GroupedListItem(
            index = i, count = count,
            modifier = Modifier.padding(horizontal = 16.dp),
            headline = { Text(p.store) },
            supporting = if (p.savings > 0) { { Text("Usually ${money(p.retail)}") } } else null,
            leading = { StoreLogo(p.storeId, size = 36.dp) },
            trailing = {
                Column(horizontalAlignment = Alignment.End) {
                    Text(money(p.price), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    if (p.savings > 0) Text("-${p.savings}%", style = MaterialTheme.typography.labelMedium)
                }
            },
            onClick = { onOpen(p.url) },
        )
    }
    d.lowestEver?.let { low ->
        item {
            GroupedListItem(
                index = count - 1, count = count,
                modifier = Modifier.padding(horizontal = 16.dp),
                headline = { Text("Lowest price ever: ${money(low)}") },
                supporting = d.lowestEverDate?.takeIf { it > 0 }?.let { date ->
                    { Text(android.text.format.DateFormat.getMediumDateFormat(context).format(Date(date))) }
                },
                leading = { Icon(HugeIcons.ChartDecrease, contentDescription = null) },
            )
        }
    }
}

fun LazyListScope.infoSection(d: GameDetails, onOpen: (String) -> Unit) {
    val rows = buildList<Pair<String, AnnotatedString>> {
        if (d.developers.isNotEmpty()) add("Developer" to AnnotatedString(d.developers.joinToString(", ")))
        if (d.publishers.isNotEmpty()) add("Publisher" to AnnotatedString(d.publishers.joinToString(", ")))
        d.releaseDate?.let { add("Release date" to AnnotatedString(it)) }
        d.steamPrice?.let { add("Price on Steam" to AnnotatedString(it)) }
        d.controllerSupport?.let { add("Controller support" to AnnotatedString(it)) }
        d.achievements?.let { add("Steam achievements" to AnnotatedString("$it")) }
        d.languagesHtml?.let { add("Languages" to html(it)) }
    }
    if (rows.isEmpty() && d.features.isEmpty()) return
    item { SectionTitle("Details") }
    itemsIndexed(rows) { i, (label, value) ->
        GroupedListItem(
            index = i, count = rows.size,
            modifier = Modifier.padding(horizontal = 16.dp),
            overline = { Text(label) },
            headline = { Text(value, maxLines = 4, overflow = TextOverflow.Ellipsis) },
        )
    }
    if (d.features.isNotEmpty()) {
        item {
            Column(Modifier.padding(start = 28.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
                Text("Features", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    d.features.forEach { SuggestionChip(onClick = {}, label = { Text(it) }) }
                }
            }
        }
    }
    val links = listOfNotNull(
        d.steamUrl?.let { "Steam store page" to it },
        d.website?.let { "Official website" to it },
    )
    if (links.isNotEmpty()) item { SectionTitle("Links") }
    itemsIndexed(links) { i, (label, url) ->
        GroupedListItem(
            index = i, count = links.size,
            modifier = Modifier.padding(horizontal = 16.dp),
            headline = { Text(label) },
            supporting = {
                Text(url.removePrefix("https://").removePrefix("http://"), maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            trailing = { Icon(HugeIcons.LinkSquare02, contentDescription = null) },
            onClick = { onOpen(url) },
        )
    }
}

@Composable
internal fun SectionTitle(text: String, trailing: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = 8.dp, top = 24.dp, bottom = 8.dp)
            .heightIn(min = 32.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.let {
            Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
        }
        if (onClick != null) {
            Icon(HugeIcons.ArrowRight01, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        }
    }
}

@Composable
fun Note(text: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Icon(HugeIcons.InformationCircle, contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun squash(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

private val EmptyTag = Regex("<(\\w+)[^>]*>(\\s|&nbsp;|&#160;)*</\\1>", RegexOption.IGNORE_CASE)

/** Steam descriptions are HTML: drop images/videos, turn list items into bullets, then render. */
internal fun html(raw: String): AnnotatedString {
    val cleaned = raw
        .replace(Regex("<img[^>]*>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<video.*?</video>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
        // Image wrappers (spans, divs, headings) are left empty once the image is gone.
        .replace(EmptyTag, "").replace(EmptyTag, "")
        // Paragraphs and headings become plain line breaks so spacing stays even.
        .replace(Regex("<p[^>]*>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("</p>", RegexOption.IGNORE_CASE), "<br><br>")
        .replace(Regex("<h[1-6][^>]*>", RegexOption.IGNORE_CASE), "<br><br><b><big>")
        .replace(Regex("</h[1-6]>", RegexOption.IGNORE_CASE), "</big></b><br>")
        .replace(Regex("(<br\\s*/?>\\s*)+</li>", RegexOption.IGNORE_CASE), "</li>")
        .replace(Regex("</?ul[^>]*>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "• ")
        .replace(Regex("</li>", RegexOption.IGNORE_CASE), "<br>")
        .replace(Regex("[\\t\\r\\n]+"), " ")
        .replace(Regex("(<br\\s*/?>(\\s|&nbsp;|&#160;)*){3,}", RegexOption.IGNORE_CASE), "<br><br>")
        .replace(Regex("^(\\s*<br\\s*/?>)+", RegexOption.IGNORE_CASE), "")
        .trim()
    val text = AnnotatedString.fromHtml(cleaned)
    // Leftover breaks from removed images would leave empty lines at the top or bottom.
    val start = text.text.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
    val end = text.text.trimEnd().length
    return if (start > 0 || end < text.length) text.subSequence(start, end.coerceAtLeast(start)) else text
}
