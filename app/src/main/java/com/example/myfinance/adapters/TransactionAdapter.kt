package com.example.myfinance.adapters

import android.graphics.PorterDuff
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.myfinance.R
import com.example.myfinance.models.Transaction
import com.example.myfinance.models.TransactionType
import com.example.myfinance.utils.PrefsManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransactionAdapter(
    private var transactions: List<Transaction>,
    private val onItemClick: (Transaction) -> Unit,
    private val onDeleteClick: (Transaction) -> Unit,
    private val onEditClick: (Transaction) -> Unit
) : RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    class TransactionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imageViewType: ImageView = itemView.findViewById(R.id.imageViewTransactionType)
        val textViewName: TextView = itemView.findViewById(R.id.textViewTransactionName)
        val textViewCategory: TextView = itemView.findViewById(R.id.textViewCategory)
        val textViewAmount: TextView = itemView.findViewById(R.id.textViewAmount)
        val textViewDate: TextView = itemView.findViewById(R.id.textViewDate)
        val buttonEdit: ImageButton = itemView.findViewById(R.id.buttonEdit)
        val buttonDelete: ImageButton = itemView.findViewById(R.id.buttonDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return TransactionViewHolder(view)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val transaction = transactions[position]
        val context = holder.itemView.context
        val prefsManager = PrefsManager(context)

        // Set transaction icon and color based on type
        if (transaction.type == TransactionType.INCOME) {
            holder.imageViewType.setImageResource(R.drawable.ic_income)
            holder.imageViewType.setColorFilter(
                ContextCompat.getColor(context, R.color.income),
                PorterDuff.Mode.SRC_IN
            )
            holder.textViewAmount.setTextColor(ContextCompat.getColor(context, R.color.income))
        } else {
            holder.imageViewType.setImageResource(R.drawable.ic_expense)
            holder.imageViewType.setColorFilter(
                ContextCompat.getColor(context, R.color.expense),
                PorterDuff.Mode.SRC_IN
            )
            holder.textViewAmount.setTextColor(ContextCompat.getColor(context, R.color.expense))
        }

        // Set text data
        holder.textViewName.text = transaction.title
        holder.textViewCategory.text = transaction.category

        // Format amount with currency
        val amountText = if (transaction.type == TransactionType.INCOME) {
            "+${prefsManager.getCurrency()}${transaction.amount.format(2)}"
        } else {
            "-${prefsManager.getCurrency()}${transaction.amount.format(2)}"
        }
        holder.textViewAmount.text = amountText

        // Format and set date
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        holder.textViewDate.text = dateFormat.format(Date(transaction.date))

        // Set click listeners
        holder.itemView.setOnClickListener { onItemClick(transaction) }
        holder.buttonEdit.setOnClickListener { onEditClick(transaction) }
        holder.buttonDelete.setOnClickListener { onDeleteClick(transaction) }
    }

    override fun getItemCount() = transactions.size

    fun updateTransactions(newTransactions: List<Transaction>) {
        transactions = newTransactions
        notifyDataSetChanged()
    }

    // Helper function to format doubles to 2 decimal places
    private fun Double.format(digits: Int) = String.format("%.${digits}f", this)
}