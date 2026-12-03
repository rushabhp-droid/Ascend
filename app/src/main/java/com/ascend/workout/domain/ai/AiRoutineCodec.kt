package com.ascend.workout.domain.ai

import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.MuscleGroup
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

data class AiPromptConfig(
    val goal: String = "Hypertrophy (Muscle Growth)",
    val experience: String = "Intermediate",
    val daysPerWeek: Int = 4,
    val sessionMinutes: Int = 60,
    val availableEquipment: Set<Equipment> = setOf(
        Equipment.BARBELL,
        Equipment.DUMBBELL,
        Equipment.CABLE,
        Equipment.MACHINE,
        Equipment.BODYWEIGHT
    ),
    val focusAndNotes: String = "",
    val physiqueSummary: String = "",
    val includeHistorySummary: Boolean = false,
    val historySummary: String = ""
)

@Serializable
data class AiRoutineBundleDto(
    val schemaVersion: Int = 1,
    val routines: List<AiRoutineDto> = emptyList()
)

@Serializable
data class AiRoutineDto(
    val name: String = "",
    val splitTag: String = "AI Plan",
    val description: String = "",
    val exercises: List<AiExerciseDto> = emptyList()
)

@Serializable
data class AiExerciseDto(
    val name: String = "",
    val muscleGroup: String = "FULL_BODY",
    val equipment: String = "OTHER",
    val sets: Int = 3,
    val repMin: Int = 8,
    val repMax: Int = 12,
    val restSeconds: Int = 90,
    val notes: String = "",
    val supersetGroup: Int? = null,
    val trackingType: String? = null
)

data class ParsedExerciseDraft(
    val name: String,
    val muscleGroup: MuscleGroup,
    val equipment: Equipment,
    val targetSets: Int,
    val targetRepMin: Int,
    val targetRepMax: Int,
    val restSeconds: Int,
    val notes: String,
    val matchedExistingId: Long?,
    val supersetGroup: Int? = null,
    val trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
) {
    val willCreateCustomExercise: Boolean get() = matchedExistingId == null
}

data class ParsedRoutineDraft(
    val sourceIndex: Int,
    val name: String,
    val splitTag: String,
    val description: String,
    val exercises: List<ParsedExerciseDraft>
)

sealed interface AiParseResult {
    data class Success(
        val routines: List<ParsedRoutineDraft>,
        val warnings: List<String>
    ) : AiParseResult

    data class Error(val message: String) : AiParseResult
}

object AiRoutineCodec {
    private const val MAX_INPUT_CHARS = 512_000
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun buildPrompt(
        config: AiPromptConfig,
        existingExercises: List<ExerciseEntity>
    ): String {
        val equipmentList = if (config.availableEquipment.isEmpty()) {
            "Any gym equipment"
        } else {
            config.availableEquipment.joinToString(", ") { it.displayName }
        }
        val catalogNames = existingExercises
            .sortedBy { it.name }
            .joinToString(", ") { "${it.name} (${it.muscleGroup.name}/${it.equipment.name})" }

        val notesLine = if (config.focusAndNotes.isBlank()) {
            "None"
        } else {
            config.focusAndNotes.trim()
        }

        return buildString {
            appendLine("You are an expert strength and conditioning coach. Design a ${config.daysPerWeek}-day gym workout split tailored to my profile:")
            if (config.physiqueSummary.isNotBlank()) {
                appendLine("- Athlete Physique: ${config.physiqueSummary}")
            }
            appendLine("- Primary Goal: ${config.goal}")
            appendLine("- Experience Level: ${config.experience}")
            appendLine("- Days per Week: ${config.daysPerWeek}")
            appendLine("- Target Session Duration: ~${config.sessionMinutes} minutes")
            appendLine("- Available Equipment: $equipmentList")
            appendLine("- Focus / Preferences / Constraints: $notesLine")
            if (config.includeHistorySummary && config.historySummary.isNotBlank()) {
                appendLine()
                appendLine("RECENT 4-WEEK TRAINING HISTORY (use for mesocycle/deload adjustments):")
                appendLine(config.historySummary.trim())
            }
            appendLine()
            appendLine("OUTPUT RULES (CRITICAL):")
            appendLine("1. Reply with ONLY valid JSON matching the schema below. Do not include any markdown commentary before or after the JSON.")
            appendLine("2. Create exactly ${config.daysPerWeek} routine objects inside \"routines\".")
            appendLine("3. Prefer exact exercise names from my existing library below whenever appropriate. If you add a movement not in the list, set accurate muscleGroup and equipment enum values.")
            appendLine("4. Allowed muscleGroup values: ${MuscleGroup.entries.joinToString(", ") { it.name }}")
            appendLine("5. Allowed equipment values: ${Equipment.entries.joinToString(", ") { it.name }}")
            appendLine()
            appendLine("EXISTING EXERCISE LIBRARY:")
            appendLine(catalogNames)
            appendLine()
            appendLine("REQUIRED JSON SCHEMA:")
            appendLine(
                """
                {
                  "schemaVersion": 1,
                  "routines": [
                    {
                      "name": "Day 1 - Upper Body",
                      "splitTag": "Upper/Lower",
                      "description": "Short summary of session focus",
                      "exercises": [
                        {
                          "name": "Barbell Bench Press",
                          "muscleGroup": "CHEST",
                          "equipment": "BARBELL",
                          "sets": 4,
                          "repMin": 6,
                          "repMax": 8,
                          "restSeconds": 120,
                          "notes": "Keep 2 reps in reserve"
                        }
                      ]
                    }
                  ]
                }
                """.trimIndent()
            )
        }
    }

