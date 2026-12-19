package com.sajith.myfinance.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.sajith.myfinance.models.Goal
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {

    @Query("SELECT * FROM goals ORDER BY id ASC")
    fun observeAll(): Flow<List<Goal>>

    @Query("SELECT * FROM goals ORDER BY id ASC")
    suspend fun getAll(): List<Goal>

    @Upsert
    suspend fun save(goal: Goal)

    /** Adds to what's saved, or takes from it when [change] is negative, but never below zero. */
    @Query("UPDATE goals SET savedAmount = MAX(0, savedAmount + :change) WHERE id = :id")
    suspend fun changeSaved(id: Long, change: Double)

    @Query("UPDATE goals SET lastReminded = :time WHERE id = :id")
    suspend fun setLastReminded(id: Long, time: Long)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteById(id: Long)
}
