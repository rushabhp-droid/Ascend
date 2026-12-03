package com.ascend.workout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.ui.share.rememberWorkoutSharePalette
import com.ascend.workout.ui.share.renderAndShareWorkoutCard
import com.ascend.workout.ui.viewmodel.ProgressAndLibraryViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    viewModel: ProgressAndLibraryViewModel,
    onOpenSettings: () -> Unit,
    onEditPhysiqueProfile: () -> Unit,
    onOpenWaterCalculator: () -> Unit = {}
) {
    val bodyStats by viewModel.bodyStatsSummary.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lastDeletedSession by viewModel.lastDeletedSession.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var inspectedSession by remember { mutableStateOf<WorkoutSessionWithSets?>(null) }
    var showLogBodyDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sharePalette = rememberWorkoutSharePalette()
    var isSharingPicture by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lastDeletedSession?.session?.id) {
        val deleted = lastDeletedSession ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Removed ${deleted.session.name}",
            actionLabel = "UNDO",
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoDeleteCompletedSession()
        } else {
            viewModel.clearDeletedSessionUndo()
        }
    }

    if (showLogBodyDialog) {
        LogBodyMetricDialog(
            unit = settings.weightUnit,
            onDismiss = { showLogBodyDialog = false },
            onSave = { weight, bf, waist, chest, arm, thigh, notes ->
                viewModel.logBodyMetric(weight, bf, waist, chest, arm, thigh, notes)
                showLogBodyDialog = false
            }
        )
    }

    inspectedSession?.let { sw ->
        ModalBottomSheet(
            onDismissRequest = { inspectedSession = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            SessionDetailSheet(
                sessionWithSets = sw,
                unit = settings.weightUnit,
                onShare = {
                    if (!isSharingPicture) {
                        isSharingPicture = true
                        scope.launch {
                            try {
                                renderAndShareWorkoutCard(
                                    context = context,
                                    sessionWithSets = sw,
                                    unit = settings.weightUnit,
                                    palette = sharePalette
                                ).onFailure { error ->
                                    shareError = error.localizedMessage?.takeIf { it.isNotBlank() }
                                        ?: "Unable to generate workout summary picture."
                                }
                            } finally {
                                isSharingPicture = false
                            }
                        }
                    }
                },
                onDelete = {
                    viewModel.deleteCompletedSessionWithUndo(sw)
                    inspectedSession = null
                }
            )
        }
    }

    shareError?.let { errorMessage ->
        AlertDialog(
            onDismissRequest = { shareError = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Share Failed") },
            text = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = { shareError = null }) { Text("OK") }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Progress",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val segments = remember { listOf("Analytics", "History", "Body Log") }
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                segments.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = segments.size)
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    val overview by viewModel.progressOverview.collectAsStateWithLifecycle()
                    AnalyticsTab(
                        overview = overview,
                        unit = settings.weightUnit,
                        onToggleDeload = viewModel::setDeloadModeEnabled,
                        onResetMesocycle = viewModel::resetMesocycleBlock
                    )
                }
                1 -> {
                    val sessionSummaries by viewModel.completedSessionSummaries.collectAsStateWithLifecycle()
                    HistoryTab(
                        sessionSummaries = sessionSummaries,
                        unit = settings.weightUnit,
                        onInspectSession = { inspectedSession = it }
                    )
                }
                else -> {
                    val bodyMetrics by viewModel.bodyMetrics.collectAsStateWithLifecycle()
                    val todayWaterMl by viewModel.todayWaterTotalMl.collectAsStateWithLifecycle()
                    BodyMetricsTab(
                        bodyStats = bodyStats,
                        metrics = bodyMetrics,
                        unit = settings.weightUnit,
                        todayWaterTotalMl = todayWaterMl,
                        dailyWaterGoalMl = settings.waterDailyGoalMl,
                        waterReminderEnabled = settings.waterReminderEnabled,
                        nextWaterReminderLabel = remember(
                            settings.waterReminderEnabled,
                            settings.waterReminderIntervalMinutes,
                            settings.waterReminderStartHour,
                            settings.waterReminderEndHour
                        ) { viewModel.getNextWaterReminderLabel() },
                        onQuickLogWater = viewModel::logWater,
                        onOpenWaterCalculator = onOpenWaterCalculator,
                        onOpenLogDialog = { showLogBodyDialog = true },
                        onEditPhysiqueProfile = onEditPhysiqueProfile,
                        onDeleteMetric = viewModel::deleteBodyMetric
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )
    }
}
