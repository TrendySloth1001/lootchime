@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.reminders

import app.lootchime.ui.components.HugeIcons
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import app.lootchime.ui.components.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.lootchime.ui.components.DateTimePicker
import app.lootchime.ui.components.HOUR
import app.lootchime.ui.components.formatTimePlain
import app.lootchime.ui.components.tomorrowAt9

@Composable
fun AddReminderDialog(onDismiss: () -> Unit, onSave: (String, String, Long) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var time by remember { mutableStateOf(System.currentTimeMillis() + HOUR) }
    var picking by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(HugeIcons.BellPlus, contentDescription = null) },
        title = { Text("New reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Title") }, placeholder = { Text("Steam Winter Sale starts") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(),
                )
                InputChip(
                    selected = true,
                    onClick = { picking = true },
                    label = { Text(formatTimePlain(context, time)) },
                    leadingIcon = { Icon(HugeIcons.Calendar03, contentDescription = null, Modifier.size(18.dp)) },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    QuickTime("+10 min") { time = System.currentTimeMillis() + 10 * 60_000 }
                    QuickTime("+1 hour") { time = System.currentTimeMillis() + HOUR }
                    QuickTime("Tomorrow 9 am") { time = tomorrowAt9() }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = { onSave(title.trim(), note.trim(), time) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (picking) {
        DateTimePicker(initial = time, onDismiss = { picking = false }, onPicked = { time = it; picking = false })
    }
}

@Composable
private fun QuickTime(label: String, onClick: () -> Unit) {
    FilterChip(selected = false, onClick = onClick, label = { Text(label) })
}
