@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.lootchime.ui.browse

import app.lootchime.ui.components.BrandMark
import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.SearchField
import app.lootchime.ui.components.ChipIconSize
import app.lootchime.ui.components.LocalBottomBarInset
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import app.lootchime.data.model.companyNamed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import app.lootchime.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.COMPANIES
import app.lootchime.data.model.CatalogQuery
import app.lootchime.data.model.CatalogSort
import app.lootchime.data.model.CatalogSource
import app.lootchime.data.model.Genre
import app.lootchime.data.model.Offer
import app.lootchime.ui.Loadable
import app.lootchime.ui.components.GroupHeader
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.GroupedListItem
import app.lootchime.ui.components.OfferCard
import app.lootchime.ui.components.PlatformMark
import app.lootchime.ui.components.RemindSheet
import app.lootchime.ui.components.SortMenu
import app.lootchime.ui.components.reminderNote
import app.lootchime.ui.components.reminderTitle
import app.lootchime.ui.components.statusItems

/**
 * Every game in a store, on sale or not: Steam's, Epic's and GOG's catalogues with search, price and
 * sort filters (company and genre too where the store supports them). PlayStation doesn't share its
 * catalogue, so that option shows free PlayStation games we know about and jumps into the
 * PlayStation Store for the rest.
 */
@Composable
fun BrowseScreen(
    modifier: Modifier,
    state: Loadable<List<Offer>>,
    total: Int,
    query: CatalogQuery,
    playStationFree: List<Offer>,
    claimedIds: Set<String>,
    onQueryChange: (CatalogQuery) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (Offer) -> Unit,
    onOpenLink: (String) -> Unit,
    onRemind: (String, String, Long, String?) -> Unit,
) {
    var remindFor by remember { mutableStateOf<Offer?>(null) }
    var searchText by remember(query.source) { mutableStateOf(query.term) }
    var picking by remember { mutableStateOf<Picker?>(null) }
    val focusManager = LocalFocusManager.current
    val ps = query.source == CatalogSource.PlayStation

    LaunchedEffect(Unit) { onQueryChange(query) } // first visit: load the first page

    Column(modifier.fillMaxSize()) {
        SearchField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = query.source.searchHint,
            onSearch = { onQueryChange(query.copy(term = it)) },
            onClear = { onQueryChange(query.copy(term = "")) },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))
        StoreRow(query.source) { src ->
            // Company and genre only mean something in stores that can filter by them.
            val next = if (src.hasCompanyAndGenre) query.copy(source = src)
            else query.copy(source = src, company = null, genre = null, freeOnly = false)
            onQueryChange(if (src.hasUpcoming) next else next.copy(comingSoon = false))
        }
        if (!ps) FilterRow(query, onQueryChange, onPick = { picking = it })

        if (ps) {
            PlayStationPanel(searchText.ifBlank { query.term }, playStationFree, claimedIds, onOpen, onOpenLink) { remindFor = it }
        } else {
            CatalogList(state, total, query, claimedIds, onQueryChange, onLoadMore, onRefresh, onOpen) { remindFor = it }
        }
    }

    when (picking) {
        Picker.Company -> CompanySheet(
            current = query.company,
            onDismiss = { picking = null },
            onPick = { picking = null; onQueryChange(query.copy(company = it)) },
        )
        Picker.Genre -> GenreSheet(
            current = query.genre,
            onDismiss = { picking = null },
            onPick = { picking = null; onQueryChange(query.copy(genre = it)) },
        )
        null -> Unit
    }

    remindFor?.let { o ->
        RemindSheet(o, onDismiss = { remindFor = null }) { time ->
            remindFor = null
            onRemind(reminderTitle(o), reminderNote(o), time, o.url)
        }
    }
}

private enum class Picker { Company, Genre }

/** Which store to browse, as a row of chips with the stores' logos. */
@Composable
private fun StoreRow(selected: CatalogSource, onSelect: (CatalogSource) -> Unit) {
    val rowState = rememberLazyListState()
    // Keep the chosen store in view (PlayStation sits past the edge of narrow screens).
    LaunchedEffect(selected) { rowState.animateScrollToItem((selected.ordinal - 1).coerceAtLeast(0)) }
    LazyRow(
        state = rowState,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(CatalogSource.entries) { src ->
            val on = src == selected
            FilterChip(
                selected = on,
                onClick = { onSelect(src) },
                label = { Text(src.label, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else null) },
                leadingIcon = { BrandMark(src.label, 24.dp) },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
                border = if (on) null else FilterChipDefaults.filterChipBorder(enabled = true, selected = false),
                modifier = Modifier.height(40.dp),
            )
        }
    }
}

