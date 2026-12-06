@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.details

import app.lootchime.ui.components.PriceHistoryChart
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.lootchime.data.model.WatchedGame
import app.lootchime.data.model.parseUsd
import app.lootchime.ui.components.LocalCurrency
import app.lootchime.ui.components.money
import app.lootchime.ui.components.moneyUsd
import kotlin.math.ceil

/**
 * Choose when to be alerted about a game's price: at its lowest ever, or at a price the user types
 * (in their own currency; stored in dollars, which is what the stores report).
 */
@Composable
fun WatchSheet(
    title: String,
    nowPrice: String?,
    lowestEver: String?,
    existing: WatchedGame?,
    onDismiss: () -> Unit,
    onSave: (targetUsd: Double?) -> Unit,
    onStop: () -> Unit,
) {
    val currency = LocalCurrency.current
    val perUsd = currency?.perUsd ?: 1.0
    var useTarget by remember { mutableStateOf(existing?.targetUsd != null) }
    var amount by remember {
        val start = existing?.targetUsd ?: parseUsd(nowPrice)?.let { it * 0.8 }
        mutableStateOf(start?.let { "%.0f".format(ceil(it * perUsd)) }.orEmpty())
    }
    val targetUsd = amount.replace(",", ".").toDoubleOrNull()?.let { it / perUsd }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Watch price", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(
                listOfNotNull(nowPrice?.let { "Now ${money(it)}" }, lowestEver?.let { "lowest ever ${money(it)}" }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            existing?.let {
                Spacer(Modifier.padding(top = 4.dp))
                PriceHistoryChart(it.history, it.targetUsd, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.padding(top = 4.dp))
            Column(Modifier.selectableGroup()) {
                Choice("When it hits its lowest price ever", !useTarget) { useTarget = false }
                Choice("When it's at or below my price", useTarget) { useTarget = true }
            }
            if (useTarget) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == ',' } },
                    singleLine = true,
                    label = { Text("My price (${currency?.code ?: "USD"})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        if (currency != null && targetUsd != null) Text("About ${moneyUsd(targetUsd)} in the stores' US prices")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                if (existing != null) {
                    OutlinedButton(onClick = onStop) { Text("Stop watching") }
                    Spacer(Modifier.width(8.dp))
                }
                Button(
                    onClick = { onSave(if (useTarget) targetUsd else null) },
                    enabled = !useTarget || (targetUsd != null && targetUsd > 0),
                ) { Text(if (existing == null) "Watch" else "Save") }
            }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
