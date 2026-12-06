package app.lootchime.ui

import app.lootchime.ui.components.HugeIcons
import android.content.Context
import android.content.Intent
import android.provider.Settings as SystemSettings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import app.lootchime.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import app.lootchime.MainViewModel
import app.lootchime.data.model.LinkTarget
import app.lootchime.data.model.Offer
import app.lootchime.ui.browse.BrowseScreen
import app.lootchime.ui.browser.BrowserPickerSheet
import app.lootchime.ui.browser.LinkOpener
import app.lootchime.ui.components.FloatingTabBar
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.LocalBottomBarInset
import app.lootchime.ui.components.TabItem
import app.lootchime.ui.components.LocalCurrency
import app.lootchime.ui.components.RemindSheet
import app.lootchime.ui.components.reminderNote
import app.lootchime.ui.components.reminderTitle
import app.lootchime.ui.deals.DealsScreen
import app.lootchime.ui.details.GameDetailScreen
import app.lootchime.ui.library.LibraryScreen
import app.lootchime.ui.reminders.RemindersScreen
import app.lootchime.ui.components.AppBackdrop
import app.lootchime.ui.components.defaultCovers
import app.lootchime.ui.components.steamCover
import app.lootchime.ui.components.LocalGlass
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import app.lootchime.ui.welcome.WelcomeScreen
import androidx.compose.material3.LocalContentColor
import app.lootchime.ui.search.SearchScreen
import app.lootchime.ui.settings.SettingsScreen

private enum class Tab(val title: String, val label: String, val selected: ImageVector, val unselected: ImageVector) {
    Deals("Deals", "Deals", HugeIcons.Tag01, HugeIcons.Tag01),
    Browse("Browse games", "Browse", HugeIcons.GameController03, HugeIcons.GameController03),
    Library("Library", "Library", HugeIcons.Bookmark02, HugeIcons.Bookmark02),
    Reminders("Reminders", "Reminders", HugeIcons.Notification01, HugeIcons.Notification01),
}

/** Top-level UI: tabs, the game details overlay, settings and the browser picker. */
@Composable
fun LootChimeRoot(vm: MainViewModel, onWelcomeDone: () -> Unit = {}) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()

    fun open(url: String, target: LinkTarget, private: Boolean) {
        when (val r = LinkOpener.open(context, url, target, private, toolbarColor)) {
            LinkOpener.Result.Opened -> Unit
            LinkOpener.Result.NeedsChoice -> vm.linkToOpen = url
            is LinkOpener.Result.Failed -> vm.showMessage(r.message)
        }
    }
    val openLink: (String) -> Unit = { url ->
        vm.resolveLink(url) { open(it, vm.settings.linkTarget, vm.settings.privateTabs) }
    }
    val chooseBrowser: (String) -> Unit = { url -> vm.resolveLink(url) { vm.linkToOpen = it } }

    CompositionLocalProvider(LocalCurrency provides vm.currency) { RootContent(vm, ::open, openLink, chooseBrowser, onWelcomeDone) }
}

