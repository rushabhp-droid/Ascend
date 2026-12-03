package com.ascend.workout.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.ascend.workout.AscendApplication
import com.ascend.workout.MainActivity
import com.ascend.workout.tile.AscendQuickTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

object AscendWidgetIntents {
    const val SHORTCUT_ACTIVITY = "com.ascend.workout.WorkoutShortcut"
    const val EXTRA_ACTION = "ascend_widget_action"
    const val ACTION_OPEN_WORKOUT = "open_workout"
    const val ACTION_START_ROUTINE = "start_routine"
    const val ACTION_SHARE_TODAY_WORKOUT = "share_today_workout"
    const val EXTRA_ROUTINE_ID = "ascend_widget_routine_id"
}

class CompleteNextSetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val container = (context.applicationContext as AscendApplication).container
        if (container.preferences.settings.value.appLockEnabled) {
            AscendWorkoutWidget.refresh(context)
            return
        }

        val completedInfo = withContext(Dispatchers.IO) {
            val active = container.repository.getActiveSessionOnce() ?: return@withContext null
            val nextItem = active.sets
                .sortedWith(compareBy({ it.set.exerciseOrder }, { it.set.setNumber }))
                .firstOrNull { !it.set.isCompleted }
                ?: return@withContext null
            if (container.preferences.settings.value.appLockEnabled) return@withContext null
            val completedNow = container.repository.toggleSetCompleted(nextItem.set)
            if (completedNow) {
                val restSec = nextItem.exercise.defaultRestSeconds.takeIf { it > 0 }
                    ?: container.preferences.settings.value.defaultRestSeconds
                restSec to nextItem.exercise.name
            } else {
                null
            }
        }

        if (completedInfo != null) {
            withContext(Dispatchers.Main.immediate) {
                container.timerManager.start(completedInfo.first, completedInfo.second)
            }
        }

        AscendWorkoutWidget.refresh(context)
        runCatching {
            TileService.requestListeningState(
                context.applicationContext,
                ComponentName(context.applicationContext, AscendQuickTileService::class.java)
            )
        }
    }
}

class AscendWorkoutWidget : GlanceAppWidget() {

    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as AscendApplication).container
        val snapshots = container.preferences.settings
            .map { it.appLockEnabled to it.weightUnit }
            .distinctUntilChanged()
            .flatMapLatest { (locked, unit) ->
                scheduleMidnightWidgetRefresh(context)
                if (locked) {
                    flowOf(
                        AscendWidgetStateMapper.buildSnapshot(
                            active = null,
                            routines = emptyList(),
                            completedSessions = emptyList(),
                            unit = unit,
                            isLocked = true
                        )
                    )
                } else {
                    val repository = container.repository
                    repository.ensureSeeded()
                    combine(
                        repository.observeActiveSession(),
                        repository.observeRoutines(),
                        repository.observeCompletedSessions()
                    ) { active, routines, completed ->
                        AscendWidgetStateMapper.buildSnapshot(
                            active = active,
                            routines = routines,
                            completedSessions = completed,
                            unit = unit,
                            isLocked = false
                        )
                    }
                }
            }
            .flowOn(Dispatchers.IO)
        val initial = snapshots.first()
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            val state = snapshots.collectAsState(initial).value
            val routineId = state.routineId
            val shortcut = Intent().setClassName(context, AscendWidgetIntents.SHORTCUT_ACTIVITY).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                when {
                    state.mode == WidgetDisplayMode.COMPLETED_TODAY -> {
                        putExtra(AscendWidgetIntents.EXTRA_ACTION, AscendWidgetIntents.ACTION_SHARE_TODAY_WORKOUT)
                    }
                    routineId != null -> {
                        putExtra(AscendWidgetIntents.EXTRA_ACTION, AscendWidgetIntents.ACTION_START_ROUTINE)
                        putExtra(AscendWidgetIntents.EXTRA_ROUTINE_ID, routineId)
                    }
                    else -> {
                        putExtra(AscendWidgetIntents.EXTRA_ACTION, AscendWidgetIntents.ACTION_OPEN_WORKOUT)
                    }
                }
            }
            GlanceTheme {
                WidgetCard(
                    state = state,
                    primaryIntent = if (state.mode == WidgetDisplayMode.LOCKED) openAppIntent else shortcut,
                    openAppIntent = openAppIntent
                )
            }
        }
    }

    companion object {
        suspend fun refresh(context: Context) {
            val appContext = context.applicationContext
            scheduleMidnightWidgetRefresh(appContext)
            runCatching {
                AscendWorkoutWidget().updateAll(appContext)
            }
        }
    }
}

