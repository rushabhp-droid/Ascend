package com.ascend.workout.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.data.repository.RoutineExerciseInput
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.components.CompactIntegerField
import com.ascend.workout.ui.components.TermInfoButton
import com.ascend.workout.ui.viewmodel.RoutinesViewModel

private data class DraftRoutineRow(
    val rowId: String = java.util.UUID.randomUUID().toString(),
    val exercise: ExerciseEntity,
    val setsText: String,
    val repMinText: String,
    val repMaxText: String,
    val restSecondsText: String,
    val supersetGroup: Int? = null
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineEditorScreen(
    routineId: Long?,
    viewModel: RoutinesViewModel,
    onBack: () -> Unit
) {
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val initial = remember(routineId, routines) {
        routineId?.let { id -> routines.firstOrNull { it.routine.id == id } }
    }

    var initializedForId by remember { mutableStateOf<Long?>(null) }
    var hasLoaded by remember { mutableStateOf(routineId == null) }
    var name by remember(routineId) { mutableStateOf("") }
    var splitTag by remember(routineId) { mutableStateOf("Custom") }
    var description by remember(routineId) { mutableStateOf("") }
    var rows by remember(routineId) { mutableStateOf<List<DraftRoutineRow>>(emptyList()) }

    LaunchedEffect(routineId, initial) {
        if (routineId != null && initial != null && (!hasLoaded || initializedForId != routineId)) {
            initializedForId = routineId
            hasLoaded = true
            name = initial.routine.name
            splitTag = initial.routine.splitTag
            description = initial.routine.description
            rows = initial.exercises
                .sortedBy { it.routineExercise.orderIndex }
                .map { item ->
                    DraftRoutineRow(
                        exercise = item.exercise,
                        setsText = item.routineExercise.targetSets.toString(),
                        repMinText = item.routineExercise.targetRepMin.toString(),
                        repMaxText = item.routineExercise.targetRepMax.toString(),
                        restSecondsText = item.routineExercise.restSeconds.toString(),
                        supersetGroup = item.routineExercise.supersetGroup
                    )
                }
        }
    }

    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        val allExercises by viewModel.exercises.collectAsStateWithLifecycle()
        ModalBottomSheet(
            onDismissRequest = { showPicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            ExercisePickerSheetContent(
                exercises = allExercises,
                onSelect = { ex ->
                    rows = rows + DraftRoutineRow(
                        exercise = ex,
                        setsText = "3",
                        repMinText = "8",
                        repMaxText = "12",
                        restSecondsText = ex.defaultRestSeconds.toString()
                    )
                    showPicker = false
                }
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (routineId == null) "New Routine" else "Edit Routine",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        enabled = name.isNotBlank() && rows.isNotEmpty(),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(end = 8.dp),
                        onClick = {
                            val mapped = rows.map { row ->
                                val sets = (row.setsText.toIntOrNull() ?: 3).coerceIn(1, 20)
                                val minRep = (row.repMinText.toIntOrNull() ?: 8).coerceIn(1, 100)
                                val maxRep = maxOf(minRep, (row.repMaxText.toIntOrNull() ?: minRep).coerceIn(1, 100))
                                val restSec = (row.restSecondsText.toIntOrNull() ?: 90).coerceIn(15, 600)
                                RoutineExerciseInput(
                                    exerciseId = row.exercise.id,
                                    targetSets = sets,
                                    targetRepMin = minRep,
                                    targetRepMax = maxRep,
                                    restSeconds = restSec,
                                    supersetGroup = row.supersetGroup
                                )
                            }
                            viewModel.saveRoutine(
                                routineId = routineId,
                                name = name,
                                description = description,
                                splitTag = splitTag,
                                items = mapped
                            )
                            onBack()
                        }
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp
            ) {
                Button(
                    onClick = { showPicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(48.dp),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Exercise", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "meta", contentType = "routine_meta") {
                AscendCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Routine Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = splitTag,
                                onValueChange = { splitTag = it },
                                label = { Text("Split Tag (e.g. PPL)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Description (optional)") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (rows.isEmpty()) {
                item(key = "empty_rows", contentType = "empty_rows") {
                    AscendCard {
                        Text(
                            text = "Tap + Add Exercise below to build this workout template.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            itemsIndexed(
                items = rows,
                key = { _, row -> row.rowId },
                contentType = { _, _ -> "routine_editor_row" }
            ) { index, row ->
                val setsInt = (row.setsText.toIntOrNull() ?: 3).coerceIn(1, 20)
                AscendCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = row.exercise.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${row.exercise.muscleGroup.displayName} • ${row.exercise.equipment.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row {
                            if (index > 0) {
                                IconButton(
                                    onClick = {
                                        val mutable = rows.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index - 1, item)
                                        rows = mutable
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                }
                            }
                            if (index < rows.lastIndex) {
                                IconButton(
                                    onClick = {
                                        val mutable = rows.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index + 1, item)
                                        rows = mutable
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(
                                onClick = {
                                    rows = rows.filterNot { it.rowId == row.rowId }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Row 1 of 2x2 grid: Sets stepper | Rep Range Min–Max (non-overflowing integer boxes)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sets",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val next = (setsInt - 1).coerceIn(1, 20)
                                        rows = rows.map {
                                            if (it.rowId == row.rowId) it.copy(setsText = next.toString()) else it
                                        }
                                    },
                                    modifier = Modifier.defaultMinSize(minWidth = 36.dp, minHeight = 44.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("-") }

                                Text(
                                    text = setsInt.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedButton(
                                    onClick = {
                                        val next = (setsInt + 1).coerceIn(1, 20)
                                        rows = rows.map {
                                            if (it.rowId == row.rowId) it.copy(setsText = next.toString()) else it
                                        }
                                    },
                                    modifier = Modifier.defaultMinSize(minWidth = 36.dp, minHeight = 44.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("+") }
                            }
                        }

                        Row(
                            modifier = Modifier.weight(1.35f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactIntegerField(
                                value = row.repMinText,
                                onValueChange = { txt ->
                                    rows = rows.map {
                                        if (it.rowId == row.rowId) it.copy(repMinText = txt) else it
                                    }
                                },
                                label = "Rep Min",
                                placeholder = "8",
                                maxDigits = 3,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "–",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 18.dp)
                            )
                            CompactIntegerField(
                                value = row.repMaxText,
                                onValueChange = { txt ->
                                    rows = rows.map {
                                        if (it.rowId == row.rowId) it.copy(repMaxText = txt) else it
                                    }
                                },
                                label = "Rep Max",
                                placeholder = "12",
                                maxDigits = 3,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Row 2 of 2x2 grid: Rest(s) | Superset selector with info button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        CompactIntegerField(
                            value = row.restSecondsText,
                            onValueChange = { txt ->
                                rows = rows.map {
                                    if (it.rowId == row.rowId) it.copy(restSecondsText = txt) else it
                                }
                            },
                            label = "Rest (sec)",
                            placeholder = "90",
                            maxDigits = 3,
                            modifier = Modifier.weight(0.95f)
                        )
                        Column(
                            modifier = Modifier.weight(1.35f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Superset",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TermInfoButton(
                                    term = "Superset (SS)",
                                    explanation = "Group exercises with the same label (e.g. SS A + SS A) to alternate sets back-to-back with minimal rest."
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf<Int?>(null, 1, 2, 3).forEach { group ->
                                    FilterChip(
                                        selected = row.supersetGroup == group,
                                        onClick = {
                                            rows = rows.map {
                                                if (it.rowId == row.rowId) it.copy(supersetGroup = group) else it
                                            }
                                        },
                                        label = {
                                            Text(
                                                supersetLabel(group) ?: "None",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
