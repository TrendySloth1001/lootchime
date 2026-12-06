@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.lootchime.ui.components.AppLogo
import app.lootchime.ui.components.Developer
import app.lootchime.ui.components.GroupHeader
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.GroupedListItem
import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.Icon
import app.lootchime.ui.components.appVersion
import java.util.Calendar

private enum class AboutPage(val title: String) { Main("About"), Sources("Data sources"), Licences("Open-source licences"), Privacy("Privacy") }

private val SOURCES = listOf(
    Triple("Epic Games Store", "Weekly free games", "https://store.epicgames.com/free-games"),
    Triple("GamerPower", "Giveaways and in-game loot", "https://www.gamerpower.com"),
    Triple("CheapShark", "PC deals and price records", "https://www.cheapshark.com"),
    Triple("Steam", "Store pages, reviews, news, player counts", "https://store.steampowered.com"),
    Triple("GOG", "Catalogue and upcoming releases", "https://www.gog.com"),
    Triple("ProtonDB", "Linux and Steam Deck reports", "https://www.protondb.com"),
    Triple("IsThereAnyDeal", "Price history (optional, your key)", "https://isthereanydeal.com"),
    Triple("ExchangeRate-API", "Currency rates", "https://www.exchangerate-api.com"),
)

private val LICENCES = listOf(
    Triple("AndroidX and Jetpack Compose", "Apache License 2.0", "https://developer.android.com/jetpack/androidx"),
    Triple("Media3", "Apache License 2.0", "https://github.com/androidx/media"),
    Triple("Coil", "Apache License 2.0", "https://github.com/coil-kt/coil"),
    Triple("Kotlin Coroutines", "Apache License 2.0", "https://github.com/Kotlin/kotlinx.coroutines"),
    Triple("Hugeicons", "MIT License", "https://github.com/hugeicons/hugeicons-react"),
    Triple("Plus Jakarta Sans, Sora", "SIL Open Font License 1.1", "https://fonts.google.com"),
)

/** About LootChime: version, developer, sources, licences, privacy and the legal note. */
@Composable
fun AboutScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onShowWelcome: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(AboutPage.Main) }
    BackHandler { if (page == AboutPage.Main) onBack() else page = AboutPage.Main }
    val context = LocalContext.current
    val version = remember(context) { appVersion(context) }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text(page.title) },
                navigationIcon = {
                    IconButton(onClick = { if (page == AboutPage.Main) onBack() else page = AboutPage.Main }) {
                        Icon(HugeIcons.ArrowLeft01, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp + padding.calculateBottomPadding()),
        ) {
            when (page) {
                AboutPage.Main -> main(version, onOpen, onShowWelcome) { page = it }
                AboutPage.Sources -> links(SOURCES, onOpen, "LootChime reads public data from these services. It has no server of its own.")
                AboutPage.Licences -> links(LICENCES, onOpen, "LootChime is built with these open-source projects. Thank you to their authors.")
                AboutPage.Privacy -> privacy()
            }
        }
    }
}

private fun LazyListScope.main(version: String, onOpen: (String) -> Unit, onShowWelcome: () -> Unit, go: (AboutPage) -> Unit) {
    item {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 28.dp)) {
            AppLogo(72.dp)
            Spacer(Modifier.height(14.dp))
            Text("LootChime", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Version $version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    item { GroupHeader("Developer") }
    item {
        Row2(0, 2, HugeIcons.Github, Developer.GITHUB, "github.com/${Developer.GITHUB}", external = true) { onOpen(Developer.GITHUB_URL) }
    }
    item {
        Row2(1, 2, HugeIcons.Mail01, "Send feedback", "Report a problem or suggest a feature", external = true) { onOpen(Developer.GITHUB_URL) }
    }
    item { GroupHeader("Information") }
    item { Row2(0, 4, HugeIcons.Database01, "Data sources", null) { go(AboutPage.Sources) } }
    item { Row2(1, 4, HugeIcons.SecurityCheck, "Privacy", null) { go(AboutPage.Privacy) } }
    item { Row2(2, 4, HugeIcons.SourceCodeCircle, "Open-source licences", null) { go(AboutPage.Licences) } }
    item { Row2(3, 4, HugeIcons.BookOpen01, "Welcome screen", null, onClick = onShowWelcome) }
    item {
        Text(
            "LootChime is an independent app and is not affiliated with Valve, Epic Games, GOG, Sony, Microsoft, " +
                "Nintendo or any other store. Game titles, artwork and logos belong to their owners. Prices and offers " +
                "can change at any time; confirm them on the store before buying.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp),
        )
    }
    item {
        Text(
            "© ${Calendar.getInstance().get(Calendar.YEAR)} ${Developer.GITHUB}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
        )
    }
}

private fun LazyListScope.links(rows: List<Triple<String, String, String>>, onOpen: (String) -> Unit, intro: String) {
    item {
        Text(
            intro,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        )
    }
    itemsIndexed(rows) { i, (name, detail, url) ->
        Row2(i, rows.size, null, name, detail, external = true) { onOpen(url) }
    }
}

private val PRIVACY = listOf(
    "No account" to "LootChime works without signing in. There is nothing to register.",
    "Stored on this phone" to "Watched games, claimed games, reminders, settings and an optional IsThereAnyDeal key are kept only in the app's private storage.",
    "No tracking" to "There are no ads, analytics or crash reporters, and nothing is sent to the developer.",
    "Network requests" to "The app fetches public data directly from the services listed under Data sources. They receive the same information as any web browser visiting them.",
    "Deleting your data" to "Clear the app's storage in Android settings, or uninstall it, to remove everything.",
)

private fun LazyListScope.privacy() {
    itemsIndexed(PRIVACY) { i, (title, text) ->
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = if (i == 0) 4.dp else 18.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A plain settings-style row: optional icon, title, optional detail, and a chevron or link mark. */
@Composable
private fun Row2(
    index: Int,
    count: Int,
    icon: ImageVector?,
    title: String,
    detail: String?,
    external: Boolean = false,
    onClick: () -> Unit,
) {
    GroupedListItem(
        index = index, count = count,
        headline = { Text(title) },
        supporting = detail?.let { { Text(it) } },
        leading = icon?.let { { Icon(it, contentDescription = null) } },
        trailing = {
            Icon(
                if (external) HugeIcons.LinkSquare02 else HugeIcons.ArrowRight01,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        },
        onClick = onClick,
    )
}
