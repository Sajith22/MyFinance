package com.sajith.myfinance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.ui.accountLabel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.labelOf
import com.sajith.myfinance.ui.money
import com.sajith.myfinance.ui.titleOf

/** One transaction in a list. Tap to edit, swipe left to delete. */
@Composable
fun TransactionItem(
    transaction: Transaction,
    currency: String,
    accounts: List<Account>,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    /** Off where the list already has the date as a heading. */
    showDate: Boolean = true
) {
    SwipeToDelete(onDelete, modifier) {
        val context = LocalContext.current
        fun nameOf(id: Long?) = accounts.find { it.id == id }?.let(context::accountLabel)
        val details = listOfNotNull(
            // First, so a long line never cuts it off
            if (showDate) formatDate(transaction.date) else null,
            context.categoryLabel(transaction.category).takeIf { it.isNotEmpty() },
            // With only one account there's nothing to tell apart
            when {
                transaction.type == TransactionType.TRANSFER ->
                    "${nameOf(transaction.accountId) ?: "?"} → ${nameOf(transaction.toAccountId) ?: "?"}"
                accounts.size > 1 -> nameOf(transaction.accountId)
                else -> null
            }
        ).joinToString(" · ")

        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClickLabel = stringResource(R.string.edit), onClick = onClick)
                .padding(vertical = 10.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically
        ) {
            TypeIcon(transaction.type)
            Column(Modifier.weight(1f)) {
                Text(
                    context.titleOf(transaction),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    details,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            val amount = formatMoney(transaction.amount, currency)
            Text(
                when (transaction.type) {
                    TransactionType.INCOME -> "+$amount"
                    TransactionType.EXPENSE -> "−$amount"
                    TransactionType.TRANSFER -> amount
                },
                color = colorOf(transaction.type),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun colorOf(type: TransactionType) = when (type) {
    TransactionType.INCOME -> MaterialTheme.money.income
    TransactionType.EXPENSE -> MaterialTheme.money.expense
    TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
}

@Composable
fun TypeIcon(type: TransactionType) {
    val icon = when (type) {
        TransactionType.INCOME -> R.drawable.ic_income
        TransactionType.EXPENSE -> R.drawable.ic_expense
        TransactionType.TRANSFER -> R.drawable.ic_transfer
    }
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colorOf(type).copy(alpha = 0.12f)),
        Alignment.Center
    ) {
        Icon(painterResource(icon), stringResource(labelOf(type)), tint = colorOf(type))
    }
}

/** Swiping [content] to the left deletes it. Screen readers get a "Delete" action instead. */
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val currentOnDelete by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) currentOnDelete()
            // The row goes away when the database no longer has it; until then it springs back
            false
        }
    )
    val deleteLabel = stringResource(R.string.delete)
    SwipeToDismissBox(
        state = state,
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(deleteLabel) { currentOnDelete(); true })
        },
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                Alignment.CenterEnd
            ) { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.onErrorContainer) }
        }
    ) { content() }
}
