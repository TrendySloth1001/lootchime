@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.reminders

import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.LocalBottomBarInset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import app.lootchime.ui.components.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.Reminder
import app.lootchime.ui.components.EmptyState
import app.lootchime.ui.components.GroupHeader
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.formatTimePlain

@Composable
fun RemindersScreen(
    modifier: Modifier,
    reminders: List<Reminder>,
    showAdd: Boolean,
    onShowAddChange: (Boolean) -> Unit,
    onAdd: (String, String, Long) -> Unit,
    onOpen: (String) -> Unit,
    onToggleDone: (Reminder) -> Unit,
    onDelete: (Reminder) -> Unit,
) {
    val now = System.currentTimeMillis()
    val upcoming = reminders.filter { !it.done && it.timeMillis >= now }
    val past = reminders.filter { !it.done && it.timeMillis < now }.sortedByDescending { it.timeMillis }
    val done = reminders.filter { it.done }

    run {
        LazyColumn(
            modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp + LocalBottomBarInset.current),
        ) {
            if (reminders.isEmpty()) item {
                EmptyState(
                    HugeIcons.Notification01,
                    "No reminders yet",
                    "Tap the bell on a free game or deal, or add your own, like \"Steam Winter Sale starts\".",
                )
            }
            reminderSection("Upcoming", upcoming, onOpen, onToggleDone, onDelete)
            reminderSection("Past", past, onOpen, onToggleDone, onDelete)
            reminderSection("Done", done, onOpen, onToggleDone, onDelete)
            if (reminders.isNotEmpty()) item {
                Text(
                    "Swipe left to delete.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                )
            }
        }
    }

    if (showAdd) {
        AddReminderDialog(
            onDismiss = { onShowAddChange(false) },
            onSave = { title, note, time ->
                onAdd(title, note, time)
                onShowAddChange(false)
            },
        )
    }
}

private fun LazyListScope.reminderSection(
    title: String,
    list: List<Reminder>,
    onOpen: (String) -> Unit,
    onToggleDone: (Reminder) -> Unit,
    onDelete: (Reminder) -> Unit,
) {
    if (list.isEmpty()) return
    item(key = "header-$title") { GroupHeader(title) }
    itemsIndexed(list, key = { _, r -> r.id }) { i, r ->
        ReminderRow(
            r,
            shape = GroupedList.shape(i, list.size),
            isLast = i == list.lastIndex,
            onOpen = r.url?.let { u -> { onOpen(u) } },
            onToggleDone = { onToggleDone(r) },
            onDelete = { onDelete(r) },
        )
    }
}

@Composable
private fun ReminderRow(
    r: Reminder,
    shape: Shape,
    isLast: Boolean,
    onOpen: (() -> Unit)?,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val overdue = !r.done && r.timeMillis < System.currentTimeMillis()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        modifier = Modifier
            .padding(bottom = if (isLast) 0.dp else GroupedList.Gap)
            .clip(shape),
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(HugeIcons.Delete02, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = GroupedList.itemColor),
            modifier = if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier,
            leadingContent = { Checkbox(checked = r.done, onCheckedChange = { onToggleDone() }) },
            headlineContent = {
                Text(
                    r.title,
                    textDecoration = if (r.done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingContent = {
                Column {
                    if (r.note.isNotBlank()) Text(r.note, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            HugeIcons.AlarmClock, contentDescription = null, Modifier.size(14.dp),
                            tint = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            formatTimePlain(context, r.timeMillis),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            trailingContent = if (onOpen != null) {
                { Icon(HugeIcons.LinkSquare02, contentDescription = "Open store page") }
            } else null,
        )
    }
}
