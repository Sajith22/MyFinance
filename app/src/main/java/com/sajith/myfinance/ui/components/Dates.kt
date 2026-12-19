package com.sajith.myfinance.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.DateRange
import com.sajith.myfinance.domain.Days
import java.text.DateFormat
import java.util.Date
import java.util.Locale

fun formatDate(millis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(millis))

/** A button that shows the date and opens a calendar. [onClear] adds a way to remove the date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateButton(
    label: String,
    date: Long?,
    onPick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    OutlinedButton({ isOpen = true }, modifier.fillMaxWidth()) {
        Icon(Icons.Filled.DateRange, null)
        Text("  " + if (date == null) label else "$label: ${formatDate(date)}")
    }
    if (!isOpen) return

    val state = rememberDatePickerState(Days.toPicker(date ?: System.currentTimeMillis()))
    DatePickerDialog(
        onDismissRequest = { isOpen = false },
        confirmButton = {
            TextButton({
                state.selectedDateMillis?.let { onPick(Days.fromPicker(it, date ?: System.currentTimeMillis())) }
                isOpen = false
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            Row {
                if (onClear != null && date != null) {
                    TextButton({ onClear(); isOpen = false }) { Text(stringResource(R.string.no_date)) }
                }
                TextButton({ isOpen = false }) { Text(stringResource(R.string.cancel)) }
            }
        }
    ) { DatePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeDialog(onDismiss: () -> Unit, onPick: (DateRange) -> Unit) {
    val state = rememberDateRangePickerState()
    val first = state.selectedStartDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = first != null,
                onClick = {
                    if (first != null) onPick(DateRange.ofPickedDays(first, state.selectedEndDateMillis ?: first))
                    onDismiss()
                }
            ) { Text(stringResource(R.string.apply)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } }
    ) { DateRangePicker(state, Modifier.weight(1f)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(minutesOfDay: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(minutesOfDay / 60, minutesOfDay % 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ onPick(state.hour * 60 + state.minute); onDismiss() }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
        text = { Box(Modifier.fillMaxWidth(), Alignment.Center) { TimePicker(state) } }
    )
}
