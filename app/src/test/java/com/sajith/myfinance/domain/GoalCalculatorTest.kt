package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.GoalReminder
import com.sajith.myfinance.testutil.dateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class GoalCalculatorTest {

    private val now = dateOf(2026, 12, 18)

    private fun goal(
        saved: Double,
        date: Calendar? = null,
        reminder: GoalReminder = GoalReminder.NONE,
        lastReminded: Calendar = now
    ) = Goal(1, "Laptop", 1000.0, saved, date?.timeInMillis, reminder, lastReminded.timeInMillis)

    @Test
    fun progress_showsOneHundredOnlyWhenReached() {
        assertEquals(0, GoalCalculator.progressPercent(goal(0.0)))
        assertEquals(99, GoalCalculator.progressPercent(goal(999.99)))
        assertEquals(100, GoalCalculator.progressPercent(goal(1000.0)))
        assertEquals(100, GoalCalculator.progressPercent(goal(5000.0)))
    }

    @Test
    fun neededPerMonth_spreadsWhatIsLeftOverTheMonths() {
        assertEquals(200.0, GoalCalculator.neededPerMonth(goal(400.0, dateOf(2027, 3, 20)), now)!!, 0.001)
        // Due this month: all of it
        assertEquals(600.0, GoalCalculator.neededPerMonth(goal(400.0, dateOf(2026, 12, 30)), now)!!, 0.001)
    }

    @Test
    fun neededPerMonth_isNullWithoutAReasonToSave() {
        assertNull(GoalCalculator.neededPerMonth(goal(400.0), now))
        assertNull(GoalCalculator.neededPerMonth(goal(1000.0, dateOf(2027, 3, 20)), now))
        assertNull(GoalCalculator.neededPerMonth(goal(400.0, dateOf(2026, 12, 1)), now))
    }

    @Test
    fun reminder_isDueAfterItsInterval() {
        assertFalse(GoalCalculator.isReminderDue(goal(0.0, reminder = GoalReminder.WEEKLY, lastReminded = dateOf(2026, 12, 12)), now))
        assertTrue(GoalCalculator.isReminderDue(goal(0.0, reminder = GoalReminder.WEEKLY, lastReminded = dateOf(2026, 12, 11)), now))
        assertFalse(GoalCalculator.isReminderDue(goal(0.0, reminder = GoalReminder.MONTHLY, lastReminded = dateOf(2026, 11, 19)), now))
        assertTrue(GoalCalculator.isReminderDue(goal(0.0, reminder = GoalReminder.MONTHLY, lastReminded = dateOf(2026, 11, 18)), now))
    }

    @Test
    fun reminder_isDueEvenIfTheCheckRunsEarlierInTheDay() {
        val lastEvening = dateOf(2026, 12, 11).apply { set(Calendar.HOUR_OF_DAY, 20) }
        assertTrue(GoalCalculator.isReminderDue(goal(0.0, reminder = GoalReminder.WEEKLY, lastReminded = lastEvening), now))
    }

    @Test
    fun reminder_stopsWhenTurnedOffOrReached() {
        val longAgo = dateOf(2026, 1, 1)
        assertFalse(GoalCalculator.isReminderDue(goal(0.0, reminder = GoalReminder.NONE, lastReminded = longAgo), now))
        assertFalse(GoalCalculator.isReminderDue(goal(1000.0, reminder = GoalReminder.WEEKLY, lastReminded = longAgo), now))
    }
}
