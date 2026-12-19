package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.GoalReminder
import java.util.Calendar

object GoalCalculator {

    fun isReached(goal: Goal) = goal.savedAmount >= goal.targetAmount

    /** 0–100. Only shows 100 once the goal is really reached. */
    fun progressPercent(goal: Goal): Int = when {
        isReached(goal) -> 100
        else -> (goal.savedAmount / goal.targetAmount * 100).toInt().coerceIn(0, 99)
    }

    /**
     * How much to save each month, starting with this one, to reach the goal by its date.
     * Null without a date, once reached, or when the date has passed.
     */
    fun neededPerMonth(goal: Goal, now: Calendar): Double? {
        val targetDate = goal.targetDate ?: return null
        if (isReached(goal) || targetDate < now.timeInMillis) return null
        val target = (now.clone() as Calendar).apply { timeInMillis = targetDate }
        val months = (target.get(Calendar.YEAR) - now.get(Calendar.YEAR)) * 12 +
            target.get(Calendar.MONTH) - now.get(Calendar.MONTH)
        return (goal.targetAmount - goal.savedAmount) / months.coerceAtLeast(1)
    }

    fun isReminderDue(goal: Goal, now: Calendar): Boolean {
        if (isReached(goal)) return false
        val next = (now.clone() as Calendar).apply {
            timeInMillis = goal.lastReminded
            when (goal.reminder) {
                GoalReminder.NONE -> return false
                GoalReminder.WEEKLY -> add(Calendar.DAY_OF_MONTH, 7)
                GoalReminder.MONTHLY -> add(Calendar.MONTH, 1)
            }
            // By the day, not the minute: the daily check doesn't run at exactly the same time
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return now >= next
    }
}
