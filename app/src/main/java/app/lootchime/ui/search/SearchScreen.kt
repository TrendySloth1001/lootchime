@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.search

import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.SearchField
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import app.lootchime.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.Offer
import app.lootchime.ui.Loadable
import app.lootchime.ui.components.EmptyState
import app.lootchime.ui.components.GroupHeader
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.OfferCard
import app.lootchime.ui.components.cleanTitle

/**
 * One search over everything: free games and loot already loaded, games you watch, and PC deals
 * from CheapShark (fetched as you type).
 */
@Composable
fun SearchScreen(
    free: List<Offer>,
    watching: List<Offer>,
    deals: Loadable<List<Offer>>,
    claimedIds: Set<String>,
    onQuery: (String) -> Unit,
    onOpen: (Offer) -> Unit,
    onRemind: (Offer) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun matches(o: Offer) = query.isNotBlank() && cleanTitle(o.title).contains(query.trim(), ignoreCase = true)
    val freeHits = free.filter(::matches).distinctBy { it.id }
    val watchHits = watching.filter(::matches)

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(HugeIcons.ArrowLeft01, contentDescription = "Back") }
                },
                title = {
                    SearchField(
                        value = query,
                        onValueChange = { query = it; onQuery(it) },
                        placeholder = "Search games, loot and deals",
                        focusRequester = focus,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = GroupedList.background.copy(alpha = 0.9f)),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            if (deals.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp)) }
            if (query.isBlank()) {
                item { EmptyState(HugeIcons.Search01, "Search everything", "Free games, loot, your price watches and PC deals.") }
            } else if (!deals.loading && freeHits.isEmpty() && watchHits.isEmpty() && deals.data.isEmpty()) {
                item { EmptyState(HugeIcons.Search01, "Nothing found", deals.error ?: "Try a shorter name.") }
            }
            section("Free now", freeHits, claimedIds, onOpen, onRemind)
            section("Watching", watchHits, claimedIds, onOpen, onRemind)
            section("Deals", deals.data, claimedIds, onOpen, onRemind)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    offers: List<Offer>,
    claimedIds: Set<String>,
    onOpen: (Offer) -> Unit,
    onRemind: (Offer) -> Unit,
) {
    if (offers.isEmpty()) return
    item(key = "h:$title") { GroupHeader("$title · ${offers.size}") }
    itemsIndexed(offers, key = { _, o -> "$title:" + o.id }) { i, o ->
        OfferCard(o, i, offers.size, onOpen = { onOpen(o) }, onRemind = { onRemind(o) }, claimed = o.id in claimedIds)
    }
}