@Composable
private fun FilterRow(query: CatalogQuery, onQueryChange: (CatalogQuery) -> Unit, onPick: (Picker) -> Unit) {
    val full = query.source.hasCompanyAndGenre
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        if (full) FilterChip(
            selected = query.company != null,
            onClick = { onPick(Picker.Company) },
            label = { Text(query.company ?: "Company", maxLines = 1) },
            leadingIcon = {
                if (query.company != null) CompanyLogo(query.company, 20.dp)
                else Icon(HugeIcons.Building03, contentDescription = null, Modifier.size(ChipIconSize))
            },
            trailingIcon = { Icon(HugeIcons.ArrowDown01, contentDescription = null, Modifier.size(ChipIconSize)) },
        )
        if (full) PickerChip(HugeIcons.GridView, query.genre?.label ?: "Genre", query.genre != null) { onPick(Picker.Genre) }
        FilterChip(
            selected = query.onSale,
            onClick = { onQueryChange(query.copy(onSale = !query.onSale, freeOnly = false, comingSoon = false)) },
            label = { Text("On sale") },
            leadingIcon = { Icon(HugeIcons.Discount, contentDescription = null, Modifier.size(ChipIconSize)) },
        )
        // CheapShark lists no free Epic games (those are in the Free tab).
        if (full) {
            FilterChip(
                selected = query.freeOnly,
                onClick = { onQueryChange(query.copy(freeOnly = !query.freeOnly, onSale = false, comingSoon = false)) },
                label = { Text("Free to play") },
                leadingIcon = { Icon(HugeIcons.HandHeart, contentDescription = null, Modifier.size(ChipIconSize)) },
            )
        }
        if (query.source.hasUpcoming) {
            FilterChip(
                selected = query.comingSoon,
                onClick = { onQueryChange(query.copy(comingSoon = !query.comingSoon, onSale = false, freeOnly = false)) },
                label = { Text("Coming soon") },
                leadingIcon = { Icon(HugeIcons.CalendarClock, contentDescription = null, Modifier.size(ChipIconSize)) },
            )
        }
    }
}

/** A chip that opens a picker and shows what's picked; the picker has an "Any" option to clear it. */
@Composable
private fun PickerChip(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = { Icon(icon, contentDescription = null, Modifier.size(ChipIconSize)) },
        trailingIcon = { Icon(HugeIcons.ArrowDown01, contentDescription = null, Modifier.size(ChipIconSize)) },
    )
}

@Composable
private fun CatalogList(
    state: Loadable<List<Offer>>,
    total: Int,
    query: CatalogQuery,
    claimedIds: Set<String>,
    onQueryChange: (CatalogQuery) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (Offer) -> Unit,
    onRemind: (Offer) -> Unit,
) {
    val listState = rememberLazyListState()
    // Fetch the next page a few cards before the end.
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, state.data.size) { if (nearEnd && state.data.isNotEmpty()) onLoadMore() }
    LaunchedEffect(query) { listState.scrollToItem(0) }

    PullToRefreshBox(isRefreshing = state.loading && state.data.isEmpty(), onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp + LocalBottomBarInset.current),
        ) {
            statusItems(state, state.data.isEmpty(), HugeIcons.SearchRemove, "No games match these filters.")
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        if (state.data.isEmpty()) "" else "%,d games".format(total),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    SortMenu(CatalogSort.entries, query.sort, { it.label }, { onQueryChange(query.copy(sort = it)) })
                }
            }
            itemsIndexed(state.data, key = { _, o -> o.id }) { i, o ->
                OfferCard(
                    o, i, state.data.size, onOpen = { onOpen(o) }, onRemind = { onRemind(o) },
                    claimed = o.id in claimedIds,
                )
            }
            if (state.loading && state.data.isNotEmpty()) item {
                LinearProgressIndicator(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp, vertical = 20.dp),
                )
            }
        }
    }
}