    fun parseAndValidate(
        rawText: String,
        existingExercises: List<ExerciseEntity>
    ): AiParseResult {
        if (rawText.length > MAX_INPUT_CHARS) {
            return AiParseResult.Error("Input is too large to parse safely (limit is 512 KB).")
        }
        val cleaned = extractJsonPayload(rawText)
        if (cleaned.isBlank()) {
            return AiParseResult.Error("Clipboard/input is empty. Paste the JSON response from your AI model.")
        }

        val bundle: AiRoutineBundleDto = try {
            when (val element = json.parseToJsonElement(cleaned)) {
                is JsonArray -> AiRoutineBundleDto(
                    schemaVersion = 1,
                    routines = element.map { json.decodeFromJsonElement<AiRoutineDto>(it) }
                )
                is JsonObject -> {
                    if ("routines" in element) {
                        json.decodeFromJsonElement<AiRoutineBundleDto>(element)
                    } else if ("exercises" in element) {
                        AiRoutineBundleDto(
                            schemaVersion = 1,
                            routines = listOf(json.decodeFromJsonElement<AiRoutineDto>(element))
                        )
                    } else {
                        return AiParseResult.Error("JSON object must contain a \"routines\" array.")
                    }
                }
                else -> return AiParseResult.Error("Expected a JSON object containing \"routines\".")
            }
        } catch (e: Exception) {
            return AiParseResult.Error("Invalid JSON format: ${e.localizedMessage ?: "unable to parse"}")
        }

        if (bundle.routines.isEmpty()) {
            return AiParseResult.Error("No routines found in the JSON \"routines\" array.")
        }

        val existingByName = buildMap<String, ExerciseEntity> {
            existingExercises.forEach { ex ->
                put(normalizeName(ex.name), ex)
                val singular = singularizeName(normalizeName(ex.name))
                if (singular.isNotBlank()) putIfAbsent(singular, ex)
            }
        }
        val warnings = mutableListOf<String>()
        val drafts = mutableListOf<ParsedRoutineDraft>()

        bundle.routines.forEachIndexed { rIdx, routineDto ->
            val routineName = routineDto.name.trim().ifBlank { "AI Routine ${rIdx + 1}" }
            val validExercises = routineDto.exercises.mapNotNull { exDto ->
                val exName = exDto.name.trim()
                if (exName.isBlank()) {
                    warnings.add("Skipped an unnamed exercise in \"$routineName\".")
                    return@mapNotNull null
                }
                val key = normalizeName(exName)
                val matched = existingByName[key] ?: existingByName[singularizeName(key)]
                if (exDto.sets <= 0) {
                    warnings.add("Adjusted sets for \"$exName\" in \"$routineName\" from ${exDto.sets} to 1.")
                }
                if (exDto.repMin <= 0) {
                    warnings.add("Adjusted min reps for \"$exName\" in \"$routineName\" from ${exDto.repMin} to 1.")
                }
                if (exDto.repMax > 0 && exDto.repMin > exDto.repMax) {
                    warnings.add("Adjusted inverted rep range (${exDto.repMin}-${exDto.repMax}) for \"$exName\" in \"$routineName\".")
                }
                val repMin = exDto.repMin.coerceIn(1, 100)
                val repMax = exDto.repMax.coerceAtLeast(repMin).coerceIn(1, 100)
                val resolvedMuscle = matched?.muscleGroup ?: MuscleGroup.fromFlexible(exDto.muscleGroup)
                val resolvedTracking = matched?.trackingType ?: when {
                    !exDto.trackingType.isNullOrBlank() -> ExerciseTrackingType.fromRaw(exDto.trackingType)
                    resolvedMuscle == MuscleGroup.CARDIO -> ExerciseTrackingType.CARDIO
                    key.contains("plank") || key.contains("wall sit") || key.contains("dead hang") -> ExerciseTrackingType.TIMED
                    else -> ExerciseTrackingType.WEIGHT_REPS
                }
                ParsedExerciseDraft(
                    name = matched?.name ?: exName,
                    muscleGroup = resolvedMuscle,
                    equipment = matched?.equipment ?: Equipment.fromFlexible(exDto.equipment),
                    targetSets = exDto.sets.coerceIn(1, 20),
                    targetRepMin = repMin,
                    targetRepMax = repMax,
                    restSeconds = exDto.restSeconds.coerceIn(15, 600),
                    notes = exDto.notes.trim(),
                    matchedExistingId = matched?.id,
                    supersetGroup = exDto.supersetGroup?.takeIf { it in 1..6 },
                    trackingType = resolvedTracking
                )
            }

            if (validExercises.isEmpty()) {
                warnings.add("Skipped \"$routineName\" because it had no valid exercises.")
            } else {
                drafts.add(
                    ParsedRoutineDraft(
                        sourceIndex = rIdx,
                        name = routineName,
                        splitTag = routineDto.splitTag.trim().ifBlank { "AI Plan" },
                        description = routineDto.description.trim(),
                        exercises = validExercises
                    )
                )
            }
        }

        if (drafts.isEmpty()) {
            return AiParseResult.Error("None of the routines contained valid exercises.")
        }

        val newCount = drafts.sumOf { r -> r.exercises.count { it.willCreateCustomExercise } }
        if (newCount > 0) {
            warnings.add("$newCount exercise(s) are not in your library yet and will be added as custom exercises.")
        }

        return AiParseResult.Success(routines = drafts, warnings = warnings)
    }

