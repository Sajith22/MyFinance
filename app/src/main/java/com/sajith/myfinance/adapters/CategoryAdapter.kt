package com.sajith.myfinance.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.sajith.myfinance.R
import com.sajith.myfinance.models.CategorySummary

class CategoryAdapter : RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder>() {

    private var categories: List<CategorySummary> = emptyList()
    private var currencySymbol = ""

    class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val textViewCategory: TextView = itemView.findViewById(R.id.textViewCategory)
        val textViewAmount: TextView = itemView.findViewById(R.id.textViewAmount)
        val textViewPercentage: TextView = itemView.findViewById(R.id.textViewPercentage)
        val progressBar: ProgressBar = itemView.findViewById(R.id.progressBarCategory)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category, parent, false)
        return CategoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        val category = categories[position]
        holder.textViewCategory.text = category.name
        holder.textViewAmount.text = "$currencySymbol${category.amount.format(2)}"
        holder.textViewPercentage.text = "${category.percentage.format(1)}%"
        holder.progressBar.progress = category.percentage.toInt()
    }

    override fun getItemCount() = categories.size

    fun updateCategories(newCategories: List<CategorySummary>, currency: String) {
        categories = newCategories
        currencySymbol = currency
        notifyDataSetChanged()
    }

    // Helper function to format doubles to decimal places
    private fun Double.format(digits: Int) = String.format("%.${digits}f", this)
}