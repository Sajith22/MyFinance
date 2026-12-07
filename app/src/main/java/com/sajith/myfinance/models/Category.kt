package com.sajith.myfinance.models

data class Category(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val iconResId: Int // Resource ID for category icon
)