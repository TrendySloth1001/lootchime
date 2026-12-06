@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.free

import app.lootchime.ui.components.HugeIcons
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.FreeSort
import app.lootchime.data.model.Offer
import app.lootchime.data.model.PlatformGroups
import app.lootchime.data.model.parseUsd
import app.lootchime.ui.Loadable
import app.lootchime.ui.components.ChipRow
import app.lootchime.ui.components.GroupHeader
import app.lootchime.ui.components.OfferCard
import app.lootchime.ui.components.PlatformMark
import app.lootchime.ui.components.RemindSheet
import app.lootchime.ui.components.SortMenu
import app.lootchime.ui.components.cleanTitle
import app.lootchime.ui.components.reminderNote
import app.lootchime.ui.components.reminderTitle
import app.lootchime.ui.components.statusItems

@Composable
fun FreeGamesScreen(
    modifier: Modifier,
    games: Loadable<List<Offer>>,
    loot: Loadable<List<Offer>>,
    showLoot: Boolean,
    onShowLoot: (Boolean) -> Unit,
    filter: Set<String>,
    onFilterChange: (Set<String>) -> Unit,
    sort: FreeSort,
    onSortChange: (FreeSort) -> Unit,
    claimedIds: Set<String>,
    onRefresh: () -> Unit,
    onOpen: (Offer) -> Unit,
    onRemind: (String, String, Long, String?) -> Unit,
) {
    val state = if (showLoot) loot else games
    val shown = state.data
        .filter { filter.isEmpty() || it.groups.any { g -> g in filter } }
        .let { list ->
            when (sort) {
                FreeSort.EndingSoon -> {
                    // No end date (or a stale one in the past) goes last.
                    val now = System.currentTimeMillis()
                    list.sortedBy { it.endMillis?.takeIf { end -> end > now } ?: Long.MAX_VALUE }
                }
                FreeSort.Value -> list.sortedByDescending { parseUsd(it.normalPrice) ?: 0.0 }
                FreeSort.Title -> list.sortedBy { cleanTitle(it.title).lowercase() }
            }
        }
    val (upcoming, now) = shown.partition { it.upcoming }
    var remindFor by remember { mutableStateOf<Offer?>(null) }

    Column(modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, bottom = 4.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                listOf(false to "Games", true to "Loot & DLC").forEachIndexed { i, (loot, label) ->
                    SegmentedButton(
                        selected = showLoot == loot,
                        onClick = { onShowLoot(loot) },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = 2),
                    ) { Text(label, maxLines = 1) }
                }
            }
            SortMenu(FreeSort.entries, sort, { it.label }, onSortChange)
        }
        ChipRow(
            options = PlatformGroups.ALL,
            selected = filter,
            onToggle = { g -> onFilterChange(if (g in filter) filter - g else filter + g) },
            leading = { g ->
                PlatformMark(g, if (g == "Mobile") HugeIcons.SmartPhone01 else HugeIcons.Computer)
            },
        )
        PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                statusItems(
                    state, shown.isEmpty(), HugeIcons.SearchRemove,
                    if (showLoot) "No free loot right now for these platforms." else "No free games right now for these platforms.",
                )
                if (now.isNotEmpty()) item { GroupHeader((if (showLoot) "Free loot · " else "Free now · ") + now.size) }
                itemsIndexed(now, key = { _, o -> o.id }) { i, o ->
                    OfferCard(
                        o, i, now.size, onOpen = { onOpen(o) }, onRemind = { remindFor = o },
                        modifier = Modifier.animateItem(), claimed = o.id in claimedIds,
                    )
                }
                if (upcoming.isNotEmpty()) item { GroupHeader("Coming soon") }
                itemsIndexed(upcoming, key = { _, o -> o.id }) { i, o ->
                    OfferCard(
                        o, i, upcoming.size, onOpen = { onOpen(o) }, onRemind = { remindFor = o },
                        modifier = Modifier.animateItem(), claimed = o.id in claimedIds,
                    )
                }
            }
        }
    }

    remindFor?.let { o ->
        RemindSheet(o, onDismiss = { remindFor = null }) { time ->
            remindFor = null
            onRemind(reminderTitle(o), reminderNote(o), time, o.url)
        }
    }
}