@Composable
private fun WidgetCard(
    state: AscendWidgetSnapshot,
    primaryIntent: Intent,
    openAppIntent: Intent
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(16.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .clickable(actionStartActivity(openAppIntent))
            .padding(14.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = state.eyebrow,
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = state.title,
            maxLines = 1,
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            text = state.subtitle,
            maxLines = 1,
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp
            )
        )
        if (!state.detailLine.isNullOrBlank()) {
            Spacer(GlanceModifier.height(2.dp))
            Text(
                text = state.detailLine,
                maxLines = 2,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp
                )
            )
        }
        Spacer(GlanceModifier.height(10.dp))
        when {
            state.mode == WidgetDisplayMode.ACTIVE && state.hasPendingSet -> {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Button(
                        text = "Log Set ✓",
                        onClick = actionRunCallback<CompleteNextSetAction>(),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Button(
                        text = "Open",
                        onClick = actionStartActivity(primaryIntent),
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
            }
            state.mode == WidgetDisplayMode.COMPLETED_TODAY -> {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Button(
                        text = "Share",
                        onClick = actionStartActivity(primaryIntent),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Button(
                        text = "Open",
                        onClick = actionStartActivity(openAppIntent),
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
            }
            else -> {
                Button(
                    text = when (state.mode) {
                        WidgetDisplayMode.LOCKED -> "Unlock & Open"
                        WidgetDisplayMode.ACTIVE -> "Resume"
                        else -> "Start Workout"
                    },
                    onClick = actionStartActivity(primaryIntent),
                    modifier = GlanceModifier.fillMaxWidth()
                )
            }
        }
    }
}

internal fun scheduleMidnightWidgetRefresh(context: Context) {
    val appContext = context.applicationContext
    val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val intent = Intent(appContext, AscendWorkoutWidgetReceiver::class.java).apply {
        setPackage(appContext.packageName)
        action = AscendWorkoutWidgetReceiver.ACTION_MIDNIGHT_REFRESH
    }
    val pendingIntent = PendingIntent.getBroadcast(
        appContext,
        MIDNIGHT_REFRESH_REQUEST_CODE,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val appLockEnabled = (appContext as? AscendApplication)
        ?.container
        ?.preferences
        ?.settings
        ?.value
        ?.appLockEnabled
        ?: false
    if (appLockEnabled) {
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        return
    }
    val zone = ZoneId.systemDefault()
    val nextMidnightMillis = LocalDate.now(zone)
        .plusDays(1)
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli() + 1000L
    runCatching {
        alarmManager.set(AlarmManager.RTC, nextMidnightMillis, pendingIntent)
    }
}

private const val MIDNIGHT_REFRESH_REQUEST_CODE = 3042

class AscendWorkoutWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AscendWorkoutWidget()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_MIDNIGHT_REFRESH) {
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    AscendWorkoutWidget.refresh(context)
                    runCatching {
                        TileService.requestListeningState(
                            context.applicationContext,
                            ComponentName(context.applicationContext, AscendQuickTileService::class.java)
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        internal const val ACTION_MIDNIGHT_REFRESH = "com.ascend.workout.widget.ACTION_MIDNIGHT_REFRESH"
    }
}
