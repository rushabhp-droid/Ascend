package com.ascend.workout.ui.viewmodel

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.local.entity.WorkoutSetWithExercise
import com.ascend.workout.data.preferences.AppSettings
import com.ascend.workout.data.preferences.UserPreferences
import com.ascend.workout.data.repository.AscendRepository
import com.ascend.workout.di.AppContainer
import com.ascend.workout.domain.analytics.MesocycleStatus
import com.ascend.workout.domain.analytics.MuscleRecoveryStatus
import com.ascend.workout.domain.analytics.TrainingAnalytics
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.TimerMode
import com.ascend.workout.domain.overload.OverloadAdvisor
import com.ascend.workout.domain.overload.OverloadSuggestion
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.RoutineSorter
import com.ascend.workout.domain.util.WarmupGenerator
import com.ascend.workout.domain.util.WarmupSetPlan
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.health.HealthConnectSyncManager
import com.ascend.workout.tile.AscendQuickTileService
import com.ascend.workout.timer.RestTimerState
import com.ascend.workout.timer.WorkoutTimerManager
import com.ascend.workout.ui.components.ChartPoint
import com.ascend.workout.widget.AscendWorkoutWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

data class ExerciseGroupUi(
    val order: Int,
    val firstSetId: Long,
    val exercise: ExerciseEntity,
    val sets: List<WorkoutSetWithExercise>,
    val activeWeightKg: Double
)

data class ActiveWorkoutUiState(
    val session: WorkoutSessionEntity,
    val totalSetCount: Int,
    val completedCount: Int,
    val liveVolumeKg: Double,
    val groups: List<ExerciseGroupUi>
)

data class FinishedWorkoutSummary(
    val name: String,
    val durationSeconds: Long,
    val totalVolumeKg: Double,
    val completedSets: Int,
    val prCount: Int
)

data class HomeTelemetryUi(
    val workoutsThisWeek: Int = 0,
    val weeklyGoal: Int = 4,
    val todayWaterMl: Int = 0,
    val waterGoalMl: Int = 2750,
    val unit: WeightUnit = WeightUnit.KG,
    val todayRoutineId: Long? = null,
    val weeklyVolumeKg: Double = 0.0,
    val weeklyWorkingSets: Int = 0,
    val weeklyStreakCount: Int = 0,
    val recentWeeklyVolumePoints: List<ChartPoint> = emptyList()
)

private data class PendingSetUpdate(
    val set: WorkoutSetEntity,
    val weightKg: Double,
    val reps: Int,
    val rpe: Float?,
    val setType: SetType,
    val durationSeconds: Int?,
    val distanceMeters: Double?
)

