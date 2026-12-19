package com.sajith.myfinance.domain

import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.SharedExpense
import kotlin.math.abs
import kotlin.math.roundToLong

/** [from] should give [to] this [amount]. */
data class Repayment(val from: Long, val to: Long, val amount: Double)

/** The sums behind splitting costs. Works in cents, so shares always add up exactly. */
object SplitCalculator {

    /** Splits [amount] evenly. Cents that don't divide go to the first people in the list. */
    fun equalShares(amount: Double, people: List<Long>): Map<Long, Double> {
        if (people.isEmpty()) return emptyMap()
        val cents = toCents(amount)
        val each = cents / people.size
        val left = cents % people.size
        return people.withIndex().associate { (i, person) ->
            person to (each + if (i < left) 1 else 0) / 100.0
        }
    }

    fun addsUpTo(amount: Double, shares: Collection<Double>): Boolean =
        shares.sumOf(::toCents) == toCents(amount)

    /** What each person is owed (above zero) or owes (below zero). People who are even are left out. */
    fun balances(expenses: List<SharedExpense>, shares: List<ExpenseShare>): Map<Long, Double> {
        val cents = mutableMapOf<Long, Long>()
        val known = expenses.associateBy { it.id }
        // From the shares, not the expense's amount, so everyone's balances always add up to zero
        shares.forEach { share ->
            val paidBy = known[share.expenseId]?.paidBy ?: return@forEach
            val owed = toCents(share.amount)
            cents[paidBy] = (cents[paidBy] ?: 0) + owed
            cents[share.personId] = (cents[share.personId] ?: 0) - owed
        }
        return cents.filterValues { it != 0L }.mapValues { it.value / 100.0 }
    }

    /** A short list of payments that settles everyone's [balances]. */
    fun repayments(balances: Map<Long, Double>): List<Repayment> {
        val left = balances.mapValues { toCents(it.value) }.filterValues { it != 0L }.toMutableMap()
        val result = mutableListOf<Repayment>()
        while (true) {
            // The person who owes the most pays the person owed the most; each step settles one of them
            val debtor = left.minByOrNull { it.value }?.takeIf { it.value < 0 } ?: break
            val creditor = left.maxByOrNull { it.value }?.takeIf { it.value > 0 } ?: break
            val paid = minOf(abs(debtor.value), creditor.value)
            val (from, to) = debtor.key to creditor.key
            result += Repayment(from, to, paid / 100.0)
            left[from] = left.getValue(from) + paid
            left[to] = left.getValue(to) - paid
        }
        return result
    }

    private fun toCents(amount: Double): Long = (amount * 100).roundToLong()
}
