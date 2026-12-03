package com.ascend.workout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.workout.data.local.entity.ExerciseEntity
import com.ascend.workout.domain.model.Equipment
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.MuscleGroup
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.components.AscendCard
import com.ascend.workout.ui.components.PillBadge
import com.ascend.workout.ui.components.StatTile
import com.ascend.workout.ui.components.TermInfoButton
import com.ascend.workout.ui.components.TrendLineChart
import com.ascend.workout.ui.viewmodel.ProgressAndLibraryViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExercisesScreen(viewModel: ProgressAndLibraryViewModel) {
    val exercises by viewModel.filteredExercises.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val muscleFilter by viewModel.muscleFilter.collectAsStateWithLifecycle()
    val equipmentFilter by viewModel.equipmentFilter.collectAsStateWithLifecycle()

    var inspectedExerciseId by remember { mutableStateOf<Long?>(null) }
    var editingCueTarget by remember { mutableStateOf<ExerciseEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        CreateCustomExerciseDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, muscle, equip, instructions, rest, cueNotes, trackingType ->
                viewModel.createCustomExercise(
                    name = name,
                    muscleGroup = muscle,
                    equipment = equip,
                    instructions = instructions,
                    defaultRestSeconds = rest,
                    cueNotes = cueNotes,
                    trackingType = trackingType
                )
                showCreateDialog = false
            }
        )
    }

    editingCueTarget?.let { target ->
        var cueDraft by remember(target.id) { mutableStateOf(target.cueNotes) }
        AlertDialog(
            onDismissRequest = { editingCueTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Cue Notes · ${target.name}") },
            text = {
                OutlinedTextField(
                    value = cueDraft,
                    onValueChange = { cueDraft = it },
                    label = { Text("Setup / machine pin / tempo cues") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateExerciseCueNotes(target.id, cueDraft)
                        editingCueTarget = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingCueTarget = null }) { Text("Cancel") }
            }
        )
    }

    val inspectedExercise = inspectedExerciseId?.let { id ->
        val allExercises by viewModel.allExercises.collectAsStateWithLifecycle()
        remember(id, allExercises) { allExercises.firstOrNull { it.id == id } }
    }

    inspectedExercise?.let { ex ->
        val settings by viewModel.settings.collectAsStateWithLifecycle()
        val selectedStats by viewModel.selectedExerciseStats.collectAsStateWithLifecycle()

        ModalBottomSheet(
            onDismissRequest = {
                inspectedExerciseId = null
                viewModel.selectExerciseForStats(null)
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            ex.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "${ex.muscleGroup.displayName} • ${ex.equipment.displayName} • ${ex.trackingType.displayName} • ${ex.defaultRestSeconds}s rest",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (ex.isCustom) {
                        IconButton(onClick = {
                            viewModel.deleteCustomExercise(ex)
                            inspectedExerciseId = null
                            viewModel.selectExerciseForStats(null)
                        }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                AscendCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Personal Cue Notes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = { editingCueTarget = ex }) {
                            Text(if (ex.cueNotes.isBlank()) "Add Note" else "Edit")
                        }
                    }
                    Text(
                        text = ex.cueNotes.ifBlank { "No saved setup cues yet (pin height, grip width, tempo...)." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (ex.cueNotes.isBlank()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                if (ex.instructions.isNotBlank()) {
                    AscendCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Text(
                            "Form Cues",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(ex.instructions, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "Best Weight",
                        value = WorkoutMath.formatWeight(selectedStats.bestWeightKg, settings.weightUnit),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Est. 1RM",
                        value = WorkoutMath.formatWeight(selectedStats.bestEstimated1RmKg, settings.weightUnit),
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "Estimated 1RM Progression (${settings.weightUnit.label})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TermInfoButton(
                        term = "Est. 1RM (e1RM)",
                        explanation = "Estimated One-Rep Max predicts the heaviest single repetition you could lift based on your working set weight, reps (up to 15), and optional RPE using the Epley formula."
                    )
                }
                TrendLineChart(
                    points = selectedStats.trendPoints,
                    unitSuffix = " ${settings.weightUnit.label}"
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Exercises",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${exercises.size} movements",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Custom")
                }
            }
        }

        item(key = "search", contentType = "search") {
            TextField(
                value = searchQuery,
                onValueChange = viewModel::setSearchQuery,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search exercises or muscles...") },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item(key = "muscle_filter", contentType = "muscle_filter") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MuscleGroup.entries.forEach { muscle ->
                    FilterChip(
                        selected = muscleFilter == muscle,
                        onClick = { viewModel.setMuscleFilter(muscle) },
                        label = { Text(muscle.displayName) }
                    )
                }
            }
        }

        item(key = "equipment_filter", contentType = "equipment_filter") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Equipment.entries.forEach { equip ->
                    FilterChip(
                        selected = equipmentFilter == equip,
                        onClick = { viewModel.setEquipmentFilter(equip) },
                        label = { Text(equip.displayName) }
                    )
                }
            }
        }

        items(
            items = exercises,
            key = { it.id },
            contentType = { "exercise_item" }
        ) { ex ->
            AscendCard(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        viewModel.selectExerciseForStats(ex.id)
                        inspectedExerciseId = ex.id
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ex.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PillBadge(
                                text = ex.muscleGroup.displayName,
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            PillBadge(text = ex.equipment.displayName)
                            if (ex.trackingType != ExerciseTrackingType.WEIGHT_REPS) {
                                PillBadge(
                                    text = ex.trackingType.displayName,
                                    backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (ex.isCustom) {
                                PillBadge(
                                    text = "Custom",
                                    backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = "${ex.defaultRestSeconds}s",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateCustomExerciseDialog(
    onDismiss: () -> Unit,
    onCreate: (String, MuscleGroup, Equipment, String, Int, String, ExerciseTrackingType) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf(MuscleGroup.CHEST) }
    var equipment by remember { mutableStateOf(Equipment.DUMBBELL) }
    var trackingType by remember { mutableStateOf(ExerciseTrackingType.WEIGHT_REPS) }
    var instructions by remember { mutableStateOf("") }
    var cueNotes by remember { mutableStateOf("") }
    var restText by remember { mutableStateOf("90") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Create Custom Exercise") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Muscle Group",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MuscleGroup.entries.forEach { m ->
                        FilterChip(
                            selected = muscle == m,
                            onClick = { muscle = m },
                            label = { Text(m.displayName) }
                        )
                    }
                }
                Text(
                    "Equipment",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Equipment.entries.forEach { e ->
                        FilterChip(
                            selected = equipment == e,
                            onClick = { equipment = e },
                            label = { Text(e.displayName) }
                        )
                    }
                }
                Text(
                    "Tracking Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExerciseTrackingType.entries.forEach { t ->
                        FilterChip(
                            selected = trackingType == t,
                            onClick = { trackingType = t },
                            label = { Text(t.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = restText,
                    onValueChange = { restText = it.filter(Char::isDigit) },
                    label = { Text("Default Rest (seconds)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cueNotes,
                    onValueChange = { cueNotes = it },
                    label = { Text("Personal Cue Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Form Cues (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onCreate(
                        name,
                        muscle,
                        equipment,
                        instructions,
                        restText.toIntOrNull() ?: 90,
                        cueNotes,
                        trackingType
                    )
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
