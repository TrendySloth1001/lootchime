package app.lootchime.ui.browser

import app.lootchime.ui.components.HugeIcons
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import app.lootchime.ui.components.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.LinkTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Installed browsers, loaded once off the main thread. Null while loading. */
@Composable
fun rememberBrowsers(): List<BrowserApp>? {
    val context = LocalContext.current
    val browsers by produceState<List<BrowserApp>?>(null) {
        value = withContext(Dispatchers.Default) { Browsers.installed(context) }
    }
    return browsers
}

/**
 * "Open with" sheet: in-app browser or any installed browser, optionally in a private tab,
 * with the option to remember the choice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserPickerSheet(
    url: String,
    initialPrivate: Boolean,
    onDismiss: () -> Unit,
    onPick: (target: LinkTarget, private: Boolean, remember: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val browsers = rememberBrowsers()
    val tabsPackage = remember { Browsers.customTabsPackage(context) }
    val tabsBrowser = browsers?.firstOrNull { it.packageName == tabsPackage }
    var private by remember { mutableStateOf(initialPrivate) }
    var always by remember { mutableStateOf(false) }
    val clear = ListItemDefaults.colors(containerColor = Color.Transparent)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 8.dp),
        ) {
            Text("Open with", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
            Text(
                Uri.parse(url).host?.removePrefix("www.") ?: url,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            )

            ListItem(
                headlineContent = { Text("Private tab") },
                supportingContent = { Text("Doesn't keep history, cookies or sign-ins") },
                leadingContent = { Icon(HugeIcons.ViewOff, contentDescription = null) },
                trailingContent = { Switch(checked = private, onCheckedChange = { private = it }) },
                colors = clear,
                modifier = Modifier.clickable { private = !private },
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

            if (browsers == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(24.dp))
            } else {
                val inAppOk = tabsBrowser != null && (!private || tabsBrowser.privateTabs)
                OptionRow(
                    title = "In-app browser",
                    subtitle = when {
                        tabsBrowser == null -> "No browser on this phone supports it"
                        private && !tabsBrowser.privateTabs -> "${tabsBrowser.label} can't open private tabs"
                        else -> "Opens on top of LootChime · ${tabsBrowser.label}"
                    },
                    enabled = inAppOk,
                    leading = { Icon(HugeIcons.Browser, contentDescription = null) },
                    onClick = { onPick(LinkTarget.InApp, private, always) },
                )
                if (browsers.isEmpty()) {
                    OptionRow(
                        title = "No browsers found",
                        subtitle = "Install a web browser to open store pages",
                        enabled = false,
                        leading = { Icon(HugeIcons.Globe02, contentDescription = null) },
                        onClick = {},
                    )
                }
                browsers.forEach { b ->
                    OptionRow(
                        title = b.label,
                        subtitle = when {
                            private && !b.privateTabs -> "Can't open private tabs"
                            b.isDefault -> "Default browser"
                            else -> null
                        },
                        enabled = !private || b.privateTabs,
                        leading = { BrowserIcon(b) },
                        onClick = { onPick(LinkTarget.App(b.packageName), private, always) },
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { always = !always }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Checkbox(checked = always, onCheckedChange = { always = it })
                Column {
                    Text("Always use this choice", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "You can change it in Settings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    title: String,
    subtitle: String?,
    enabled: Boolean,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        leadingContent = leading,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f),
    )
}

@Composable
fun BrowserIcon(browser: BrowserApp, size: Dp = 40.dp) {
    val icon = browser.icon
    if (icon != null) {
        Image(icon, contentDescription = null, modifier = Modifier.size(size))
    } else {
        Icon(HugeIcons.Globe02, contentDescription = null, modifier = Modifier.size(size))
    }
}
