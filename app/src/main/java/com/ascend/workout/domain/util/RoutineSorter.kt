package com.ascend.workout.domain.util

import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object RoutineSorter {
    private val dayNumberRegex = Regex("""\bday\s*#?\s*(\d+)\b|\bd(\d+)\b""", RegexOption.IGNORE_CASE)

    private val weekdayPatterns: List<Pair<Regex, Int>> = listOf(
        Regex("""\b(monday|mon)\b""", RegexOption.IGNORE_CASE) to 1,
        Regex("""\b(tuesday|tue|tues)\b""", RegexOption.IGNORE_CASE) to 2,
        Regex("""\b(wednesday|wed)\b""", RegexOption.IGNORE_CASE) to 3,
        Regex("""\b(thursday|thu|thur|thurs)\b""", RegexOption.IGNORE_CASE) to 4,
        Regex("""\b(friday|fri)\b""", RegexOption.IGNORE_CASE) to 5,
        Regex("""\b(saturday|sat)\b""", RegexOption.IGNORE_CASE) to 6,
        Regex("""\b(sunday|sun)\b""", RegexOption.IGNORE_CASE) to 7
    )

    private val splitOrderPatterns: List<Pair<Regex, Int>> = listOf(
        Regex("""\bpush\b""", RegexOption.IGNORE_CASE) to 1,
        Regex("""\bupper\b""", RegexOption.IGNORE_CASE) to 2,
        Regex("""\bpull\b""", RegexOption.IGNORE_CASE) to 3,
        Regex("""\blower\b""", RegexOption.IGNORE_CASE) to 4,
        Regex("""\blegs?\b""", RegexOption.IGNORE_CASE) to 5,
        Regex("""\bfull\s*body\b""", RegexOption.IGNORE_CASE) to 6
    )

    fun sortByDay(routines: List<RoutineWithExercises>): List<RoutineWithExercises> {
        if (routines.size < 2) return routines
        return routines.map { it to sortKey(it) }.sortedWith(
            compareBy(
                { it.second.first },
                { it.second.second },
                { it.first.routine.createdAt },
                { it.first.routine.id }
            )
        ).map { it.first }
    }

    fun scheduledWeekday(routine: RoutineWithExercises): Int? =
        scheduledWeekday("${routine.routine.name} ${routine.routine.splitTag}")

    fun selectTodayRoutine(
        routines: List<RoutineWithExercises>,
        completedSessions: List<WorkoutSessionWithSets>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): RoutineWithExercises? {
        if (routines.isEmpty()) return null
        routines.firstOrNull { scheduledWeekday(it) == today.dayOfWeek.value }?.let { return it }
        val rotation = routines.filter { scheduledWeekday(it) == null }
        if (rotation.isEmpty()) return null
        val rotationIds = rotation.mapTo(HashSet()) { it.routine.id }
        val lastPriorRoutineId = completedSessions
            .asSequence()
            .filter { sw ->
                val rid = sw.session.routineId
                val finishedAt = sw.session.finishedAt
                rid != null &&
                    rid in rotationIds &&
                    finishedAt != null &&
                    sw.sets.any { it.set.isCompleted } &&
                    Instant.ofEpochMilli(finishedAt).atZone(zoneId).toLocalDate().isBefore(today)
            }
            .sortedByDescending { it.session.finishedAt ?: it.session.startedAt }
            .firstOrNull()
            ?.session
            ?.routineId
        val previous = rotation.indexOfFirst { it.routine.id == lastPriorRoutineId }
        return rotation[(previous + 1) % rotation.size]
    }

    private fun scheduledWeekday(text: String): Int? =
        weekdayPatterns.firstOrNull { (regex, _) -> regex.containsMatchIn(text) }?.second

    internal fun sortKey(rw: RoutineWithExercises): Pair<Int, Int> {
        val text = "${rw.routine.name} ${rw.routine.splitTag}"

        dayNumberRegex.find(text)?.let { match ->
            val numStr = match.groupValues[1].ifEmpty { match.groupValues[2] }
            val dayNum = numStr.toIntOrNull()
            if (dayNum != null) {
                return 0 to dayNum
            }
        }

        scheduledWeekday(text)?.let { idx ->
            return 1 to idx
        }

        splitOrderPatterns.firstOrNull { (regex, _) -> regex.containsMatchIn(text) }?.let { (_, idx) ->
            return 2 to idx
        }

        return 3 to Int.MAX_VALUE
    }
}
