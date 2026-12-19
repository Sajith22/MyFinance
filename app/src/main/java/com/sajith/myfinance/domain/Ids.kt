package com.sajith.myfinance.domain

import java.util.concurrent.atomic.AtomicLong

/**
 * Ids for new rows: the creation time in milliseconds, moved on a little when two are made in the
 * same millisecond. Being times, ids made on different phones don't clash when backups are merged.
 */
object Ids {

    private val last = AtomicLong()

    fun next(): Long {
        while (true) {
            val previous = last.get()
            val id = maxOf(previous + 1, System.currentTimeMillis())
            if (last.compareAndSet(previous, id)) return id
        }
    }
}
