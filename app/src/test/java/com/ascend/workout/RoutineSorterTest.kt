package com.ascend.workout

import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.local.entity.RoutineTemplateEntity
import com.ascend.workout.data.local.entity.RoutineWithExercises
import com.ascend.workout.data.local.entity.WorkoutSessionEntity
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.data.local.entity.WorkoutSetEntity
import com.ascend.workout.data.local.entity.WorkoutSetWithExercise
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.util.RoutineSorter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class RoutineSorterTest {
    private fun fakeRoutine(
        id: Long,
        name: String,
        splitTag: String = "Custom",
        createdAt: Long = id * 100L
    ): RoutineWithExercises {
        return RoutineWithExercises(
            routine = RoutineTemplateEntity(
                id = id,
                name = name,
                splitTag = splitTag,
                createdAt = createdAt,
                updatedAt = createdAt
            ),
            exercises = emptyList()
        )
    }

    private val utcZone: ZoneId = ZoneId.of("UTC")

    private val dummyExercise = ExerciseEntity(
        id = 1L,
        name = "Barbell Bench Press",
        muscleGroup = MuscleGroup.CHEST,
        equipment = Equipment.BARBELL
    )

    private fun fakeCompletedSession(
        id: Long,
        routineId: Long?,
        finishedAt: Long,
        hasCompletedSet: Boolean = true
    ): WorkoutSessionWithSets {
        return WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = id,
                routineId = routineId,
                name = "Session $id",
                startedAt = finishedAt - 3_600_000L,
                finishedAt = finishedAt
            ),
            sets = listOf(
                WorkoutSetWithExercise(
                    set = WorkoutSetEntity(
                        id = id * 100L,
                        sessionId = id,
                        exerciseId = dummyExercise.id,
                        exerciseOrder = 0,
                        setNumber = 1,
                        weightKg = 60.0,
                        reps = 8,
                        isCompleted = hasCompletedSet
                    ),
                    exercise = dummyExercise
                )
            )
        )
    }

    @Test
    fun `sorts explicit Day numbers in ascending order`() {
        val list = listOf(
            fakeRoutine(1, "Day 3 - Legs"),
            fakeRoutine(2, "Day 1 - Push"),
            fakeRoutine(3, "Day 2 - Pull")
        )
        val sorted = RoutineSorter.sortByDay(list).map { it.routine.name }
        assertEquals(listOf("Day 1 - Push", "Day 2 - Pull", "Day 3 - Legs"), sorted)
    }

    @Test
    fun `sorts weekdays Mon to Sun`() {
        val list = listOf(
            fakeRoutine(1, "Friday - Lower"),
            fakeRoutine(2, "Monday - Upper"),
            fakeRoutine(3, "Wednesday - Conditioning")
        )
        val sorted = RoutineSorter.sortByDay(list).map { it.routine.name }
        assertEquals(listOf("Monday - Upper", "Wednesday - Conditioning", "Friday - Lower"), sorted)
    }

    @Test
    fun `sorts classic Push Pull Legs split in order`() {
        val list = listOf(
            fakeRoutine(1, "Leg Day (Squat & Hinge)"),
            fakeRoutine(2, "Pull Day (Back & Biceps)"),
            fakeRoutine(3, "Push Day (Strength & Hypertrophy)")
        )
        val sorted = RoutineSorter.sortByDay(list).map { it.routine.name }
        assertEquals(
            listOf(
                "Push Day (Strength & Hypertrophy)",
                "Pull Day (Back & Biceps)",
                "Leg Day (Squat & Hinge)"
            ),
            sorted
        )
    }

    @Test
    fun `selectTodayRoutine prioritizes weekday-named routine matching today`() {
        val push = fakeRoutine(1L, "Push Day")
        val pull = fakeRoutine(2L, "Pull Day")
        val wednesday = fakeRoutine(3L, "Wednesday Conditioning")
        val wednesdayDate = LocalDate.of(2026, 12, 2) // Wednesday

        val selected = RoutineSorter.selectTodayRoutine(
            routines = listOf(push, pull, wednesday),
            completedSessions = listOf(fakeCompletedSession(10L, routineId = push.routine.id, finishedAt = 1_000L)),
            today = wednesdayDate
        )

        assertEquals(wednesday.routine.id, selected?.routine?.id)
    }

    @Test
    fun `selectTodayRoutine rotates unscheduled routines sequentially and wraps after final routine`() {
        val push = fakeRoutine(1L, "Push")
        val pull = fakeRoutine(2L, "Pull")
        val legs = fakeRoutine(3L, "Legs")
        val mondayOnly = fakeRoutine(4L, "Monday Upper")
        val routines = listOf(push, pull, legs, mondayOnly)
        val thursdayDate = LocalDate.of(2026, 12, 3) // Thursday

        val firstPick = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = emptyList(),
            today = thursdayDate
        )
        assertEquals(push.routine.id, firstPick?.routine?.id)

        val afterPush = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = listOf(
                fakeCompletedSession(10L, routineId = push.routine.id, finishedAt = 2_000L),
                fakeCompletedSession(9L, routineId = legs.routine.id, finishedAt = 1_000L)
            ),
            today = thursdayDate
        )
        assertEquals(pull.routine.id, afterPush?.routine?.id)

        val afterPull = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = listOf(
                fakeCompletedSession(11L, routineId = null, finishedAt = 3_000L),
                fakeCompletedSession(10L, routineId = pull.routine.id, finishedAt = 2_000L)
            ),
            today = thursdayDate
        )
        assertEquals(legs.routine.id, afterPull?.routine?.id)

        val wrapped = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = listOf(
                fakeCompletedSession(12L, routineId = legs.routine.id, finishedAt = 4_000L)
            ),
            today = thursdayDate
        )
        assertEquals(push.routine.id, wrapped?.routine?.id)
    }

    @Test
    fun `selectTodayRoutine returns null when routine list is empty`() {
        val selected = RoutineSorter.selectTodayRoutine(
            routines = emptyList(),
            completedSessions = listOf(fakeCompletedSession(1L, routineId = 99L, finishedAt = 1_000L)),
            today = LocalDate.of(2026, 12, 3)
        )

        assertNull(selected)
    }

    @Test
    fun `selectTodayRoutine stays on today's routine before midnight and flips after 12 AM when completed`() {
        val day1 = fakeRoutine(1L, "Day 1 - Push")
        val day2 = fakeRoutine(2L, "Day 2 - Pull")
        val day3 = fakeRoutine(3L, "Day 3 - Legs")
        val routines = listOf(day1, day2, day3)
        val today = LocalDate.of(2026, 12, 3)

        val day1FinishedYesterday = ZonedDateTime.of(2026, 12, 2, 18, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val day2FinishedToday = ZonedDateTime.of(2026, 12, 3, 23, 59, 0, 0, utcZone).toInstant().toEpochMilli()
        val sessions = listOf(
            fakeCompletedSession(20L, routineId = day2.routine.id, finishedAt = day2FinishedToday, hasCompletedSet = true),
            fakeCompletedSession(10L, routineId = day1.routine.id, finishedAt = day1FinishedYesterday, hasCompletedSet = true)
        )

        val beforeMidnight = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = sessions,
            today = today,
            zoneId = utcZone
        )
        assertEquals(day2.routine.id, beforeMidnight?.routine?.id)

        val afterMidnight = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = sessions,
            today = today.plusDays(1),
            zoneId = utcZone
        )
        assertEquals(day3.routine.id, afterMidnight?.routine?.id)
    }

    @Test
    fun `selectTodayRoutine does not flip after midnight when today is skipped or finished with zero completed sets`() {
        val day1 = fakeRoutine(1L, "Day 1 - Push")
        val day2 = fakeRoutine(2L, "Day 2 - Pull")
        val day3 = fakeRoutine(3L, "Day 3 - Legs")
        val routines = listOf(day1, day2, day3)
        val today = LocalDate.of(2026, 12, 3)

        val day1FinishedYesterday = ZonedDateTime.of(2026, 12, 2, 18, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val day1Session = fakeCompletedSession(10L, routineId = day1.routine.id, finishedAt = day1FinishedYesterday, hasCompletedSet = true)

        // Skipped today (no session on 2026-12-03) -> stays on Day 2 after midnight
        val afterSkippedDay = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = listOf(day1Session),
            today = today.plusDays(1),
            zoneId = utcZone
        )
        assertEquals(day2.routine.id, afterSkippedDay?.routine?.id)

        // Finished today with 0 completed sets -> stays on Day 2 before and after midnight
        val day2EmptyFinishedToday = ZonedDateTime.of(2026, 12, 3, 19, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val emptyDay2Session = fakeCompletedSession(20L, routineId = day2.routine.id, finishedAt = day2EmptyFinishedToday, hasCompletedSet = false)
        val deletedRoutineSession = fakeCompletedSession(21L, routineId = 999L, finishedAt = day2EmptyFinishedToday + 1_000L, hasCompletedSet = true)

        val sameDayAfterEmpty = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = listOf(deletedRoutineSession, emptyDay2Session, day1Session),
            today = today,
            zoneId = utcZone
        )
        assertEquals(day2.routine.id, sameDayAfterEmpty?.routine?.id)

        val nextDayAfterEmpty = RoutineSorter.selectTodayRoutine(
            routines = routines,
            completedSessions = listOf(deletedRoutineSession, emptyDay2Session, day1Session),
            today = today.plusDays(1),
            zoneId = utcZone
        )
        assertEquals(day2.routine.id, nextDayAfterEmpty?.routine?.id)
    }
}
