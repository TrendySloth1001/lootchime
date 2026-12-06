@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.deals

import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.SearchField
import app.lootchime.ui.components.LocalBottomBarInset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import app.lootchime.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.DealQuery
import app.lootchime.data.model.DealSort
import app.lootchime.data.model.DealStores
import app.lootchime.data.model.Offer
import app.lootchime.ui.Loadable
import app.lootchime.ui.components.ChipRow
import app.lootchime.ui.components.OfferCard
import app.lootchime.ui.components.RemindSheet
import app.lootchime.ui.components.SortMenu
import app.lootchime.ui.components.StoreLogo
import app.lootchime.ui.components.reminderNote
import app.lootchime.ui.components.reminderTitle
import app.lootchime.ui.components.statusItems

private val DISCOUNTS = listOf("Any" to 0, "50%+" to 50, "75%+" to 75, "90%+" to 90)

@Composable
fun DealsScreen(
    modifier: Modifier,
    state: Loadable<List<Offer>>,
    free: List<Offer>,
    query: DealQuery,
    onQueryChange: (DealQuery) -> Unit,
    onRefresh: () -> Unit,
    onOpen: (Offer) -> Unit,
    onRemind: (String, String, Long, String?) -> Unit,
) {
    var remindFor by remember { mutableStateOf<Offer?>(null) }
    var searchText by remember { mutableStateOf(query.search) }
    val focusManager = LocalFocusManager.current
    val selectedNames = query.stores.mapNotNull { DealStores.STORES[it] }.toSet()
    val topFree = remember(free) { topFreeGames(free) }

    Column(modifier.fillMaxSize()) {
        SearchField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = "Search PC deals",
            onSearch = { onQueryChange(query.copy(search = it)) },
            onClear = { onQueryChange(query.copy(search = "")) },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp + LocalBottomBarInset.current),
            ) {
                if (query.search.isBlank() && topFree.isNotEmpty()) {
                    item(key = "free") { FreeCarousel(topFree, onOpen, Modifier.padding(bottom = 18.dp)) }
                }
                item(key = "filters") {
                    Column {
                        ChipRow(
                            options = DealStores.STORES.values.toList(),
                            selected = selectedNames,
                            onToggle = { name ->
                                val id = DealStores.STORES.entries.first { it.value == name }.key
                                onQueryChange(query.copy(stores = if (id in query.stores) query.stores - id else query.stores + id))
                            },
                            leading = { name -> StoreLogo(DealStores.STORES.entries.first { it.value == name }.key, size = 18.dp) },
                        )
                        SingleChoiceSegmentedButtonRow(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            DISCOUNTS.forEachIndexed { i, (label, min) ->
                                SegmentedButton(
                                    selected = query.minSavings == min,
                                    onClick = { onQueryChange(query.copy(minSavings = min)) },
                                    shape = SegmentedButtonDefaults.itemShape(index = i, count = DISCOUNTS.size),
                                ) { Text(label) }
                            }
                        }
                    }
                }
                statusItems(state, state.data.isEmpty(), HugeIcons.SearchRemove, "No deals match these filters.")
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 28.dp, end = 16.dp)) {
                        Text(
                            if (state.data.isEmpty()) "" else "${state.data.size} deals",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        SortMenu(DealSort.entries, query.sort, { it.label }, { onQueryChange(query.copy(sort = it)) })
                    }
                }
                itemsIndexed(state.data, key = { _, o -> o.id }) { i, o ->
                    OfferCard(
                        o, i, state.data.size, onOpen = { onOpen(o) }, onRemind = { remindFor = o },
                        modifier = Modifier.padding(horizontal = 16.dp).animateItem(),
                    )
                }
                if (state.data.isNotEmpty()) item {
                    Text(
                        "PC store deals via CheapShark. Console stores don't publish deal data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 12.dp),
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