    internal fun extractJsonPayload(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .trim()
            if (text.endsWith("```")) {
                text = text.removeSuffix("```").trim()
            }
        }
        val firstObj = text.indexOf('{')
        val firstArr = text.indexOf('[')
        val start = when {
            firstObj == -1 && firstArr == -1 -> return text
            firstObj == -1 -> firstArr
            firstArr == -1 -> firstObj
            else -> minOf(firstObj, firstArr)
        }
        val openChar = text[start]
        val closeChar = if (openChar == '{') '}' else ']'
        val end = text.lastIndexOf(closeChar)
        return if (end > start) text.substring(start, end + 1).trim() else text
    }

    private fun normalizeName(name: String): String =
        name.trim()
            .lowercase()
            .replace(Regex("['’`\".,()]"), "")
            .replace(Regex("[-_/]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun singularizeName(normalized: String): String {
        val protected = setOf("press", "bench", "triceps", "biceps", "calves", "raises", "abs", "cross", "bus")
        return normalized.split(" ").joinToString(" ") { token ->
            when {
                token.length <= 2 || token in protected -> token
                token.endsWith("ies") && token.length > 4 -> token.dropLast(3) + "y"
                token.endsWith("ses") || token.endsWith("xes") || token.endsWith("ches") || token.endsWith("shes") -> token.dropLast(2)
                token.endsWith("s") && !token.endsWith("ss") -> token.dropLast(1)
                else -> token
            }
        }
    }
}
