package com.ascend.workout.data.preferences

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import com.ascend.workout.data.security.LockSecretsStore
import com.ascend.workout.domain.model.AppThemeMode
import com.ascend.workout.domain.model.BiologicalSex
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.security.PinHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AppSettings(
    val weightUnit: WeightUnit = WeightUnit.KG,
    val defaultRestSeconds: Int = 90,
    val timerSoundEnabled: Boolean = true,
    val timerVibrationEnabled: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = true,
    val amoledBackgroundEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = true,
    val hasBackupPin: Boolean = false,
    val healthConnectAutoSync: Boolean = false,
    val lastHealthSyncAtMillis: Long = 0L,
    val deloadModeEnabled: Boolean = false,
    val mesocycleBlockStartMillis: Long = 0L,
    val waterDailyGoalMl: Int = 2750,
    val waterReminderEnabled: Boolean = false,
    val waterReminderIntervalMinutes: Int = 120,
    val waterReminderStartHour: Int = 8,
    val waterReminderEndHour: Int = 22
)

data class PhysiqueProfile(
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val age: Int? = null,
    val biologicalSex: BiologicalSex = BiologicalSex.UNSPECIFIED,
    val primaryGoal: String = "Hypertrophy (Muscle Growth)",
    val experienceLevel: String = "Intermediate",
    val daysPerWeek: Int = 4,
    val availableEquipment: Set<Equipment> = setOf(
        Equipment.BARBELL,
        Equipment.DUMBBELL,
        Equipment.CABLE,
        Equipment.MACHINE,
        Equipment.BODYWEIGHT
    ),
    val focusAndNotes: String = ""
)

class UserPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("ascend_prefs", Context.MODE_PRIVATE)
    private val lockStore = LockSecretsStore(context.applicationContext)

    init {
        migrateLegacyLockSecretsIfPresent()
    }

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<PhysiqueProfile> = _profile.asStateFlow()

    private val _hasCompletedOnboarding = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_DONE, false))
    val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()

    private fun loadSettings(): AppSettings {
        val unitName = prefs.getString(KEY_WEIGHT_UNIT, WeightUnit.KG.name)
        val unit = WeightUnit.entries.firstOrNull { it.name == unitName } ?: WeightUnit.KG
        val rest = prefs.getInt(KEY_DEFAULT_REST, 90).coerceIn(15, 600)
        val sound = prefs.getBoolean(KEY_SOUND, true)
        val vibration = prefs.getBoolean(KEY_VIBRATION, true)
        val dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        val amoledBackground = prefs.getBoolean(KEY_AMOLED_BACKGROUND, false)
        val themeModeName = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
        val themeMode = AppThemeMode.entries.firstOrNull { it.name == themeModeName } ?: AppThemeMode.SYSTEM
        val lockSecrets = lockStore.read()
        val hasPin = lockSecrets.hasBackupPin
        val lockEnabled = lockSecrets.appLockEnabled
        val biometricEnabled = lockSecrets.biometricEnabled
        val healthAutoSync = prefs.getBoolean(KEY_HEALTH_AUTO_SYNC, false)
        val lastHealthSync = prefs.getLong(KEY_LAST_HEALTH_SYNC, 0L)
        val deloadMode = prefs.getBoolean(KEY_DELOAD_MODE, false)
        val storedBlockStart = prefs.getLong(KEY_MESOCYCLE_START, 0L)
        val blockStart = if (storedBlockStart > 0L) {
            storedBlockStart
        } else {
            val now = System.currentTimeMillis()
            prefs.edit { putLong(KEY_MESOCYCLE_START, now) }
            now
        }

        return AppSettings(
            weightUnit = unit,
            defaultRestSeconds = rest,
            timerSoundEnabled = sound,
            timerVibrationEnabled = vibration,
            themeMode = themeMode,
            dynamicColorEnabled = dynamicColor,
            amoledBackgroundEnabled = amoledBackground,
            appLockEnabled = lockEnabled,
            biometricLockEnabled = biometricEnabled,
            hasBackupPin = hasPin,
            healthConnectAutoSync = healthAutoSync,
            lastHealthSyncAtMillis = lastHealthSync,
            deloadModeEnabled = deloadMode,
            mesocycleBlockStartMillis = blockStart,
            waterDailyGoalMl = prefs.getInt(KEY_WATER_GOAL_ML, 2750).coerceIn(1000, 8000),
            waterReminderEnabled = prefs.getBoolean(KEY_WATER_REMINDER_ENABLED, false),
            waterReminderIntervalMinutes = prefs.getInt(KEY_WATER_REMINDER_INTERVAL_MIN, 120).coerceIn(30, 360),
            waterReminderStartHour = prefs.getInt(KEY_WATER_REMINDER_START_HOUR, 8).coerceIn(0, 22),
            waterReminderEndHour = prefs.getInt(KEY_WATER_REMINDER_END_HOUR, 22).coerceIn(1, 23)
        )
    }

    private fun loadProfile(): PhysiqueProfile {
        val weight = if (prefs.contains(KEY_PROFILE_WEIGHT_KG)) {
            prefs.getFloat(KEY_PROFILE_WEIGHT_KG, 0f).toDouble().takeIf { it > 0.0 }
        } else null
        val height = if (prefs.contains(KEY_PROFILE_HEIGHT_CM)) {
            prefs.getFloat(KEY_PROFILE_HEIGHT_CM, 0f).toDouble().takeIf { it > 0.0 }
        } else null
        val age = if (prefs.contains(KEY_PROFILE_AGE)) {
            prefs.getInt(KEY_PROFILE_AGE, 0).takeIf { it > 0 }
        } else null
        val sexName = prefs.getString(KEY_PROFILE_SEX, BiologicalSex.UNSPECIFIED.name)
        val sex = BiologicalSex.entries.firstOrNull { it.name == sexName } ?: BiologicalSex.UNSPECIFIED
        val goal = prefs.getString(KEY_PROFILE_GOAL, null) ?: "Hypertrophy (Muscle Growth)"
        val exp = prefs.getString(KEY_PROFILE_EXPERIENCE, null) ?: "Intermediate"
        val days = prefs.getInt(KEY_PROFILE_DAYS, 4).coerceIn(1, 7)
        val equipRaw = prefs.getString(KEY_PROFILE_EQUIPMENT, null)
        val equipment = if (equipRaw == null) {
            setOf(
                Equipment.BARBELL,
                Equipment.DUMBBELL,
                Equipment.CABLE,
                Equipment.MACHINE,
                Equipment.BODYWEIGHT
            )
        } else if (equipRaw.isBlank()) {
            emptySet()
        } else {
            equipRaw.split(",").mapNotNull { token ->
                Equipment.entries.firstOrNull { it.name == token }
            }.toSet()
        }
        val notes = prefs.getString(KEY_PROFILE_NOTES, "") ?: ""

        return PhysiqueProfile(
            weightKg = weight,
            heightCm = height,
            age = age,
            biologicalSex = sex,
            primaryGoal = goal,
            experienceLevel = exp,
            daysPerWeek = days,
            availableEquipment = equipment,
            focusAndNotes = notes
        )
    }

    fun setWeightUnit(unit: WeightUnit) {
        prefs.edit { putString(KEY_WEIGHT_UNIT, unit.name) }
        _settings.update { it.copy(weightUnit = unit) }
    }

    fun setDefaultRestSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(15, 600)
        prefs.edit { putInt(KEY_DEFAULT_REST, clamped) }
        _settings.update { it.copy(defaultRestSeconds = clamped) }
    }

    fun setTimerSoundEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SOUND, enabled) }
        _settings.update { it.copy(timerSoundEnabled = enabled) }
    }

    fun setTimerVibrationEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_VIBRATION, enabled) }
        _settings.update { it.copy(timerVibrationEnabled = enabled) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DYNAMIC_COLOR, enabled) }
        _settings.update { it.copy(dynamicColorEnabled = enabled) }
    }

    fun setAmoledBackgroundEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_AMOLED_BACKGROUND, enabled) }
        _settings.update { it.copy(amoledBackgroundEnabled = enabled) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _settings.update { it.copy(themeMode = mode) }
    }

    fun setHealthConnectAutoSync(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_HEALTH_AUTO_SYNC, enabled) }
        _settings.update { it.copy(healthConnectAutoSync = enabled) }
    }

    fun setLastHealthSyncAt(timestampMillis: Long) {
        prefs.edit { putLong(KEY_LAST_HEALTH_SYNC, timestampMillis) }
        _settings.update { it.copy(lastHealthSyncAtMillis = timestampMillis) }
    }

    fun setDeloadModeEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DELOAD_MODE, enabled) }
        _settings.update { it.copy(deloadModeEnabled = enabled) }
    }

    fun resetMesocycleBlock(startMillis: Long = System.currentTimeMillis()) {
        prefs.edit {
            putLong(KEY_MESOCYCLE_START, startMillis)
            putBoolean(KEY_DELOAD_MODE, false)
        }
        _settings.update {
            it.copy(
                mesocycleBlockStartMillis = startMillis,
                deloadModeEnabled = false
            )
        }
    }

    fun setWaterDailyGoalMl(goalMl: Int) {
        val clamped = goalMl.coerceIn(1000, 8000)
        prefs.edit { putInt(KEY_WATER_GOAL_ML, clamped) }
        _settings.update { it.copy(waterDailyGoalMl = clamped) }
    }

    fun setWaterReminderConfig(
        enabled: Boolean,
        intervalMinutes: Int = _settings.value.waterReminderIntervalMinutes,
        startHour: Int = _settings.value.waterReminderStartHour,
        endHour: Int = _settings.value.waterReminderEndHour
    ) {
        val safeStart = startHour.coerceIn(0, 22)
        val safeEnd = endHour.coerceIn(safeStart + 1, 23)
        val safeInterval = intervalMinutes.coerceIn(30, 360)
        prefs.edit {
            putBoolean(KEY_WATER_REMINDER_ENABLED, enabled)
            putInt(KEY_WATER_REMINDER_INTERVAL_MIN, safeInterval)
            putInt(KEY_WATER_REMINDER_START_HOUR, safeStart)
            putInt(KEY_WATER_REMINDER_END_HOUR, safeEnd)
        }
        _settings.update {
            it.copy(
                waterReminderEnabled = enabled,
                waterReminderIntervalMinutes = safeInterval,
                waterReminderStartHour = safeStart,
                waterReminderEndHour = safeEnd
            )
        }
    }

    fun enableAppLockWithPin(pin: String, enableBiometric: Boolean) {
        val hashed = PinHasher.hashPin(pin)
        lockStore.saveCredentials(
            saltBase64 = hashed.saltBase64,
            hashBase64 = hashed.hashBase64,
            appLockEnabled = true,
            biometricEnabled = enableBiometric
        )
        _settings.update {
            it.copy(
                appLockEnabled = true,
                biometricLockEnabled = enableBiometric,
                hasBackupPin = true
            )
        }
    }

    fun updateBackupPin(newPin: String) {
        val hashed = PinHasher.hashPin(newPin)
        val current = _settings.value
        lockStore.saveCredentials(
            saltBase64 = hashed.saltBase64,
            hashBase64 = hashed.hashBase64,
            appLockEnabled = current.appLockEnabled,
            biometricEnabled = current.biometricLockEnabled
        )
        _settings.update { it.copy(hasBackupPin = true) }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        lockStore.setBiometricEnabled(enabled)
        _settings.update { it.copy(biometricLockEnabled = enabled) }
    }

    fun disableAppLock() {
        lockStore.clearAll()
        _settings.update {
            it.copy(
                appLockEnabled = false,
                hasBackupPin = false
            )
        }
    }

    fun pinCooldownSeconds(): Int {
        val remaining = lockStore.read().pinRetryAtMillis - System.currentTimeMillis()
        return ((remaining.coerceIn(0L, 30_000L) + 999L) / 1000L).toInt()
    }

    @Synchronized
    fun resetPinAttempts() {
        lockStore.savePinRetryState(failures = 0, retryAtMillis = 0L)
    }

    @Synchronized
    fun verifyBackupPin(candidatePin: String): Boolean {
        if (pinCooldownSeconds() > 0) return false
        val secrets = lockStore.read()
        val salt = secrets.pinSaltBase64 ?: return false
        val hash = secrets.pinHashBase64 ?: return false
        if (PinHasher.verifyPin(candidatePin, salt, hash)) {
            resetPinAttempts()
            return true
        }
        val failures = secrets.pinFailures + 1
        if (failures >= 5) {
            lockStore.savePinRetryState(
                failures = 0,
                retryAtMillis = System.currentTimeMillis() + 30_000L,
                useCommit = true
            )
        } else {
            lockStore.savePinRetryState(failures = failures, retryAtMillis = 0L, useCommit = true)
        }
        return false
    }

    private fun migrateLegacyLockSecretsIfPresent() {
        val legacySalt = prefs.getString(KEY_LOCK_PIN_SALT, null)
        val legacyHash = prefs.getString(KEY_LOCK_PIN_HASH, null)
        if (!legacySalt.isNullOrBlank() && !legacyHash.isNullOrBlank()) {
            val enabled = prefs.getBoolean(KEY_LOCK_ENABLED, false)
            val bio = prefs.getBoolean(KEY_LOCK_BIOMETRIC, true)
            val failures = prefs.getInt(KEY_PIN_FAILURES, 0)
            val retryAt = prefs.getLong(KEY_PIN_RETRY_AT, 0L)
            lockStore.saveCredentials(legacySalt, legacyHash, enabled, bio, useCommit = true)
            if (failures > 0 || retryAt > 0L) {
                lockStore.savePinRetryState(failures, retryAt, useCommit = true)
            }
            // Synchronous commit guarantees plaintext legacy lock keys are removed before app startup continues.
            prefs.edit(commit = true) {
                remove(KEY_LOCK_ENABLED)
                remove(KEY_LOCK_BIOMETRIC)
                remove(KEY_LOCK_PIN_SALT)
                remove(KEY_LOCK_PIN_HASH)
                remove(KEY_PIN_FAILURES)
                remove(KEY_PIN_RETRY_AT)
            }
        }
    }

    fun saveProfile(profile: PhysiqueProfile, markOnboardingComplete: Boolean = true) {
        prefs.edit {
            if (profile.weightKg != null && profile.weightKg > 0.0) {
                putFloat(KEY_PROFILE_WEIGHT_KG, profile.weightKg.toFloat())
            } else {
                remove(KEY_PROFILE_WEIGHT_KG)
            }
            if (profile.heightCm != null && profile.heightCm > 0.0) {
                putFloat(KEY_PROFILE_HEIGHT_CM, profile.heightCm.toFloat())
            } else {
                remove(KEY_PROFILE_HEIGHT_CM)
            }
            if (profile.age != null && profile.age > 0) {
                putInt(KEY_PROFILE_AGE, profile.age)
            } else {
                remove(KEY_PROFILE_AGE)
            }
            putString(KEY_PROFILE_SEX, profile.biologicalSex.name)
            putString(KEY_PROFILE_GOAL, profile.primaryGoal)
            putString(KEY_PROFILE_EXPERIENCE, profile.experienceLevel)
            putInt(KEY_PROFILE_DAYS, profile.daysPerWeek.coerceIn(1, 7))
            putString(KEY_PROFILE_EQUIPMENT, profile.availableEquipment.joinToString(",") { it.name })
            putString(KEY_PROFILE_NOTES, profile.focusAndNotes.trim())
            if (markOnboardingComplete) {
                putBoolean(KEY_ONBOARDING_DONE, true)
            }
        }
        _profile.value = profile
        if (markOnboardingComplete) {
            _hasCompletedOnboarding.value = true
        }
    }

    fun skipOnboarding() {
        prefs.edit { putBoolean(KEY_ONBOARDING_DONE, true) }
        _hasCompletedOnboarding.value = true
    }

    companion object {
        private const val KEY_WEIGHT_UNIT = "weight_unit"
        private const val KEY_DEFAULT_REST = "default_rest_seconds"
        private const val KEY_SOUND = "timer_sound_enabled"
        private const val KEY_VIBRATION = "timer_vibration_enabled"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color_enabled"
        private const val KEY_AMOLED_BACKGROUND = "amoled_background_enabled"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_LOCK_BIOMETRIC = "app_lock_biometric"
        private const val KEY_PIN_FAILURES = "pin_failures"
        private const val KEY_PIN_RETRY_AT = "pin_retry_at"
        private const val KEY_LOCK_PIN_SALT = "app_lock_pin_salt"
        private const val KEY_LOCK_PIN_HASH = "app_lock_pin_hash"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_PROFILE_WEIGHT_KG = "profile_weight_kg"
        private const val KEY_PROFILE_HEIGHT_CM = "profile_height_cm"
        private const val KEY_PROFILE_AGE = "profile_age"
        private const val KEY_PROFILE_SEX = "profile_sex"
        private const val KEY_PROFILE_GOAL = "profile_goal"
        private const val KEY_PROFILE_EXPERIENCE = "profile_experience"
        private const val KEY_PROFILE_DAYS = "profile_days"
        private const val KEY_PROFILE_EQUIPMENT = "profile_equipment"
        private const val KEY_PROFILE_NOTES = "profile_notes"
        private const val KEY_HEALTH_AUTO_SYNC = "health_connect_auto_sync"
        private const val KEY_LAST_HEALTH_SYNC = "last_health_sync_at"
        private const val KEY_DELOAD_MODE = "mesocycle_deload_mode"
        private const val KEY_MESOCYCLE_START = "mesocycle_block_start_ms"
        private const val KEY_WATER_GOAL_ML = "water_daily_goal_ml"
        private const val KEY_WATER_REMINDER_ENABLED = "water_reminder_enabled"
        private const val KEY_WATER_REMINDER_INTERVAL_MIN = "water_reminder_interval_min"
        private const val KEY_WATER_REMINDER_START_HOUR = "water_reminder_start_hour"
        private const val KEY_WATER_REMINDER_END_HOUR = "water_reminder_end_hour"
    }
}
