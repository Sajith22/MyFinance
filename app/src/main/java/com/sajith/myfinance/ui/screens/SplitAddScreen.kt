package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.SplitCalculator
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.domain.parseAmount
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.ui.SplitViewModel
import com.sajith.myfinance.ui.UiMessage
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.components.AmountEntry
import com.sajith.myfinance.ui.components.Dropdown
import com.sajith.myfinance.ui.components.LocalMessages
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.SectionTitle
import com.sajith.myfinance.ui.components.SwitchRow
import com.sajith.myfinance.ui.components.TextEntry

/** Add a cost that someone paid for several people. */
@Composable
fun SplitAddScreen(onBack: () -> Unit) {
    val viewModel: SplitViewModel = viewModel(factory = SplitViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val context = LocalContext.current

    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var paidBy by rememberSaveable { mutableLongStateOf(Person.ME) }
    // Who is left out, so everyone is included unless the user says otherwise
    var leftOut by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var isCustom by rememberSaveable { mutableStateOf(false) }
    var customShares by rememberSaveable { mutableStateOf(emptyMap<Long, String>()) }
    var countOwn by rememberSaveable { mutableStateOf(true) }
    var chosenCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaved by rememberSaveable { mutableStateOf(false) }

    Screen(stringResource(R.string.add_shared_expense), onBack) { padding ->
        val current = state ?: return@Screen
        val everyone = listOf(Person.ME) + current.people.map { it.id }
        val sharedBy = everyone - leftOut.toSet()
        val equalShares = parseAmount(amount)?.let { SplitCalculator.equalShares(it, sharedBy) }.orEmpty()
        val category = chosenCategory ?: current.expenseCategories.first()

        fun save() {
            val problem = viewModel.addExpense(
                title, amount, paidBy, sharedBy, customShares.takeIf { isCustom }, category.takeIf { countOwn }
            )
            if (problem != null) {
                messages.show(UiMessage(problem))
            } else {
                isSaved = true
                onBack()
            }
        }

        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            Arrangement.spacedBy(8.dp)
        ) {
            TextEntry(stringResource(R.string.field_title), title, { title = it })
            AmountEntry(stringResource(R.string.amount), amount, { amount = it }, currency = current.currency)
            Dropdown(
                stringResource(R.string.who_paid), everyone, paidBy,
                { context.personName(it, current.people) }, { paidBy = it }
            )

            SectionTitle(stringResource(R.string.who_shares))
            SwitchRow(stringResource(R.string.custom_amounts), isCustom) { isCustom = it }
            everyone.forEach { person ->
                val isIn = person in sharedBy
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .weight(1f)
                            .toggleable(isIn, role = Role.Checkbox) {
                                leftOut = if (isIn) leftOut + person else leftOut - person
                            }
                            .heightIn(min = 48.dp),
                        Arrangement.spacedBy(12.dp),
                        Alignment.CenterVertically
                    ) {
                        Checkbox(isIn, onCheckedChange = null)
                        Text(context.personName(person, current.people))
                    }
                    if (isIn && isCustom) {
                        AmountEntry(
                            stringResource(R.string.amount),
                            customShares[person].orEmpty(),
                            { customShares = customShares + (person to it) },
                            Modifier.width(140.dp),
                            imeAction = ImeAction.Next
                        )
                    } else if (isIn) {
                        equalShares[person]?.let { Text(formatMoney(it, current.currency)) }
                    }
                }
            }

            if (Person.ME in sharedBy) {
                SwitchRow(stringResource(R.string.count_own_share), countOwn) { countOwn = it }
                if (countOwn) {
                    Dropdown(
                        stringResource(R.string.filter_category), current.expenseCategories, category,
                        { context.categoryLabel(it) }, { chosenCategory = it }
                    )
                }
            }
            // The screen takes a moment to close; a second tap mustn't save it twice
            Button(::save, Modifier.fillMaxWidth(), enabled = !isSaved) { Text(stringResource(R.string.save)) }
        }
    }
}
