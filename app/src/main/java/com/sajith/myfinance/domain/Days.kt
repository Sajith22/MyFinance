package com.sajith.myfinance.domain

import java.util.Calendar
import java.util.TimeZone

/** Date pickers give and take each day as midnight UTC, which isn't midnight on the phone. */
object Days {

    private val utc = TimeZone.getTimeZone("UTC")

    /** The day [millis] falls on in [zone], as a picker wants it. */
    fun toPicker(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val local = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return Calendar.getInstance(utc).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /** The day chosen in a picker, at the same time of day as [timeOf]. */
    fun fromPicker(dayUtc: Long, timeOf: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val day = Calendar.getInstance(utc).apply { timeInMillis = dayUtc }
        return Calendar.getInstance(zone).apply {
            timeInMillis = timeOf
            set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
}
