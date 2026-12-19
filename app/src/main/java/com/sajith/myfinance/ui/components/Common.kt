package com.sajith.myfinance.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.BudgetAlert
import com.sajith.myfinance.domain.BudgetStatus
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.ui.money

/** One line that shrinks when it's too wide, for narrow places: some languages have longer words. */
@Composable
fun FittingText(text: String, style: TextStyle, modifier: Modifier = Modifier, fontWeight: FontWeight? = null) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    Text(
        text,
        modifier,
        fontSize = style.fontSize * scale,
        fontWeight = fontWeight,
        letterSpacing = if (scale < 1f) 0.sp else style.letterSpacing,
        softWrap = false,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && scale > 0.7f) scale -= 0.06f },
        style = style
    )
}

/** A screen with a title bar. [onBack] adds a back arrow. [onAdd] adds a round "+" button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    onAdd: (() -> Unit)? = null,
    addLabel: String = stringResource(R.string.add),
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                        }
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        },
        snackbarHost = { SnackbarHost(LocalMessages.current.host) },
        floatingActionButton = {
            if (onAdd != null) {
                FloatingActionButton(onClick = onAdd) { Icon(Icons.Filled.Add, addLabel) }
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing,
        content = content
    )
}

/** Space around a scrolling list, with room at the end for the "+" button. */
fun listPadding(screen: PaddingValues) = PaddingValues(
    start = 16.dp, end = 16.dp, top = screen.calculateTopPadding() + 4.dp,
    bottom = screen.calculateBottomPadding() + 96.dp
)

@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val body: @Composable ColumnScope.() -> Unit = { Column(Modifier.padding(16.dp), content = content) }
    if (onClick != null) {
        Card(onClick, modifier.fillMaxWidth(), colors = colors, content = body)
    } else {
        Card(modifier.fillMaxWidth(), colors = colors, content = body)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier
        .padding(top = 16.dp, bottom = 4.dp)
        .semantics { heading() },
    style = MaterialTheme.typography.titleMedium
)

/** Shown where a list would be, when there's nothing in it. */
@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painterResource(icon), null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary
        )
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null) Button(onAction, Modifier.padding(top = 8.dp)) { Text(actionLabel) }
    }
}

/** A field that opens a list to choose from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Dropdown(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    /** What the field says while [selected] is null. */
    noneLabel: String = ""
) {
    var isOpen by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(isOpen, { isOpen = it }, modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selected?.let { optionLabel(it) } ?: noneLabel,
            onValueChange = {},
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(isOpen) }
        )
        ExposedDropdownMenu(isOpen, { isOpen = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        isOpen = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
fun TextEntry(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Next
) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    modifier = modifier.fillMaxWidth(),
    label = { Text(label) },
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    singleLine = true,
    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = imeAction)
)

@Composable
fun AmountEntry(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    currency: String? = null,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Done
) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    modifier = modifier.fillMaxWidth(),
    label = { Text(label) },
    prefix = currency?.let { { Text("$it ") } },
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction)
)

/** A dialog with a few fields. It closes only when [onSave] returns true. */
@Composable
fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    onSave: () -> Boolean,
    onDelete: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content) },
    confirmButton = {
        TextButton({ if (onSave()) onDismiss() }) { Text(stringResource(R.string.save)) }
    },
    dismissButton = {
        Row {
            if (onDelete != null) {
                TextButton({ onDismiss(); onDelete() }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    }
)

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirmLabel) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } }
)

/** How much of a budget is used: a bar, the amounts, and a warning in words when it's nearly gone. */
@Composable
fun BudgetMeter(status: BudgetStatus, currency: String, modifier: Modifier = Modifier) {
    val color = when (status.alert) {
        BudgetAlert.OVER_LIMIT -> MaterialTheme.colorScheme.error
        BudgetAlert.NEAR_LIMIT -> MaterialTheme.money.warning
        null -> MaterialTheme.colorScheme.primary
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MeterBar(status.progressPercent / 100f, color)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(
                stringResource(
                    R.string.amount_of,
                    formatMoney(status.spent, currency),
                    formatMoney(status.budget, currency)
                ),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            Text("${status.progressPercent}%", style = MaterialTheme.typography.bodyMedium)
        }
        if (status.alert != null) {
            val left = status.budget - status.spent
            Text(
                if (left > 0) stringResource(R.string.budget_left, formatMoney(left, currency))
                else stringResource(R.string.budget_over_by, formatMoney(-left, currency)),
                color = color,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** A plain horizontal bar, filled from 0 to 1. The text next to it says the same in numbers. */
@Composable
fun MeterBar(
    fraction: Float,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) = LinearProgressIndicator(
    progress = { fraction.coerceIn(0f, 1f) },
    modifier = modifier
        .fillMaxWidth()
        .semantics(mergeDescendants = true) {},
    color = color,
    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    strokeCap = StrokeCap.Round,
    gapSize = 0.dp,
    drawStopIndicator = {}
)
