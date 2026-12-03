package com.ascend.workout.domain.util

import com.ascend.workout.data.local.entity.RoutineWithExercises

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
        return routines.sortedWith(
            compareBy<RoutineWithExercises>(
                { sortKey(it).first },
                { sortKey(it).second },
                { it.routine.createdAt },
                { it.routine.id }
            )
        )
    }

    fun scheduledWeekday(routine: RoutineWithExercises): Int? =
        weekdayPatterns.firstOrNull { (regex, _) ->
            regex.containsMatchIn("${routine.routine.name} ${routine.routine.splitTag}")
        }?.second

    internal fun sortKey(rw: RoutineWithExercises): Pair<Int, Int> {
        val text = "${rw.routine.name} ${rw.routine.splitTag}"

        dayNumberRegex.find(text)?.let { match ->
            val numStr = match.groupValues[1].ifEmpty { match.groupValues[2] }
            val dayNum = numStr.toIntOrNull()
            if (dayNum != null) {
                return 0 to dayNum
            }
        }

        scheduledWeekday(rw)?.let { idx ->
            return 1 to idx
        }

        splitOrderPatterns.firstOrNull { (regex, _) -> regex.containsMatchIn(text) }?.let { (_, idx) ->
            return 2 to idx
        }

        return 3 to Int.MAX_VALUE
    }
}