class WorkoutViewModel(
    private val appContext: Context,
    private val repository: AscendRepository,
    private val preferences: UserPreferences,
    private val timerManager: WorkoutTimerManager,
    private val healthSyncManager: HealthConnectSyncManager
) : ViewModel() {

    val activeSession: StateFlow<WorkoutSessionWithSets?> = repository.observeActiveSession()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeWorkoutUi: StateFlow<ActiveWorkoutUiState?> = activeSession
        .map { session ->
            val current = session ?: return@map null
            var completedCount = 0
            var liveVolumeKg = 0.0
            current.sets.forEach { item ->
                if (item.set.isCompleted) {
                    completedCount++
                    if (!item.set.isWarmup) {
                        liveVolumeKg += item.set.weightKg * item.set.reps
                    }
                }
            }
            val groups = current.sets
                .groupBy { it.set.exerciseOrder to it.exercise }
                .entries
                .sortedBy { it.key.first }
                .map { (key, setList) ->
                    val sortedSets = setList.sortedBy { it.set.setNumber }
                    val activeWeightKg = sortedSets
                        .firstOrNull { !it.set.isWarmup && it.set.setType != SetType.WARMUP && it.set.weightKg > 0.0 }
                        ?.set?.weightKg
                        ?: sortedSets.maxOfOrNull { it.set.weightKg }
                        ?: 0.0
                    ExerciseGroupUi(
                        order = key.first,
                        firstSetId = sortedSets.first().set.id,
                        exercise = key.second,
                        sets = sortedSets,
                        activeWeightKg = activeWeightKg
                    )
                }
            ActiveWorkoutUiState(
                session = current.session,
                totalSetCount = current.sets.size,
                completedCount = completedCount,
                liveVolumeKg = liveVolumeKg,
                groups = groups
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val routines: StateFlow<List<RoutineWithExercises>> = repository.observeRoutines()
        .map { RoutineSorter.sortByDay(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exercises: StateFlow<List<ExerciseEntity>> = repository.observeExercises()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = preferences.settings
    val restTimer: StateFlow<RestTimerState> = timerManager.state

    private val completedSessionsFlow = repository.observeCompletedSessions()
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val todayWaterTotalFlow = flow {
        while (true) {
            val zone = ZoneId.systemDefault()
            val day = LocalDate.now(zone)
            emit(day)
            val tomorrow = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            delay((tomorrow - System.currentTimeMillis()).coerceAtLeast(1L))
        }
    }
        .flatMapLatest { day ->
            val zone = ZoneId.systemDefault()
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            repository.observeWaterIntakeForRange(start, end).map { logs -> day to logs.sumOf { it.amountMl } }
        }
        .distinctUntilChanged()

    val homeTelemetry: StateFlow<HomeTelemetryUi> = combine(
        completedSessionsFlow,
        todayWaterTotalFlow,
        routines,
        settings.map { it.weightUnit to it.waterDailyGoalMl }.distinctUntilChanged(),
        preferences.profile.map { it.daysPerWeek }.distinctUntilChanged()
    ) { sessions, (today, waterMl), routineList, (unit, waterGoalMl), weeklyGoal ->
        val zone = ZoneId.systemDefault()
        val consistency = TrainingAnalytics.computeConsistencySummary(
            sessions, weeklyGoal, today.atStartOfDay(zone).toInstant().toEpochMilli(), zone
        )
        val weeks = consistency.heatmapWeeks.takeLast(8)
        val monday = weeks.last().first().date
        val workingSets = sessions.sumOf { session ->
            val date = Instant.ofEpochMilli(session.session.startedAt).atZone(zone).toLocalDate()
            if (date in monday..today) session.sets.count {
                it.set.isCompleted && !it.set.isWarmup && it.set.setType != SetType.WARMUP
            } else 0
        }
        val dateFormat = DateTimeFormatter.ofPattern("MMM d")
        val todayRoutine = routineList.firstOrNull { RoutineSorter.scheduledWeekday(it) == today.dayOfWeek.value }
            ?: run {
                val rotation = routineList.filter { RoutineSorter.scheduledWeekday(it) == null }
                val lastId = sessions.firstOrNull { it.session.routineId != null }?.session?.routineId
                val previous = rotation.indexOfFirst { it.routine.id == lastId }
                if (rotation.isEmpty()) null else rotation[(previous + 1) % rotation.size]
            }
        HomeTelemetryUi(
            workoutsThisWeek = consistency.workoutsThisWeek,
            weeklyGoal = consistency.weeklyGoal,
            todayWaterMl = waterMl,
            waterGoalMl = waterGoalMl,
            unit = unit,
            todayRoutineId = todayRoutine?.routine?.id,
            weeklyWorkingSets = workingSets,
            weeklyStreakCount = consistency.weeklyStreakCount,
            weeklyVolumeKg = weeks.last().filter { it.date <= today }.sumOf { it.totalVolumeKg },
            recentWeeklyVolumePoints = weeks.map { week ->
                ChartPoint(week.first().date.format(dateFormat), WorkoutMath.toDisplayWeight(
                    week.filter { it.date <= today }.sumOf { it.totalVolumeKg }, unit
                ))
            }
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeTelemetryUi())

    val muscleReadiness: StateFlow<List<MuscleRecoveryStatus>> = completedSessionsFlow
        .map { TrainingAnalytics.computeMuscleReadiness(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mesocycleStatus: StateFlow<MesocycleStatus> = combine(
        completedSessionsFlow,
        settings.map { it.mesocycleBlockStartMillis to it.deloadModeEnabled }.distinctUntilChanged()
    ) { sessions, (blockStart, deloadActive) ->
        TrainingAnalytics.computeMesocycleStatus(
            sessions = sessions,
            blockStartMillis = blockStart,
            deloadModeActive = deloadActive
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MesocycleStatus())

    val canSyncRoutineChanges: StateFlow<Boolean> = combine(activeSession, routines) { session, routineList ->
        val s = session ?: return@combine false
        val rid = s.session.routineId ?: return@combine false
        val template = routineList.firstOrNull { it.routine.id == rid } ?: return@combine false
        val sessionStructure = s.sets
            .groupBy { it.set.exerciseOrder }
            .entries
            .sortedBy { it.key }
            .map { (_, items) ->
                val exId = items.first().exercise.id
                val workingCount = items.count { !it.set.isWarmup && it.set.setType != SetType.WARMUP }.coerceAtLeast(1)
                val ss = items.firstOrNull()?.set?.supersetGroup
                Triple(exId, workingCount, ss)
            }
        val templateStructure = template.exercises
            .sortedBy { it.routineExercise.orderIndex }
            .map {
                Triple(
                    it.exercise.id,
                    it.routineExercise.targetSets.coerceAtLeast(1),
                    it.routineExercise.supersetGroup
                )
            }
        sessionStructure != templateStructure
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _previousHints = MutableStateFlow<Map<Long, List<WorkoutSetEntity>>>(emptyMap())
    val previousHints: StateFlow<Map<Long, List<WorkoutSetEntity>>> = _previousHints.asStateFlow()

    private val activeOverloadTargets = activeSession
        .map { session ->
            session?.let { s ->
                s.session.routineId to s.sets.map { it.exercise }.distinctBy { it.id }
            }
        }
        .distinctUntilChanged()

    val overloadSuggestions: StateFlow<Map<Long, OverloadSuggestion>> = combine(
        activeOverloadTargets,
        previousHints,
        routines,
        settings.map { it.weightUnit to it.deloadModeEnabled }.distinctUntilChanged()
    ) { targetSession, hints, routineList, (unit, deloadActive) ->
        val (routineId, seenExercises) = targetSession ?: return@combine emptyMap()
        val matchedRoutine = routineId?.let { rid ->
            routineList.firstOrNull { it.routine.id == rid }
        }
        val targetsByExercise = matchedRoutine?.exercises
            ?.associateBy({ it.exercise.id }, { it.routineExercise })
            .orEmpty()

        buildMap {
            seenExercises.forEach { exercise ->
                val prev = hints[exercise.id].orEmpty()
                if (prev.isNotEmpty()) {
                    val target = targetsByExercise[exercise.id]
                    val suggestion = OverloadAdvisor.suggest(
                        exercise = exercise,
                        previousWorkingSets = prev,
                        targetRepMin = target?.targetRepMin ?: 8,
                        targetRepMax = target?.targetRepMax ?: 12,
                        unit = unit,
                        deloadMode = deloadActive
                    )
                    if (suggestion != null) {
                        put(exercise.id, suggestion)
                    }
                }
            }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _lastSummary = MutableStateFlow<FinishedWorkoutSummary?>(null)
    val lastSummary: StateFlow<FinishedWorkoutSummary?> = _lastSummary.asStateFlow()

    private val _isRecoveredSession = MutableStateFlow(false)
    val isRecoveredSession: StateFlow<Boolean> = _isRecoveredSession.asStateFlow()

    private val pendingUpdates = ConcurrentHashMap<Long, PendingSetUpdate>()
    private val debounceJobs = ConcurrentHashMap<Long, Job>()
    private var cachedHintsSessionId: Long? = null
    private var initialRecoveryEvaluated = false

    init {
        viewModelScope.launch {
            val existingAtStart = withContext(Dispatchers.IO) {
                repository.getActiveSessionOnce()
            }
            if (!initialRecoveryEvaluated) {
                initialRecoveryEvaluated = true
                if (existingAtStart != null) {
                    _isRecoveredSession.value = true
                }
            }
        }
        viewModelScope.launch {
            activeSession
                .map { session ->
                    session?.let { s -> s.session.id to s.sets.map { it.exercise.id }.distinct() }
                }
                .distinctUntilChanged()
                .collectLatest { sessionExercises ->
                    if (sessionExercises == null) {
                        cachedHintsSessionId = null
                        _previousHints.value = emptyMap()
                        return@collectLatest
                    }
                    val (sessionId, exerciseIds) = sessionExercises
                    val baseMap = if (cachedHintsSessionId == sessionId) {
                        _previousHints.value.toMutableMap()
                    } else {
                        cachedHintsSessionId = sessionId
                        mutableMapOf()
                    }
                    val missingIds = exerciseIds.filter { it !in baseMap }
                    if (missingIds.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            missingIds.forEach { exId ->
                                baseMap[exId] = repository.getLastSessionSetsForExercise(
                                    exerciseId = exId,
                                    excludeSessionId = sessionId
                                )
                            }
                        }
                        _previousHints.value = baseMap
                    }
                }
        }
    }

    fun startEmptyWorkout(name: String = "Quick Workout") {
        initialRecoveryEvaluated = true
        _isRecoveredSession.value = false
        viewModelScope.launch {
            repository.startEmptyWorkout(name)
            refreshSystemSurfaces()
        }
    }

    fun startFromRoutine(routineId: Long) {
        initialRecoveryEvaluated = true
        _isRecoveredSession.value = false
        viewModelScope.launch {
            repository.startWorkoutFromRoutine(routineId)
            refreshSystemSurfaces()
        }
    }

    fun dismissRecoveryBanner() {
        _isRecoveredSession.value = false
    }

    fun flushPendingUpdatesAsync() {
        if (pendingUpdates.isEmpty()) return
        viewModelScope.launch(NonCancellable) {
            flushAllPendingSetUpdates()
        }
    }

    fun quickGenerateWarmups(exercise: ExerciseEntity, exerciseOrder: Int): Boolean {
        val current = activeSession.value ?: return false
        val exerciseSets = current.sets.filter {
            it.exercise.id == exercise.id && it.set.exerciseOrder == exerciseOrder
        }
        val workingWeightKg = exerciseSets
            .firstOrNull { !it.set.isWarmup && it.set.setType != SetType.WARMUP && it.set.weightKg > 0.0 }
            ?.set?.weightKg
            ?: overloadSuggestions.value[exercise.id]?.suggestedWeightKg?.takeIf { it > 0.0 }
            ?: previousHints.value[exercise.id]?.maxOfOrNull { it.weightKg }?.takeIf { it > 0.0 }
            ?: return false

        val plans = WarmupGenerator.generate(workingWeightKg, settings.value.weightUnit)
        if (plans.isEmpty()) return false
        insertWarmupSets(exercise.id, exerciseOrder, plans)
        return true
    }

    fun addExercise(exerciseId: Long) {
        val sessionId = activeSession.value?.session?.id ?: return
        viewModelScope.launch {
            repository.addExerciseToActiveSession(sessionId, exerciseId)
        }
    }

    fun swapExercise(oldExerciseId: Long, exerciseOrder: Int, newExerciseId: Long) {
        val sessionId = activeSession.value?.session?.id ?: return
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            repository.swapExerciseInSession(sessionId, oldExerciseId, exerciseOrder, newExerciseId)
            AscendWorkoutWidget.refresh(appContext)
        }
    }

    fun moveExerciseUp(exerciseOrder: Int) {
        val session = activeSession.value ?: return
        val orders = session.sets.map { it.set.exerciseOrder }.distinct().sorted()
        val idx = orders.indexOf(exerciseOrder)
        if (idx <= 0) return
        val targetOrder = orders[idx - 1]
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            repository.moveExerciseInSession(session.session.id, exerciseOrder, targetOrder)
        }
    }

    fun moveExerciseDown(exerciseOrder: Int) {
        val session = activeSession.value ?: return
        val orders = session.sets.map { it.set.exerciseOrder }.distinct().sorted()
        val idx = orders.indexOf(exerciseOrder)
        if (idx == -1 || idx >= orders.lastIndex) return
        val targetOrder = orders[idx + 1]
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            repository.moveExerciseInSession(session.session.id, exerciseOrder, targetOrder)
        }
    }

    fun updateExerciseCueNotes(exerciseId: Long, cueNotes: String) {
        viewModelScope.launch {
            repository.updateExerciseCueNotes(exerciseId, cueNotes)
        }
    }

    fun setDeloadModeEnabled(enabled: Boolean) = preferences.setDeloadModeEnabled(enabled)

    fun resetMesocycleBlock() = preferences.resetMesocycleBlock()

    fun addSet(exerciseId: Long, exerciseOrder: Int, setType: SetType = SetType.WORKING) {
        val sessionId = activeSession.value?.session?.id ?: return
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            repository.addSetToExerciseInSession(sessionId, exerciseId, exerciseOrder, setType)
            AscendWorkoutWidget.refresh(appContext)
        }
    }

    fun insertWarmupSets(exerciseId: Long, exerciseOrder: Int, warmups: List<WarmupSetPlan>) {
        val sessionId = activeSession.value?.session?.id ?: return
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            repository.insertWarmupSets(sessionId, exerciseId, exerciseOrder, warmups)
            AscendWorkoutWidget.refresh(appContext)
        }
    }

    fun applyOverloadSuggestion(exerciseOrder: Int, suggestion: OverloadSuggestion) {
        val sessionId = activeSession.value?.session?.id ?: return
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            repository.applyOverloadToUncompletedSets(
                sessionId = sessionId,
                exerciseId = suggestion.exerciseId,
                exerciseOrder = exerciseOrder,
                suggestedWeightKg = suggestion.suggestedWeightKg,
                suggestedReps = suggestion.suggestedReps
            )
        }
    }

    fun setExerciseSupersetGroup(exerciseOrder: Int, supersetGroup: Int?) {
        val sessionId = activeSession.value?.session?.id ?: return
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            repository.setExerciseSupersetGroup(sessionId, exerciseOrder, supersetGroup)
        }
    }

    fun updateSet(
        set: WorkoutSetEntity,
        displayWeight: Double,
        reps: Int,
        rpe: Float?,
        setType: SetType,
        durationSeconds: Int? = set.durationSeconds,
        displayDistance: Double? = null
    ) {
        val unit = settings.value.weightUnit
        val canonicalKg = WorkoutMath.toCanonicalKg(displayWeight, unit)
        val canonicalMeters = displayDistance?.let { WorkoutMath.toCanonicalMeters(it, unit) }
            ?: set.distanceMeters
        val pending = PendingSetUpdate(
            set = set,
            weightKg = canonicalKg,
            reps = reps,
            rpe = rpe,
            setType = setType,
            durationSeconds = durationSeconds,
            distanceMeters = canonicalMeters
        )
        pendingUpdates[set.id] = pending
        debounceJobs[set.id]?.cancel()
        debounceJobs[set.id] = viewModelScope.launch {
            delay(180L)
            pendingUpdates.remove(set.id)?.let { item ->
                repository.updateSetValues(
                    set = item.set,
                    weightKg = item.weightKg,
                    reps = item.reps,
                    rpe = item.rpe,
                    setType = item.setType,
                    durationSeconds = item.durationSeconds,
                    distanceMeters = item.distanceMeters
                )
            }
            debounceJobs.remove(set.id)
        }
    }

    fun toggleSetCompleted(set: WorkoutSetEntity, exercise: ExerciseEntity) {
        viewModelScope.launch {
            debounceJobs.remove(set.id)?.cancel()
            val targetSet = pendingUpdates.remove(set.id)?.let { item ->
                val updated = item.set.copy(
                    weightKg = item.weightKg.coerceAtLeast(0.0),
                    reps = item.reps.coerceAtLeast(0),
                    rpe = item.rpe?.coerceIn(5.0f, 10.0f),
                    isWarmup = item.setType == SetType.WARMUP,
                    setType = item.setType,
                    durationSeconds = item.durationSeconds?.coerceAtLeast(0),
                    distanceMeters = item.distanceMeters?.coerceAtLeast(0.0)
                )
                repository.updateSetValues(
                    set = item.set,
                    weightKg = item.weightKg,
                    reps = item.reps,
                    rpe = item.rpe,
                    setType = item.setType,
                    durationSeconds = item.durationSeconds,
                    distanceMeters = item.distanceMeters
                )
                updated
            } ?: set

            val completedNow = repository.toggleSetCompleted(targetSet)
            if (completedNow) {
                val restSec = exercise.defaultRestSeconds.takeIf { it > 0 }
                    ?: settings.value.defaultRestSeconds
                timerManager.start(restSec, exercise.name)
            }
            AscendWorkoutWidget.refresh(appContext)
        }
    }

    fun startTimedSetCountdown(durationSeconds: Int, exerciseName: String) {
        val seconds = durationSeconds.coerceIn(5, 600)
        timerManager.start(seconds, "$exerciseName Hold")
    }

    fun deleteSet(setId: Long) {
        debounceJobs.remove(setId)?.cancel()
        pendingUpdates.remove(setId)
        viewModelScope.launch {
            repository.deleteSet(setId)
            AscendWorkoutWidget.refresh(appContext)
        }
    }

    fun removeExerciseFromSession(exerciseId: Long, exerciseOrder: Int) {
        val sessionId = activeSession.value?.session?.id ?: return
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            repository.removeExerciseFromSession(sessionId, exerciseId, exerciseOrder)
        }
    }

    fun updateSessionName(name: String) {
        val session = activeSession.value?.session ?: return
        viewModelScope.launch {
            repository.updateActiveSessionMeta(session, name, session.notes)
        }
    }

    fun finishWorkout(notes: String, syncRoutineChanges: Boolean = false) {
        val current = activeSession.value ?: return
        viewModelScope.launch {
            flushAllPendingSetUpdates()
            timerManager.skip()
            val routineId = current.session.routineId
            if (syncRoutineChanges && routineId != null) {
                repository.syncSessionStructureToRoutine(current.session.id, routineId)
            }
            val finished = repository.finishActiveWorkout(current.session.id, notes) ?: return@launch
            val refreshedSession = repository.getCompletedSessionsOnce()
                .firstOrNull { it.session.id == finished.id } ?: activeSession.value ?: current
            val completedWorking = refreshedSession.sets.filter { it.set.isCompleted }
            val durationSec = ((finished.finishedAt ?: System.currentTimeMillis()) - finished.startedAt) / 1000L
            _lastSummary.value = FinishedWorkoutSummary(
                name = finished.name,
                durationSeconds = durationSec.coerceAtLeast(0L),
                totalVolumeKg = finished.totalVolumeKg,
                completedSets = completedWorking.size,
                prCount = completedWorking.count { it.set.hasAnyPr }
            )
            healthSyncManager.syncSessionIfAutoEnabled(finished)
            refreshSystemSurfaces()
        }
    }

    fun discardWorkout() {
        val sessionId = activeSession.value?.session?.id ?: return
        debounceJobs.values.forEach { it.cancel() }
        debounceJobs.clear()
        pendingUpdates.clear()
        viewModelScope.launch {
            timerManager.skip()
            repository.discardActiveWorkout(sessionId)
            refreshSystemSurfaces()
        }
    }

    private suspend fun refreshSystemSurfaces() {
        AscendWorkoutWidget.refresh(appContext)
        runCatching {
            TileService.requestListeningState(
                appContext,
                ComponentName(appContext, AscendQuickTileService::class.java)
            )
        }
    }

    private suspend fun flushAllPendingSetUpdates() {
        val keys = pendingUpdates.keys.toList()
        keys.forEach { key ->
            debounceJobs.remove(key)?.cancel()
            pendingUpdates.remove(key)?.let { item ->
                repository.updateSetValues(
                    set = item.set,
                    weightKg = item.weightKg,
                    reps = item.reps,
                    rpe = item.rpe,
                    setType = item.setType,
                    durationSeconds = item.durationSeconds,
                    distanceMeters = item.distanceMeters
                )
            }
        }
    }

    fun dismissSummary() {
        _lastSummary.value = null
    }

    fun quickLogWater(amountMl: Int) {
        viewModelScope.launch {
            repository.logWaterIntake(amountMl)
        }
    }

    fun nudgeSetValues(
        set: WorkoutSetEntity,
        exercise: ExerciseEntity,
        weightDeltaDisplay: Double,
        repsDelta: Int
    ) {
        val unit = settings.value.weightUnit
        val latest = pendingUpdates[set.id]
        val baseWeightKg = latest?.weightKg ?: set.weightKg
        val baseReps = latest?.reps ?: set.reps
        val baseRpe = latest?.rpe ?: set.rpe
        val baseType = latest?.setType ?: if (set.isWarmup && set.setType == SetType.WORKING) SetType.WARMUP else set.setType
        val baseDur = latest?.durationSeconds ?: set.durationSeconds
        val baseDist = latest?.distanceMeters ?: set.distanceMeters

        val newDisplayWeight = if (weightDeltaDisplay != 0.0) {
            (WorkoutMath.toDisplayWeight(baseWeightKg, unit) + weightDeltaDisplay).coerceAtLeast(0.0)
        } else {
            WorkoutMath.toDisplayWeight(baseWeightKg, unit)
        }
        when (exercise.trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> {
                val newReps = (baseReps + repsDelta).coerceIn(0, 999)
                updateSet(set, newDisplayWeight, newReps, baseRpe, baseType, baseDur, null)
            }
            ExerciseTrackingType.TIMED -> {
                val newDur = ((baseDur ?: 0) + repsDelta * 5).coerceIn(0, 3600)
                updateSet(set, newDisplayWeight, baseReps, baseRpe, baseType, newDur, null)
            }
            ExerciseTrackingType.CARDIO -> {
                val displayDist = ((baseDist ?: 0.0).let { WorkoutMath.toDisplayDistance(it, unit) } + weightDeltaDisplay * 0.1).coerceAtLeast(0.0)
                val newDur = ((baseDur ?: 0) + repsDelta * 60).coerceIn(0, 36000)
                updateSet(set, 0.0, baseReps, baseRpe, baseType, newDur, displayDist)
            }
        }
    }

    fun startRestTimer(seconds: Int, label: String = "") = timerManager.start(seconds, label)
    fun startIntervalTimer(
        mode: TimerMode,
        workSeconds: Int,
        restSeconds: Int,
        totalRounds: Int,
        label: String = ""
    ) = timerManager.startInterval(mode, workSeconds, restSeconds, totalRounds, label)

    fun pauseOrResumeRestTimer() = timerManager.pauseOrResume()
    fun adjustRestTimer(deltaSeconds: Int) = timerManager.adjustSeconds(deltaSeconds)
    fun skipRestTimer() = timerManager.skip()

    companion object {
        fun factory(appContext: Context, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WorkoutViewModel(
                        appContext = appContext.applicationContext,
                        repository = container.repository,
                        preferences = container.preferences,
                        timerManager = container.timerManager,
                        healthSyncManager = container.healthSyncManager
                    ) as T
                }
            }
    }
}
