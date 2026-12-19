package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.Categories
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.ui.CategoriesViewModel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.components.FormDialog
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.SectionTitle
import com.sajith.myfinance.ui.components.TextEntry
import com.sajith.myfinance.ui.components.listPadding
import com.sajith.myfinance.ui.labelOf

/** The user's own categories, which they can change, and the built-in ones, which always stay. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val viewModel: CategoriesViewModel = viewModel(factory = CategoriesViewModel.Factory)
    val custom by viewModel.custom.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var type by rememberSaveable { mutableStateOf(TransactionType.EXPENSE) }
    // Empty for a new one, null when the dialog is closed
    var editedName by rememberSaveable { mutableStateOf<String?>(null) }

    Screen(
        stringResource(R.string.categories), onBack,
        onAdd = { editedName = "" }, addLabel = stringResource(R.string.add_category)
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME)
            PrimaryTabRow(types.indexOf(type)) {
                types.forEach { tab ->
                    Tab(tab == type, { type = tab }, text = { Text(stringResource(labelOf(tab))) })
                }
            }
            val own = custom.filter { it.type == type }
            LazyColumn(
                contentPadding = listPadding(PaddingValues(bottom = padding.calculateBottomPadding()))
            ) {
                item("own") {
                    SectionTitle(stringResource(R.string.your_categories))
                    if (own.isEmpty()) {
                        Text(
                            stringResource(R.string.your_categories_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(own, key = { "own ${it.name}" }) { category ->
                    Row(
                        Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically
                    ) {
                        Text(category.name, Modifier.weight(1f))
                        IconButton({ editedName = category.name }) {
                            Icon(Icons.Filled.Edit, stringResource(R.string.edit))
                        }
                    }
                    HorizontalDivider()
                }
                item("built-in") { SectionTitle(stringResource(R.string.built_in_categories)) }
                items(Categories.of(type, emptyList())) { name ->
                    Text(
                        context.categoryLabel(name),
                        Modifier
                            .heightIn(min = 40.dp)
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }

        editedName?.let { oldName ->
            val edited = custom.find { it.name == oldName && it.type == type }
            var name by rememberSaveable(oldName) { mutableStateOf(oldName) }
            var isInvalid by rememberSaveable(oldName) { mutableStateOf(false) }
            FormDialog(
                stringResource(if (edited == null) R.string.add_category else R.string.edit_category),
                onDismiss = { editedName = null },
                onSave = { viewModel.save(edited, name, type).also { isInvalid = !it } },
                onDelete = if (edited != null) ({ viewModel.delete(edited) }) else null
            ) {
                TextEntry(
                    stringResource(R.string.name), name, { name = it; isInvalid = false },
                    error = if (isInvalid) stringResource(R.string.name_invalid) else null,
                    imeAction = ImeAction.Done
                )
                if (edited != null) {
                    Text(
                        stringResource(R.string.delete_category_text),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
