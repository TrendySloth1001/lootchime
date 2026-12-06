@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.Offer
import kotlinx.coroutines.launch

/** Bottom sheet offering sensible reminder times, plus the M3 date & time pickers. */
@Composable
internal fun RemindSheet(o: Offer, onDismiss: () -> Unit, releaseAt: Long? = null, onPick: (Long) -> Unit) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var pickCustom by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    data class Option(val icon: ImageVector, val label: String, val time: Long)
    val options = buildList {
        if (o.upcoming) add(Option(HugeIcons.CalendarCheckIn01, "When it becomes free", o.startMillis!!))
        if (releaseAt != null && releaseAt > now) add(Option(HugeIcons.Rocket01, "On release day", releaseAt))
        o.endMillis?.let { end ->
            if (end - DAY > now && (o.startMillis == null || end - DAY > o.startMillis)) {
                add(Option(HugeIcons.Hourglass, "1 day before it ends", end - DAY))
            }
            if (end - 3 * HOUR > now) add(Option(HugeIcons.Hourglass, "3 hours before it ends", end - 3 * HOUR))
        }
        add(Option(HugeIcons.Clock01, "In 1 hour", now + HOUR))
        add(Option(HugeIcons.Calendar01, "Tomorrow at 9:00", tomorrowAt9()))
    }

    fun choose(time: Long) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onPick(time) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            "Remind me",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Text(
            o.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
        options.forEach { opt ->
            ListItem(
                headlineContent = { Text(opt.label) },
                supportingContent = { Text(formatTimePlain(context, opt.time)) },
                leadingContent = { Icon(opt.icon, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clickable { choose(opt.time) }
                    .padding(horizontal = 8.dp),
            )
        }
        ListItem(
            headlineContent = { Text("Pick date & time…") },
            leadingContent = { Icon(HugeIcons.Calendar03, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier
                .clickable { pickCustom = true }
                .padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(16.dp))
    }

    if (pickCustom) {
        DateTimePicker(
            initial = now + HOUR,
            onDismiss = { pickCustom = false },
            onPicked = { pickCustom = false; choose(it) },
        )
    }
}