@Composable
private fun RootContent(
    vm: MainViewModel,
    open: (String, LinkTarget, Boolean) -> Unit,
    openLink: (String) -> Unit,
    chooseBrowser: (String) -> Unit,
    onWelcomeDone: () -> Unit,
) {
    val context = LocalContext.current
    // First launch shows the welcome page until it's accepted; About can show it again to read.
    var welcome by rememberSaveable { mutableStateOf(if (vm.settings.acknowledged) 0 else 1) } // 0 none, 1 first, 2 review
    var remindFor by remember { mutableStateOf<Offer?>(null) }

    // Every screen but a game's own pages sits on a random game cover.
    val covers = remember(vm.free.data, vm.deals.data) {
        (defaultCovers + vm.free.data.mapNotNull { it.portraitUrl } + vm.deals.data.take(12).mapNotNull { it.steamAppId }.map(::steamCover))
            .distinct()
    }
    Box(Modifier.fillMaxSize()) {
    AppBackdrop(covers)
    CompositionLocalProvider(LocalGlass provides true, LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    if (welcome == 1) {
        WelcomeScreen(
            onDone = {
                vm.settings.acknowledged = true
                onWelcomeDone()
                welcome = 0
            },
        )
    } else if (vm.showSettings) {
        BackHandler { vm.showSettings = false }
        SettingsScreen(
            settings = vm.settings,
            onBack = { vm.showSettings = false },
            onTest = vm::sendTestAlerts,
            currencyCodes = vm.currencyCodes,
            onCurrencyChange = vm::setCurrency,
            onImportWishlist = { vm.showSettings = false; vm.openLibrary = true },
            onOpenSystemSettings = { openNotificationSettings(context) },
            onOpenLink = openLink,
            onShowWelcome = { welcome = 2 },
        )
    } else {
        // Keep the tabs composed underneath so their scroll position survives.
        Box {
            MainTabs(vm, openLink)
            if (vm.showSearch) {
                // Search covers the tabs, so it brings its own cover.
                AppBackdrop(covers)
                SearchScreen(
                    free = vm.free.data + vm.loot.data,
                    watching = vm.watched.data.map { it.toOffer() },
                    deals = vm.searchDeals,
                    claimedIds = vm.claimedIds,
                    onQuery = vm::searchDeals,
                    onOpen = vm::openDetails,
                    onRemind = { remindFor = it },
                    onBack = { vm.showSearch = false; vm.searchDeals("") },
                )
            }
            AnimatedVisibility(
                visible = vm.detailOffer != null,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
            ) {
                // Keep showing the last game while the exit animation runs.
                var last by remember { mutableStateOf<Offer?>(null) }
                vm.detailOffer?.let { last = it }
                last?.let { offer ->
                    BackHandler { vm.closeDetails() }
                    GameDetailScreen(
                        offer = offer,
                        state = vm.details,
                        snackbar = vm.snackbar,
                        onBack = vm::closeDetails,
                        onOpen = openLink,
                        onOpenWith = chooseBrowser,
                        onRemind = vm::addReminder,
                        claimed = offer.id in vm.claimedIds,
                        onClaimedChange = { vm.setClaimed(offer, it) },
                        onClaimStarted = { vm.claimStarted(offer) },
                        watchedGame = vm::watchedGame,
                        onWatch = { gameId, steamAppId, target -> vm.watch(offer, gameId, steamAppId, target) },
                        onUnwatch = vm::unwatch,
                        extras = vm.extras,
                        priceLog = vm.priceLog,
                        fullHistory = vm.settings.itadKey.isNotBlank(),
                        onOpenSimilar = vm::openSimilar,
                    )
                }
            }
        }
    }
    }
    }

    // Read again from About: drawn over it, so Done goes back there.
    if (welcome == 2) {
        BackHandler { welcome = 0 }
        Box(Modifier.fillMaxSize()) {
            AppBackdrop(covers)
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                WelcomeScreen(review = true, onDone = { welcome = 0 })
            }
        }
    }

    remindFor?.let { o ->
        RemindSheet(o, onDismiss = { remindFor = null }) { time ->
            remindFor = null
            vm.addReminder(reminderTitle(o), reminderNote(o), time, o.url)
        }
    }

    vm.linkToOpen?.let { url ->
        BrowserPickerSheet(
            url = url,
            initialPrivate = vm.settings.privateTabs,
            onDismiss = { vm.linkToOpen = null },
            onPick = { target, private, remember ->
                vm.linkToOpen = null
                if (remember) {
                    vm.settings.linkTarget = target
                    vm.settings.privateTabs = private
                }
                open(url, target, private)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainTabs(vm: MainViewModel, openLink: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.Deals) }
    if (vm.openLibrary) {
        tab = Tab.Library
        vm.openLibrary = false
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val pending = vm.reminders.count { !it.done && it.timeMillis > System.currentTimeMillis() }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        snackbarHost = { SnackbarHost(vm.snackbar) },
        floatingActionButton = {
            if (tab == Tab.Reminders) {
                ExtendedFloatingActionButton(
                    onClick = { vm.showAddReminder = true },
                    icon = { Icon(HugeIcons.Add01, contentDescription = null) },
                    text = { Text("New reminder") },
                )
            }
        },
        topBar = {
            LargeTopAppBar(
                title = { Text(tab.title) },
                actions = {
                    // Browse has its own search bar.
                    if (tab != Tab.Browse) {
                        IconButton(onClick = { vm.showSearch = true }) {
                            Icon(HugeIcons.Search01, contentDescription = "Search")
                        }
                    }
                    IconButton(onClick = { vm.showSettings = true }) {
                        Icon(HugeIcons.Settings01, contentDescription = "Settings")
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = GroupedList.background.copy(alpha = 0.9f),
                ),
            )
        },
        bottomBar = {
            FloatingTabBar(
                items = Tab.entries.map { t ->
                    TabItem(t.label, t.selected, t.unselected, badge = if (t == Tab.Reminders) pending else 0)
                },
                selectedIndex = tab.ordinal,
                onSelect = { tab = Tab.entries[it] },
                background = GroupedList.background,
            )
        },
    ) { padding ->
        // The tab bar floats: content runs underneath it, and lists pad their ends past it.
        val mod = Modifier.padding(top = padding.calculateTopPadding())
        CompositionLocalProvider(LocalBottomBarInset provides padding.calculateBottomPadding()) {
        when (tab) {
            Tab.Deals -> DealsScreen(
                modifier = mod,
                state = vm.deals,
                free = vm.free.data,
                query = vm.dealQuery,
                onQueryChange = vm::updateDealQuery,
                onRefresh = vm::loadDeals,
                onOpen = vm::openDetails,
                onRemind = vm::addReminder,
            )
            Tab.Browse -> BrowseScreen(
                modifier = mod,
                state = vm.catalog,
                total = vm.catalogTotal,
                query = vm.catalogQuery,
                playStationFree = (vm.free.data + vm.loot.data).filter { o ->
                    o.platforms.any { p -> listOf("playstation", "ps4", "ps5").any { p.contains(it, ignoreCase = true) } }
                },
                claimedIds = vm.claimedIds,
                onQueryChange = vm::updateCatalog,
                onLoadMore = { vm.loadCatalog(reset = false) },
                onRefresh = { vm.loadCatalog(reset = true) },
                onOpen = vm::openDetails,
                onOpenLink = openLink,
                onRemind = vm::addReminder,
            )
            Tab.Library -> {
                LaunchedEffect(Unit) { vm.refreshWatched() }
                LibraryScreen(
                    modifier = mod,
                    watched = vm.watched,
                    claimed = vm.claimed,
                    importProgress = vm.importProgress,
                    lastProfile = vm.settings.steamProfile,
                    onRefresh = vm::refreshWatched,
                    onImport = vm::importWishlist,
                    onOpenWatched = { vm.openDetails(it.toOffer()) },
                    onUnwatch = { vm.unwatch(it.gameId) },
                    onOpenClaimed = { g -> vm.openDetails(vm.offerFor(g)) },
                    onUnclaim = vm::unclaim,
                )
            }
            Tab.Reminders -> RemindersScreen(
                modifier = mod,
                reminders = vm.reminders,
                showAdd = vm.showAddReminder,
                onShowAddChange = { vm.showAddReminder = it },
                onAdd = { title, note, time -> vm.addReminder(title, note, time, null) },
                onOpen = openLink,
                onToggleDone = vm::toggleDone,
                onDelete = vm::deleteReminder,
            )
        }
        }
    }
}

private fun openNotificationSettings(context: Context) {
    context.startActivity(
        Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName)
    )
}