/** PlayStation has no public catalogue: free PlayStation games we know of, plus shortcuts into its store. */
@Composable
private fun PlayStationPanel(
    term: String,
    free: List<Offer>,
    claimedIds: Set<String>,
    onOpen: (Offer) -> Unit,
    onOpenLink: (String) -> Unit,
    onRemind: (Offer) -> Unit,
) {
    val store = "https://store.playstation.com/" + playStationLocale()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp + LocalBottomBarInset.current),
    ) {
        val shortcuts = buildList<Pair<String, String>> {
            if (term.isNotBlank()) add("Search “${term.trim()}”" to "$store/search/" + Uri.encode(term.trim()))
            add("All games" to "$store/pages/browse")
            add("Deals" to "$store/pages/deals")
            add("New releases" to "$store/pages/latest")
            add("PlayStation Plus" to "$store/pages/subscriptions")
        }
        item { GroupHeader("Open in the PlayStation Store") }
        itemsIndexed(shortcuts) { i, (label, url) ->
            GroupedListItem(
                index = i, count = shortcuts.size,
                headline = { Text(label) },
                leading = { BrandMark("PlayStation", 32.dp) },
                trailing = { Icon(HugeIcons.LinkSquare02, contentDescription = null) },
                onClick = { onOpenLink(url) },
            )
        }
        item { GroupHeader("Free on PlayStation right now" + if (free.isEmpty()) "" else " · ${free.size}") }
        if (free.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = GroupedList.itemColor, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Nothing free on PlayStation right now. We check every few hours.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
        itemsIndexed(free, key = { _, o -> o.id }) { i, o ->
            OfferCard(o, i, free.size, onOpen = { onOpen(o) }, onRemind = { onRemind(o) }, claimed = o.id in claimedIds)
        }
        item {
            Text(
                "PlayStation doesn't share its game catalogue with other apps, so browsing and buying happen in the PlayStation Store.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 16.dp),
            )
        }
    }
}

/** The PlayStation Store's locale path for this phone, e.g. "en-gb". */
private fun playStationLocale(): String {
    val l = java.util.Locale.getDefault()
    return (l.language.ifBlank { "en" } + "-" + app.lootchime.ui.components.Region.country.ifBlank { "us" }).lowercase()
}

/** Pick a publisher from the big ones, or type any company name. */
@Composable
private fun CompanySheet(current: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    var text by remember { mutableStateOf("") }
    val shown = COMPANIES.filter { text.isBlank() || it.name.contains(text.trim(), ignoreCase = true) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text("Company", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            SearchField(
                value = text,
                onValueChange = { text = it },
                placeholder = "Any publisher, e.g. Hello Games",
            )
        }
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (text.isNotBlank() && shown.none { it.name.equals(text.trim(), ignoreCase = true) }) {
                item {
                    ListItem(
                        headlineContent = { Text("Use “${text.trim()}”") },
                        supportingContent = { Text("Spell it the way the store does") },
                        leadingContent = { CompanyLogo(text.trim(), 40.dp) },
                        colors = GroupedList.listItemColors,
                        modifier = Modifier.padding(horizontal = 8.dp).clickable { onPick(text.trim()) },
                    )
                }
            }
            if (current != null) {
                item {
                    ListItem(
                        headlineContent = { Text("Any company") },
                        leadingContent = { Icon(HugeIcons.Cancel01, contentDescription = null) },
                        colors = GroupedList.listItemColors,
                        modifier = Modifier.padding(horizontal = 8.dp).clickable { onPick(null) },
                    )
                }
            }
            itemsIndexed(shown, key = { _, c -> c.name }) { _, c ->
                ListItem(
                    headlineContent = { Text(c.name, fontWeight = if (c.name == current) FontWeight.Bold else null) },
                    leadingContent = { CompanyLogo(c.name, 40.dp) },
                    trailingContent = if (c.name == current) {
                        { Icon(HugeIcons.Tick02, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary) }
                    } else null,
                    colors = GroupedList.listItemColors,
                    modifier = Modifier.padding(horizontal = 8.dp).clickable { onPick(c.name) },
                )
            }
        }
    }
}

@Composable
private fun GenreSheet(current: Genre?, onDismiss: () -> Unit, onPick: (Genre?) -> Unit) {
    val genres = Genre.entries
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text("Genre", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(selected = current == null, onClick = { onPick(null) }, label = { Text("Any") })
                genres.forEach { g ->
                    FilterChip(selected = current == g, onClick = { onPick(g) }, label = { Text(g.label) })
                }
            }
        }
    }
}


/** A publisher's own logo; a monogram for companies we have no logo for (or while it can't load). */
@Composable
private fun CompanyLogo(name: String, size: Dp) {
    val url = companyNamed(name)?.logoUrl
    var failed by remember(url) { mutableStateOf(url == null) }
    val shape = RoundedCornerShape(size / 4)
    if (failed) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Text(
                name.trim().take(1).uppercase(),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.45f).sp,
            )
        }
    } else {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { failed = true },
            modifier = Modifier
                .size(size)
                .clip(shape),
        )
    }
}
