@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.settings

import app.lootchime.ui.components.HugeIcons
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import app.lootchime.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.lootchime.data.local.AppSettings
import app.lootchime.data.model.LinkTarget
import app.lootchime.data.model.PlatformGroups
import app.lootchime.ui.browser.BrowserApp
import app.lootchime.ui.browser.BrowserIcon
import app.lootchime.ui.browser.rememberBrowsers
import app.lootchime.ui.components.GroupHeader
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.GroupedListItem
import app.lootchime.ui.components.PlatformMark
import app.lootchime.ui.components.formatTimePlain

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onTest: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    currencyCodes: List<String>,
    onCurrencyChange: (String) -> Unit,
    onImportWishlist: () -> Unit,
    onOpenLink: (String) -> Unit = {},
    onShowWelcome: () -> Unit = {},
) {
    val context = LocalContext.current
    var notify by remember { mutableStateOf(settings.notifyNewFree) }
    var watched by remember { mutableStateOf(settings.watchedPlatforms) }
    var linkTarget by remember { mutableStateOf(settings.linkTarget) }
    var privateTabs by remember { mutableStateOf(settings.privateTabs) }
    var choosingBrowser by remember { mutableStateOf(false) }
    var lastCall by remember { mutableStateOf(settings.lastCallAlerts) }
    var priceAlerts by remember { mutableStateOf(settings.priceAlerts) }
    var currency by remember { mutableStateOf(settings.currency) }
    var choosingCurrency by remember { mutableStateOf(false) }
    var itadKey by remember { mutableStateOf(settings.itadKey) }
    var editingKey by remember { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    if (about) {
        AboutScreen(onBack = { about = false }, onOpen = onOpenLink, onShowWelcome = onShowWelcome)
        return
    }
    val browsers = rememberBrowsers().orEmpty()
    val lastCheck = settings.lastCheckMillis

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(HugeIcons.ArrowLeft01, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = GroupedList.background.copy(alpha = 0.9f)),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        ) {
            item {
                fun toggle(on: Boolean) { notify = on; settings.notifyNewFree = on }
                GroupedListItem(
                    index = 0, count = 3,
                    headline = { Text("New free game alerts") },
                    supporting = {
                        Text(
                            "Checks about every 4 hours" +
                                if (lastCheck > 0) " · last ${formatTimePlain(context, lastCheck)}" else ""
                        )
                    },
                    leading = { Icon(HugeIcons.Notification03, contentDescription = null) },
                    trailing = { Switch(checked = notify, onCheckedChange = ::toggle) },
                    onClick = { toggle(!notify) },
                )
            }

            item {
                fun toggle(on: Boolean) { lastCall = on; settings.lastCallAlerts = on }
                GroupedListItem(
                    index = 1, count = 3,
                    headline = { Text("Last-call alerts") },
                    supporting = { Text("When a free game you haven't claimed ends within 12 hours") },
                    leading = { Icon(HugeIcons.Hourglass, contentDescription = null) },
                    trailing = { Switch(checked = lastCall, onCheckedChange = ::toggle) },
                    onClick = { toggle(!lastCall) },
                )
            }
            item {
                fun toggle(on: Boolean) { priceAlerts = on; settings.priceAlerts = on }
                GroupedListItem(
                    index = 2, count = 3,
                    headline = { Text("Price drop alerts") },
                    supporting = { Text("When a game you watch hits your price or its lowest ever") },
                    leading = { Icon(HugeIcons.ChartDecrease, contentDescription = null) },
                    trailing = { Switch(checked = priceAlerts, onCheckedChange = ::toggle) },
                    onClick = { toggle(!priceAlerts) },
                )
            }

            item { GroupHeader("Alert me for these platforms") }
            itemsIndexed(PlatformGroups.ALL) { i, g ->
                val checked = g in watched
                fun toggle() {
                    watched = if (checked) watched - g else watched + g
                    settings.watchedPlatforms = watched
                }
                GroupedListItem(
                    index = i, count = PlatformGroups.ALL.size,
                    headline = { Text(g) },
                    leading = { Checkbox(checked = checked, enabled = notify, onCheckedChange = { toggle() }) },
                    trailing = {
                        PlatformMark(
                            g,
                            if (g == "Mobile") HugeIcons.SmartPhone01 else HugeIcons.Computer,
                            modifier = Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = if (notify) ::toggle else null,
                )
            }

            item { GroupHeader("Prices") }
            item {
                GroupedListItem(
                    index = 0, count = 3,
                    headline = { Text("Currency") },
                    supporting = { Text(currencyLabel(currency) + " · converted from US store prices, approximate") },
                    leading = { Icon(HugeIcons.MoneyExchange01, contentDescription = null) },
                    onClick = { choosingCurrency = true },
                )
            }
            item {
                GroupedListItem(
                    index = 1, count = 3,
                    headline = { Text("Import Steam wishlist") },
                    supporting = { Text(settings.steamProfile?.let { "Last imported from $it" } ?: "Watch prices of every game on your wishlist") },
                    leading = { PlatformMark("Steam", HugeIcons.Computer, Modifier.size(24.dp)) },
                    onClick = onImportWishlist,
                )
            }
            item {
                GroupedListItem(
                    index = 2, count = 3,
                    headline = { Text("Full price history") },
                    supporting = {
                        Text(
                            if (itadKey.isNotBlank()) "On · years of prices from IsThereAnyDeal"
                            else "Add your free IsThereAnyDeal API key to see years of prices on every game"
                        )
                    },
                    leading = { Icon(HugeIcons.ChartLineData01, contentDescription = null) },
                    onClick = { editingKey = true },
                )
            }

            item { GroupHeader("Links") }
            item {
                GroupedListItem(
                    index = 0, count = 2,
                    headline = { Text("Open store links with") },
                    supporting = { Text(targetLabel(linkTarget, browsers)) },
                    leading = { Icon(HugeIcons.Browser, contentDescription = null) },
                    onClick = { choosingBrowser = true },
                )
            }
            item {
                fun toggle(on: Boolean) { privateTabs = on; settings.privateTabs = on }
                GroupedListItem(
                    index = 1, count = 2,
                    headline = { Text("Private tabs") },
                    supporting = { Text("Open links without keeping history or cookies, in browsers that support it") },
                    leading = { Icon(HugeIcons.ViewOff, contentDescription = null) },
                    trailing = { Switch(checked = privateTabs, onCheckedChange = ::toggle) },
                    onClick = { toggle(!privateTabs) },
                )
            }

            item { GroupHeader("More") }
            item {
                GroupedListItem(
                    index = 0, count = 3,
                    headline = { Text("Android notification settings") },
                    supporting = { Text("Sound, vibration, pop-ups and lock screen") },
                    leading = { Icon(HugeIcons.LinkSquare02, contentDescription = null) },
                    onClick = onOpenSystemSettings,
                )
            }
            item {
                GroupedListItem(
                    index = 1, count = 3,
                    headline = { Text("Send test alerts") },
                    supporting = { Text("Sample free-game and price-drop alerts now, and a test reminder in 1 minute") },
                    leading = { Icon(HugeIcons.Labs, contentDescription = null) },
                    onClick = { onTest(); onBack() },
                )
            }
            item {
                GroupedListItem(
                    index = 2, count = 3,
                    headline = { Text("About LootChime") },
                    supporting = { Text("Version ${app.lootchime.ui.components.appVersion(context)} · developer, data sources, privacy and licences") },
                    leading = { Icon(HugeIcons.InformationCircle, contentDescription = null) },
                    trailing = { Icon(HugeIcons.ArrowRight01, contentDescription = null) },
                    onClick = { about = true },
                )
            }
        }
    }

    if (choosingCurrency) {
        CurrencyDialog(
            current = currency,
            codes = currencyCodes,
            onDismiss = { choosingCurrency = false },
            onPick = { currency = it; onCurrencyChange(it); choosingCurrency = false },
        )
    }

    if (editingKey) {
        ItadKeyDialog(
            current = itadKey,
            onDismiss = { editingKey = false },
            onSave = { itadKey = it.trim(); settings.itadKey = it; editingKey = false },
            onOpen = { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://isthereanydeal.com/apps/my/"))) },
        )
    }

    if (choosingBrowser) {
        LinkTargetDialog(
            current = linkTarget,
            browsers = browsers,
            onDismiss = { choosingBrowser = false },
            onPick = { linkTarget = it; settings.linkTarget = it; choosingBrowser = false },
        )
    }
}

private fun targetLabel(target: LinkTarget, browsers: List<BrowserApp>): String = when (target) {
    LinkTarget.Ask -> "Ask every time"
    LinkTarget.InApp -> "In-app browser"
    is LinkTarget.App -> browsers.firstOrNull { it.packageName == target.packageName }?.label ?: "Saved browser"
}

/** Single-choice dialog: ask every time, in-app browser, or one of the installed browsers. */
@Composable
private fun LinkTargetDialog(
    current: LinkTarget,
    browsers: List<BrowserApp>,
    onDismiss: () -> Unit,
    onPick: (LinkTarget) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open store links with") },
        text = {
            LazyColumn(Modifier.selectableGroup()) {
                item {
                    TargetOption("Ask every time", current == LinkTarget.Ask, { onPick(LinkTarget.Ask) }) {
                        Icon(HugeIcons.HelpCircle, contentDescription = null)
                    }
                }
                item {
                    TargetOption("In-app browser", current == LinkTarget.InApp, { onPick(LinkTarget.InApp) }) {
                        Icon(HugeIcons.Browser, contentDescription = null)
                    }
                }
                items(browsers, key = { it.packageName }) { b ->
                    val target = LinkTarget.App(b.packageName)
                    TargetOption(b.label, current == target, { onPick(target) }) { BrowserIcon(b, size = 24.dp) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TargetOption(label: String, selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Row(Modifier.padding(start = 16.dp, end = 12.dp)) { icon() }
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

private val COMMON_CURRENCIES = listOf("USD", "EUR", "GBP", "INR", "CAD", "AUD", "BRL", "JPY", "TRY", "PLN")

private fun currencyName(code: String): String =
    runCatching { java.util.Currency.getInstance(code).displayName }.getOrDefault(code)

private fun currencyLabel(setting: String): String =
    if (setting == "auto") "Phone's region (${app.lootchime.ui.components.localCurrencyCode()})" else "${currencyName(setting)} ($setting)"

/** Phone's region, then common currencies, then every other one we have a rate for. */
@Composable
private fun CurrencyDialog(current: String, codes: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val all = listOf("auto") + (COMMON_CURRENCIES + codes.filter { it !in COMMON_CURRENCIES }).distinct()
        .filter { runCatching { java.util.Currency.getInstance(it) }.isSuccess }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Show prices in") },
        text = {
            LazyColumn(Modifier.selectableGroup()) {
                items(all, key = { it }) { code ->
                    TargetOption(if (code == "auto") currencyLabel(code) else "${currencyName(code)} ($code)", current == code, { onPick(code) }) {}
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Where the user pastes their own IsThereAnyDeal key. The app never makes one for them. */
@Composable
private fun ItadKeyDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit, onOpen: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(HugeIcons.ChartLineData01, contentDescription = null) },
        title = { Text("Full price history") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "IsThereAnyDeal keeps years of prices from dozens of PC stores. Sign in there, register an app " +
                        "(any name) and paste its API key here. It's free and stays on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) { Text("Open isthereanydeal.com/apps/my") }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("API key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = {
            if (current.isNotBlank()) TextButton(onClick = { onSave("") }) { Text("Remove") }
            else TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
