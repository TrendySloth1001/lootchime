@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.library

import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.LocalBottomBarInset
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import app.lootchime.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.ClaimedGame
import app.lootchime.data.model.WatchedGame
import app.lootchime.ui.Loadable
import app.lootchime.ui.components.GroupHeader
import app.lootchime.ui.components.GroupedItem
import app.lootchime.ui.components.Sparkline
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.StoreLogo
import app.lootchime.ui.components.cleanTitle
import app.lootchime.ui.components.moneyUsd
import coil.compose.AsyncImage
import java.text.DateFormat
import java.util.Date

@Composable
fun LibraryScreen(
    modifier: Modifier,
    watched: Loadable<List<WatchedGame>>,
    claimed: List<ClaimedGame>,
    importProgress: String?,
    lastProfile: String?,
    onRefresh: () -> Unit,
    onImport: (String) -> Unit,
    onOpenWatched: (WatchedGame) -> Unit,
    onUnwatch: (WatchedGame) -> Unit,
    onOpenClaimed: (ClaimedGame) -> Unit,
    onUnclaim: (ClaimedGame) -> Unit,
) {
    var importing by remember { mutableStateOf(false) }
    // Deals first: games at their target, then the biggest discounts.
    val watchList = watched.data.sortedWith(
        compareByDescending<WatchedGame> { it.isHit }.thenByDescending { it.savingsPercent ?: 0 }.thenBy { it.title }
    )

    PullToRefreshBox(isRefreshing = watched.loading, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + LocalBottomBarInset.current),
        ) {
            item { SavingsCard(claimed, watched.data.size) }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GroupHeader("Price watch" + if (watchList.isEmpty()) "" else " · ${watchList.size}", Modifier.weight(1f))
                    TextButton(onClick = { importing = true }, enabled = importProgress == null, modifier = Modifier.padding(top = 12.dp)) {
                        Icon(HugeIcons.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Steam wishlist")
                    }
                }
            }
            importProgress?.let { p ->
                item {
                    Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                        Text(p, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
            if (watchList.isEmpty()) {
                item {
                    Hint(
                        "Watch a game's price and we'll tell you when it drops to your price, or to its lowest ever. " +
                            "Tap Watch price on any game, or import your Steam wishlist."
                    )
                }
            }
            itemsIndexed(watchList, key = { _, g -> "w:" + g.gameId }) { i, g ->
                WatchRow(g, i, watchList.size, { onOpenWatched(g) }, { onUnwatch(g) }, Modifier.animateItem())
            }

            item { GroupHeader("Claimed" + if (claimed.isEmpty()) "" else " · ${claimed.size}") }
            if (claimed.isEmpty()) {
                item { Hint("Mark free games as claimed and we'll stop reminding you about them, and add up what you've saved.") }
            }
            itemsIndexed(claimed, key = { _, g -> "c:" + g.offerId }) { i, g ->
                ClaimedRow(g, i, claimed.size, { onOpenClaimed(g) }, { onUnclaim(g) }, Modifier.animateItem())
            }
        }
    }

    if (importing) {
        ImportDialog(lastProfile, onDismiss = { importing = false }) {
            importing = false
            onImport(it)
        }
    }
}

/** "You've saved ₹31,240" from claimed games' normal prices. */
@Composable
private fun SavingsCard(claimed: List<ClaimedGame>, watching: Int) {
    val total = claimed.sumOf { it.worthUsd ?: 0.0 }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("You've saved", style = MaterialTheme.typography.labelLarge)
                Text(
                    if (total > 0) moneyUsd(total) else "—",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "${claimed.size} free game${if (claimed.size == 1) "" else "s"} claimed · watching $watching",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                Icon(HugeIcons.PiggyBank, contentDescription = null, modifier = Modifier.padding(14.dp).size(30.dp))
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Surface(shape = RoundedCornerShape(24.dp), color = GroupedList.itemColor, modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

@Composable
private fun Thumb(url: String?, fallback: String? = null) {
    // Newer Steam games keep their art under a hashed path, so the plain capsule address can 404.
    var model by remember(url) { mutableStateOf(url ?: fallback) }
    AsyncImage(
        model = model,
        contentDescription = null,
        onError = { if (fallback != null && model != fallback) model = fallback },
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .width(92.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
private fun WatchRow(g: WatchedGame, index: Int, count: Int, onOpen: () -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GroupedItem(index, count, modifier, onClick = onOpen) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(g.steamAppId?.let { "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$it/capsule_231x87.jpg" } ?: g.imageUrl, g.imageUrl)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(g.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    g.currentStoreId?.let { StoreLogo(it, 16.dp) }
                    Text(
                        g.currentUsd?.let { if (it == 0.0) "Free" else moneyUsd(it) } ?: "No price yet",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    g.savingsPercent?.takeIf { it > 0 }?.let { Text("−$it%", style = MaterialTheme.typography.labelMedium, color = muted) }
                    if (g.isHit) HitChip(if (g.targetUsd != null) "Target hit" else "Lowest ever")
                    if (g.history.size >= 2) {
                        Spacer(Modifier.weight(1f))
                        Sparkline(g.history, g.targetUsd, Modifier.size(width = 52.dp, height = 20.dp))
                    }
                }
                Text(
                    g.targetUsd?.let { "Alert at ${moneyUsd(it)} or less" }
                        ?: ("Alert at lowest ever" + (g.lowestEverUsd?.let { " · ${moneyUsd(it)}" } ?: "")),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onRemove) { Icon(HugeIcons.Cancel01, contentDescription = "Stop watching", tint = muted) }
        }
    }
}

@Composable
private fun HitChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFF2E7D32))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun ClaimedRow(g: ClaimedGame, index: Int, count: Int, onOpen: () -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GroupedItem(index, count, modifier, onClick = onOpen) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(g.imageUrl)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(cleanTitle(g.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(g.platform, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        g.worthUsd?.takeIf { it > 0 }?.let { "Worth ${moneyUsd(it)}" },
                        "Claimed " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(g.claimedAt)),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
            }
            IconButton(onClick = onRemove) { Icon(HugeIcons.TaskRemove01, contentDescription = "Unmark as claimed", tint = muted) }
        }
    }
}

@Composable
private fun ImportDialog(last: String?, onDismiss: () -> Unit, onImport: (String) -> Unit) {
    var text by remember { mutableStateOf(last.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(HugeIcons.CloudDownload, contentDescription = null) },
        title = { Text("Import Steam wishlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "We'll watch every wishlist game sold on PC stores and alert you when one hits its lowest price ever.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Steam profile link or name") },
                    placeholder = { Text("steamcommunity.com/id/…") },
                    supportingText = { Text("Your wishlist must be public on Steam.") },
                )
            }
        },
        confirmButton = { FilledTonalButton(onClick = { onImport(text) }, enabled = text.isNotBlank()) { Text("Import") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
