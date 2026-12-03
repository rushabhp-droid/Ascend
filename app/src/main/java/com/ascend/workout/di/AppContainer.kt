package com.ascend.workout.di

import android.content.Context
import com.ascend.workout.data.local.AscendDatabase
import com.ascend.workout.data.preferences.UserPreferences
import com.ascend.workout.data.repository.AscendRepository
import com.ascend.workout.data.security.AppLockManager
import com.ascend.workout.health.HealthConnectSyncManager
import com.ascend.workout.hydration.WaterReminderManager
import com.ascend.workout.timer.WorkoutTimerManager

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: AscendDatabase by lazy { AscendDatabase.getInstance(appContext) }
    val preferences: UserPreferences by lazy { UserPreferences(appContext) }
    val repository: AscendRepository by lazy { AscendRepository(database) }
    val timerManager: WorkoutTimerManager by lazy { WorkoutTimerManager(appContext, preferences) }
    val appLockManager: AppLockManager by lazy { AppLockManager(preferences) }
    val healthSyncManager: HealthConnectSyncManager by lazy {
        HealthConnectSyncManager(appContext, preferences, repository)
    }
    val waterReminderManager: WaterReminderManager by lazy {
        WaterReminderManager(appContext, preferences)
    }
}
