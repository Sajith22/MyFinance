package com.sajith.myfinance.data

import com.sajith.myfinance.domain.Recurrence
import com.sajith.myfinance.models.RecurringTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RecurringRepository(
    private val dao: RecurringDao,
    private val now: () -> Long = { System.currentTimeMillis() }
) {

    // The app opening and the daily check may both look for due transactions at once
    private val mutex = Mutex()

    fun observeAll(): Flow<List<RecurringTransaction>> = dao.observeAll()

    /** Adds every transaction that has fallen due. Returns how many there were. */
    suspend fun addDue(): Int = mutex.withLock {
        var added = 0
        dao.getAll().forEach { rule ->
            val due = Recurrence.due(rule, now())
            if (due.isNotEmpty()) dao.addOccurrences(rule.id, due, rule.occurrencesDone + due.size)
            added += due.size
        }
        added
    }

    /** Saves a new rule, and adds its first transactions if they're already due. */
    suspend fun add(rule: RecurringTransaction) {
        dao.save(rule)
        addDue()
    }

    suspend fun update(rule: RecurringTransaction) = dao.save(rule)

    suspend fun setPaused(rule: RecurringTransaction, paused: Boolean) =
        dao.save(if (paused) rule.copy(isPaused = true) else Recurrence.resume(rule, now()))

    /** Stops the rule. Transactions it already added stay. */
    suspend fun delete(id: Long) = dao.deleteById(id)
}
