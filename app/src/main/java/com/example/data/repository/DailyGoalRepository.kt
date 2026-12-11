package com.example.data.repository

import android.content.Context
import com.example.data.local.DailyGoalEntity
import com.example.data.local.JarvisRoomDatabase
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DailyGoalRepository(context: Context) {

    private val database = JarvisRoomDatabase.getInstance(context)
    private val dao = database.dailyGoalDao()

    private val todayString: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    val todayGoals: Flow<List<DailyGoalEntity>> = dao.observeGoalsForDate(todayString)
    val allGoals: Flow<List<DailyGoalEntity>> = dao.observeAllGoals()

    suspend fun addGoal(title: String, category: String = "Productivity"): Long {
        val goal = DailyGoalEntity(
            title = title,
            category = category,
            dateString = todayString,
            isCompleted = false
        )
        return dao.insertGoal(goal)
    }

    suspend fun toggleGoal(id: Long, completed: Boolean) {
        dao.setGoalCompletion(id, completed)
    }

    suspend fun deleteGoal(id: Long) {
        dao.deleteGoalById(id)
    }
}
