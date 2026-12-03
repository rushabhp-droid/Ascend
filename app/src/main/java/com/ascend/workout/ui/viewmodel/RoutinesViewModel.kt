package com.ascend.workout.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.preferences.PhysiqueProfile
import com.ascend.workout.data.preferences.UserPreferences
import com.ascend.workout.data.repository.AscendRepository
import com.ascend.workout.data.repository.RoutineExerciseInput
import com.ascend.workout.di.AppContainer
import com.ascend.workout.domain.ai.AiParseResult
import com.ascend.workout.domain.ai.AiPromptConfig
import com.ascend.workout.domain.ai.AiRoutineCodec
import com.ascend.workout.domain.ai.ParsedRoutineDraft
import com.ascend.workout.domain.model.BiologicalSex
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.RoutineSource
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.RoutineSorter
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.widget.AscendWorkoutWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RoutinesViewModel(
    private val appContext: Context,
    private val repository: AscendRepository,
    private val preferences: UserPreferences
) : ViewModel() {

    val routines: StateFlow<List<RoutineWithExercises>> = repository.observeRoutines()
        .map { RoutineSorter.sortByDay(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exercises: StateFlow<List<ExerciseEntity>> = repository.observeExercises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _aiConfig = MutableStateFlow(
        buildConfigFromProfile(preferences.profile.value, preferences.settings.value.weightUnit)
    )
    val aiConfig: StateFlow<AiPromptConfig> = _aiConfig.asStateFlow()

    private val weightUnit = preferences.settings.map { it.weightUnit }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val historySummary = aiConfig.map { it.includeHistorySummary }.distinctUntilChanged()
        .flatMapLatest { include ->
            if (include) combine(repository.observeCompletedSessions(), weightUnit, ::buildFourWeekHistorySummary)
            else flowOf("")
        }
        .flowOn(Dispatchers.Default)

    val generatedPrompt: StateFlow<String> = combine(aiConfig, exercises, historySummary) { config, exList, history ->
        AiRoutineCodec.buildPrompt(config.copy(historySummary = if (config.includeHistorySummary) history else ""), exList)
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            AiRoutineCodec.buildPrompt(_aiConfig.value, emptyList())
        )

    private val _rawJsonInput = MutableStateFlow("")
    val rawJsonInput: StateFlow<String> = _rawJsonInput.asStateFlow()

    private val _parseResult = MutableStateFlow<AiParseResult?>(null)
    val parseResult: StateFlow<AiParseResult?> = _parseResult.asStateFlow()

    init {
        viewModelScope.launch {
            combine(preferences.profile, weightUnit, ::buildConfigFromProfile).collect { synced ->
                _aiConfig.update { current ->
                    synced.copy(
                        sessionMinutes = current.sessionMinutes,
                        includeHistorySummary = current.includeHistorySummary,
                        historySummary = current.historySummary
                    )
                }
            }
        }
    }

    private fun buildFourWeekHistorySummary(
        sessions: List<WorkoutSessionWithSets>,
        unit: WeightUnit
    ): String {
        val cutoffMillis = System.currentTimeMillis() - (28L * 24L * 3600L * 1000L)
        val recent = sessions.filter { (it.session.finishedAt ?: it.session.startedAt) >= cutoffMillis }
        if (recent.isEmpty()) return "No completed workouts recorded in the last 4 weeks."

        val totalVolumeKg = recent.sumOf { it.session.totalVolumeKg }
        val workingSets = recent.flatMap { it.sets }.filter {
            it.set.isCompleted && !it.set.isWarmup && it.set.setType != SetType.WARMUP && it.set.reps > 0
        }
        val rpeValues = workingSets.mapNotNull { it.set.rpe }
        val avgRpe = if (rpeValues.isNotEmpty()) String.format(java.util.Locale.US, "%.1f", rpeValues.average()) else "N/A"
        val topLifts = workingSets
            .groupBy { it.exercise.name }
            .entries
            .sortedByDescending { it.value.size }
            .take(5)
            .joinToString("; ") { (name, list) ->
                val best = list.maxWithOrNull(compareBy({ it.set.weightKg }, { it.set.reps }))?.set
                if (best != null) {
                    "$name best ${WorkoutMath.formatWeight(best.weightKg, unit)} x ${best.reps}"
                } else {
                    name
                }
            }
        return buildString {
            appendLine("- Sessions (28d): ${recent.size}, Total Working Volume: ${WorkoutMath.formatWeight(totalVolumeKg, unit)}, Avg Working RPE: $avgRpe")
            if (topLifts.isNotBlank()) {
                append("- Top Lifts: $topLifts")
            }
        }
    }

    private fun buildConfigFromProfile(
        profile: PhysiqueProfile,
        unit: WeightUnit
    ): AiPromptConfig {
        val summaryParts = buildList {
            profile.weightKg?.let { add("Weight: ${WorkoutMath.formatWeight(it, unit)}") }
            profile.heightCm?.let { add("Height: ${WorkoutMath.formatHeight(it, unit)}") }
            profile.age?.let { add("Age: $it") }
            if (profile.biologicalSex != BiologicalSex.UNSPECIFIED) {
                add("Sex: ${profile.biologicalSex.displayName}")
            }
        }
        return AiPromptConfig(
            goal = profile.primaryGoal,
            experience = profile.experienceLevel,
            daysPerWeek = profile.daysPerWeek,
            availableEquipment = profile.availableEquipment,
            focusAndNotes = profile.focusAndNotes,
            physiqueSummary = summaryParts.joinToString(", ")
        )
    }

    fun saveRoutine(
        routineId: Long?,
        name: String,
        description: String,
        splitTag: String,
        items: List<RoutineExerciseInput>
    ) {
        if (name.isBlank() || items.isEmpty()) return
        viewModelScope.launch {
            repository.saveRoutine(
                routineId = routineId,
                name = name,
                description = description,
                splitTag = splitTag,
                source = RoutineSource.MANUAL,
                items = items
            )
            AscendWorkoutWidget.refresh(appContext)
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            repository.deleteRoutine(routineId)
            AscendWorkoutWidget.refresh(appContext)
        }
    }

    fun duplicateRoutine(routine: RoutineWithExercises) {
        viewModelScope.launch {
            val items = routine.exercises
                .sortedBy { it.routineExercise.orderIndex }
                .map {
                    RoutineExerciseInput(
                        exerciseId = it.exercise.id,
                        targetSets = it.routineExercise.targetSets,
                        targetRepMin = it.routineExercise.targetRepMin,
                        targetRepMax = it.routineExercise.targetRepMax,
                        restSeconds = it.routineExercise.restSeconds,
                        notes = it.routineExercise.notes,
                        supersetGroup = it.routineExercise.supersetGroup
                    )
                }
            repository.saveRoutine(
                routineId = null,
                name = "${routine.routine.name} (Copy)",
                description = routine.routine.description,
                splitTag = routine.routine.splitTag,
                source = RoutineSource.MANUAL,
                items = items
            )
            AscendWorkoutWidget.refresh(appContext)
        }
    }

    fun updateAiGoal(goal: String) = _aiConfig.update { it.copy(goal = goal) }
    fun updateAiExperience(exp: String) = _aiConfig.update { it.copy(experience = exp) }
    fun updateAiDays(days: Int) = _aiConfig.update { it.copy(daysPerWeek = days.coerceIn(1, 7)) }
    fun updateAiDuration(minutes: Int) = _aiConfig.update { it.copy(sessionMinutes = minutes.coerceIn(20, 120)) }
    fun updateAiNotes(notes: String) = _aiConfig.update { it.copy(focusAndNotes = notes) }
    fun toggleAiIncludeHistory(enabled: Boolean) =
        _aiConfig.update { it.copy(includeHistorySummary = enabled) }

    fun toggleAiEquipment(equipment: Equipment) {
        _aiConfig.update { current ->
            val updated = current.availableEquipment.toMutableSet()
            if (!updated.add(equipment)) {
                updated.remove(equipment)
            }
            current.copy(availableEquipment = updated)
        }
    }

    fun updateRawJsonInput(raw: String) {
        _rawJsonInput.value = raw
    }

    fun parseJsonInput(rawOverride: String? = null) {
        val text = rawOverride ?: _rawJsonInput.value
        if (rawOverride != null) {
            _rawJsonInput.value = rawOverride
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val currentExercises = repository.getAllExercisesOnce()
                AiRoutineCodec.parseAndValidate(text, currentExercises)
            }
            _parseResult.value = result
        }
    }

    fun renameDraftRoutine(routineIdx: Int, newName: String) {
        val success = _parseResult.value as? AiParseResult.Success ?: return
        val updated = success.routines.mapIndexed { idx, draft ->
            if (idx == routineIdx) draft.copy(name = newName) else draft
        }
        _parseResult.value = success.copy(routines = updated)
    }

    fun removeDraftExercise(routineIdx: Int, exerciseIdx: Int) {
        val success = _parseResult.value as? AiParseResult.Success ?: return
        val updated = success.routines.mapIndexedNotNull { idx, draft ->
            if (idx != routineIdx) {
                draft
            } else {
                val filtered = draft.exercises.filterIndexed { eIdx, _ -> eIdx != exerciseIdx }
                if (filtered.isEmpty()) null else draft.copy(exercises = filtered)
            }
        }
        _parseResult.value = if (updated.isEmpty()) {
            AiParseResult.Error("All exercises were removed. Paste JSON again to re-import.")
        } else {
            success.copy(routines = updated)
        }
    }

    fun saveImportedRoutines(onSaved: () -> Unit) {
        val success = _parseResult.value as? AiParseResult.Success ?: return
        viewModelScope.launch {
            val validDrafts: List<ParsedRoutineDraft> = success.routines
                .filter { it.name.isNotBlank() && it.exercises.isNotEmpty() }
            if (validDrafts.isEmpty()) return@launch
            repository.importAiRoutines(validDrafts)
            AscendWorkoutWidget.refresh(appContext)
            _rawJsonInput.value = ""
            _parseResult.value = null
            onSaved()
        }
    }

    companion object {
        fun factory(appContext: Context, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RoutinesViewModel(
                        appContext = appContext.applicationContext,
                        repository = container.repository,
                        preferences = container.preferences
                    ) as T
                }
            }
    }
}
