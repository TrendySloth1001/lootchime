package app.lootchime.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.lootchime.ui.Loadable

@Composable
fun ChipRow(
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    leading: (@Composable (String) -> Unit)? = null,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options) { o ->
            val isSelected = o in selected
            FilterChip(
                selected = isSelected,
                onClick = { onToggle(o) },
                label = { Text(o) },
                leadingIcon = when {
                    leading != null -> { { leading(o) } }
                    isSelected -> { { Icon(HugeIcons.Tick02, contentDescription = null, Modifier.size(ChipIconSize)) } }
                    else -> null
                },
            )
        }
    }
}

/** Error / empty states rendered inside the list so pull-to-refresh still works. */
fun LazyListScope.statusItems(state: Loadable<*>, isEmpty: Boolean, emptyIcon: ImageVector, emptyText: String) {
    when {
        state.error != null && isEmpty -> item {
            EmptyState(HugeIcons.CloudOff, "Couldn't load", state.error)
        }
        state.error != null -> item { OfflineBanner(state.savedAt) }
        !state.loading && isEmpty -> item { EmptyState(emptyIcon, emptyText, "Pull down to refresh.") }
    }
}

/** Shown above saved results when the latest refresh failed. */
@Composable
private fun OfflineBanner(savedAt: Long?) {
    val ago = savedAt?.let { System.currentTimeMillis() - it }
    val age = when {
        ago == null -> ""
        ago < HOUR -> " from ${(ago / 60_000).coerceAtLeast(1)} min ago"
        ago < DAY -> " from ${ago / HOUR} h ago"
        else -> " from ${ago / DAY} d ago"
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(HugeIcons.CloudOff, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("You're offline. Showing saved results$age. Pull down to retry.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 64.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        body?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A compact "Sort: Ending soon ▾" button with a menu of [options]. */
@Composable
fun <T> SortMenu(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(onClick = { open = true }) {
            Icon(HugeIcons.Sorting01, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label(selected))
            Icon(HugeIcons.ArrowDown01, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(label(o)) },
                    onClick = { open = false; onSelect(o) },
                    trailingIcon = { if (o == selected) Icon(HugeIcons.Tick02, contentDescription = "Selected") },
                )
            }
        }
    }
}
