package com.sajith.myfinance.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sajith.myfinance.R

/** Choose one of [options]; choosing closes the dialog. */
@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onDismiss: () -> Unit,
    onChoose: (T) -> Unit
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            options.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(option == selected, role = Role.RadioButton) {
                            onDismiss()
                            onChoose(option)
                        },
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically
                ) {
                    RadioButton(option == selected, onClick = null)
                    Text(optionLabel(option))
                }
            }
        }
    },
    confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } }
)

/** A switch with its name. Tapping anywhere on the row changes it. */
@Composable
fun SwitchRow(text: String, isOn: Boolean, supporting: String? = null, onChange: (Boolean) -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .toggleable(isOn, role = Role.Switch, onValueChange = onChange)
        .heightIn(min = 56.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically
) {
    Column(Modifier.weight(1f)) {
        Text(text)
        if (supporting != null) {
            Text(
                supporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    Switch(isOn, onCheckedChange = null)
}
