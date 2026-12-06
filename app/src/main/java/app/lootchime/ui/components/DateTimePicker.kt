@file:OptIn(ExperimentalMaterial3Api::class)

package app.lootchime.ui.components

import android.text.format.DateFormat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Calendar
import java.util.TimeZone

@Composable
fun DateTimePicker(initial: Long, onDismiss: () -> Unit, onPicked: (Long) -> Unit) {
    val context = LocalContext.current
    val local = remember { Calendar.getInstance().apply { timeInMillis = initial } }
    var pickingTime by remember { mutableStateOf(false) }
    val todayUtc = remember { localDateAsUtcMidnight(Calendar.getInstance()) }

    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = localDateAsUtcMidnight(local),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
        },
    )
    val timeState = rememberTimePickerState(
        initialHour = local.get(Calendar.HOUR_OF_DAY),
        initialMinute = local.get(Calendar.MINUTE),
        is24Hour = DateFormat.is24HourFormat(context),
    )

    if (!pickingTime) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(enabled = dateState.selectedDateMillis != null, onClick = { pickingTime = true }) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        ) {
            DatePicker(state = dateState)
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Select time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                        timeInMillis = dateState.selectedDateMillis ?: todayUtc
                    }
                    val result = Calendar.getInstance().apply {
                        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), timeState.hour, timeState.minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onPicked(result.timeInMillis)
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Back") } },
        )
    }
}

/** The DatePicker works in UTC-midnight millis; convert a local calendar day to that. */
private fun localDateAsUtcMidnight(local: Calendar): Long =
    Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
